package com.talkie.bridge.service

import android.content.Context
import android.util.Log
import com.talkie.bridge.model.BridgeConfig
import org.linphone.core.*

class SipManager(private val context: Context) {

    companion object {
        private const val TAG = "SipManager"
    }

    private var core: Core? = null
    private var account: Account? = null
    private var listener: SipEventListener? = null

    interface SipEventListener {
        fun onRegistrationStateChanged(registered: Boolean, message: String)
        fun onIncomingSipCall(call: Call, callerNumber: String, destinationNumber: String)
        fun onCallStateChanged(call: Call, state: Call.State, message: String)
    }

    fun setListener(listener: SipEventListener) {
        this.listener = listener
    }

    fun initialize(config: BridgeConfig) {
        Log.i(TAG, "Initializing Linphone core...")

        val factory = Factory.instance()
        factory.setDebugMode(true, "TalkieBridge")

        core = factory.createCore(null, null, context).apply {
            // Audio config
            isEchoCancellationEnabled = true
            isEchoLimiterEnabled = true
            isAdaptiveRateControlEnabled = true

            // Use PCMU/PCMA codecs (matching FreeSWITCH)
            val payloadTypes = audioPayloadTypes
            for (pt in payloadTypes) {
                val enable = pt.mimeType in listOf("PCMU", "PCMA", "opus")
                pt.enable(enable)
                if (enable) Log.d(TAG, "Enabled codec: ${pt.mimeType}/${pt.clockRate}")
            }

            // Transports
            val transports = transportsUsed
            transports.udpPort = 5location_random()
            transports.tcpPort = -1
            transports.tlsPort = -1
            this.transportsUsed = transports

            // NAT/STUN
            natPolicy = natPolicy?.apply {
                isStunEnabled = false
                isTurnEnabled = false
                isIceEnabled = false
            }

            // Register core listener
            addListener(coreListener)
        }

        Log.i(TAG, "Core initialized")
    }

    private fun location_random(): Int = 0 // Let Linphone pick a random port (0 = random)

    private val coreListener = object : CoreListenerStub() {
        override fun onAccountRegistrationStateChanged(
            core: Core,
            account: Account,
            state: RegistrationState,
            message: String
        ) {
            Log.i(TAG, "Registration state: $state - $message")
            val registered = state == RegistrationState.Ok
            listener?.onRegistrationStateChanged(registered, when (state) {
                RegistrationState.Ok -> "Registered"
                RegistrationState.Progress -> "Registering..."
                RegistrationState.Failed -> "Registration failed: $message"
                RegistrationState.Cleared -> "Unregistered"
                else -> message
            })
        }

        override fun onCallStateChanged(
            core: Core,
            call: Call,
            state: Call.State,
            message: String
        ) {
            Log.i(TAG, "Call state: $state - $message")

            when (state) {
                Call.State.IncomingReceived -> {
                    val from = call.remoteAddress.username ?: "unknown"
                    val to = call.toAddress.username ?: "unknown"
                    Log.i(TAG, "Incoming SIP call from $from to $to")
                    listener?.onIncomingSipCall(call, from, to)
                }
                else -> {}
            }

            listener?.onCallStateChanged(call, state, message)
        }
    }

    fun register(config: BridgeConfig) {
        val core = this.core ?: throw IllegalStateException("Core not initialized")

        // Remove existing account
        account?.let { core.removeAccount(it) }

        val factory = Factory.instance()

        // Create auth info
        val authInfo = factory.createAuthInfo(
            config.sipExtension,    // username
            null,                   // userid (null = same as username)
            config.sipPassword,     // password
            null,                   // ha1
            null,                   // realm (null = any)
            config.sipDomain        // domain
        )
        core.addAuthInfo(authInfo)

        // Create account params
        val accountParams = core.createAccountParams().apply {
            // Identity: sip:1001@192.168.1.229
            identityAddress = factory.createAddress(
                "sip:${config.sipExtension}@${config.sipDomain}"
            )

            // Server: sip:192.168.1.229:5062;transport=udp
            val transport = when (config.sipTransport.uppercase()) {
                "TCP" -> TransportType.Tcp
                "TLS" -> TransportType.Tls
                else -> TransportType.Udp
            }
            serverAddress = factory.createAddress(
                "sip:${config.sipServer}:${config.sipPort}"
            )?.apply {
                this.transport = transport
            }

            isRegisterEnabled = true
            publishEnabled = false
            expires = 300 // Re-register every 5 minutes
        }

        // Create and add account
        account = core.createAccount(accountParams).also {
            core.addAccount(it)
            core.defaultAccount = it
        }

        Log.i(TAG, "Account created, registering as ${config.sipExtension}@${config.sipDomain} via ${config.sipServer}:${config.sipPort}")
    }

    fun start() {
        core?.start()
        Log.i(TAG, "Core started")
    }

    fun stop() {
        core?.stop()
        Log.i(TAG, "Core stopped")
    }

    fun iterate() {
        core?.iterate()
    }

    fun answerCall(call: Call) {
        val params = core?.createCallParams(call)?.apply {
            isAudioEnabled = true
            isVideoEnabled = false
        }
        call.acceptWithParams(params)
        Log.i(TAG, "Answered SIP call")
    }

    fun hangupCall(call: Call) {
        call.terminate()
        Log.i(TAG, "Hung up SIP call")
    }

    fun makeCall(destination: String): Call? {
        val core = this.core ?: return null
        val address = Factory.instance().createAddress("sip:$destination@${core.defaultAccount?.params?.serverAddress?.domain}")
            ?: return null

        val params = core.createCallParams(null)?.apply {
            isAudioEnabled = true
            isVideoEnabled = false
        }

        return core.inviteAddressWithParams(address, params).also {
            Log.i(TAG, "Initiating SIP call to $destination")
        }
    }

    val isRegistered: Boolean
        get() = account?.state == RegistrationState.Ok

    fun destroy() {
        core?.removeListener(coreListener)
        account?.let { core?.removeAccount(it) }
        core?.stop()
        core = null
        account = null
    }
}
