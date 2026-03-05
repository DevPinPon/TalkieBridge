package com.talkie.bridge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.talkie.bridge.MainActivity
import com.talkie.bridge.R
import com.talkie.bridge.api.TalkieApiClient
import com.talkie.bridge.bridge.CallBridge
import com.talkie.bridge.model.BridgeConfig
import com.talkie.bridge.model.BridgeState
import org.linphone.core.Call

class BridgeService : Service(), SipManager.SipEventListener {

    companion object {
        private const val TAG = "BridgeService"
        private const val CHANNEL_ID = "talkie_bridge"
        private const val NOTIFICATION_ID = 1
        private const val ITERATE_INTERVAL_MS = 20L // Linphone needs frequent iteration

        fun start(context: Context) {
            context.startForegroundService(Intent(context, BridgeService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BridgeService::class.java))
        }
    }

    private lateinit var sipManager: SipManager
    private lateinit var apiClient: TalkieApiClient
    private lateinit var callBridge: CallBridge
    private val handler = Handler(Looper.getMainLooper())
    private var config: BridgeConfig? = null

    private var _state = BridgeState()
    val state: BridgeState get() = _state

    private var stateListener: ((BridgeState) -> Unit)? = null

    inner class LocalBinder : Binder() {
        fun getService(): BridgeService = this@BridgeService
    }

    private val binder = LocalBinder()

    override fun onBind(intent: Intent?): IBinder = binder

    fun setStateListener(listener: (BridgeState) -> Unit) {
        stateListener = listener
        listener(_state)
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "BridgeService created")

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Starting..."))

        sipManager = SipManager(applicationContext)
        apiClient = TalkieApiClient()
        callBridge = CallBridge(this, sipManager, apiClient)
    }

    fun configure(config: BridgeConfig) {
        this.config = config

        // Initialize SIP
        sipManager.setListener(this)
        sipManager.initialize(config)
        sipManager.start()
        sipManager.register(config)

        // Configure API client
        apiClient.configure(config.talkieApiUrl, config.talkieApiKey)

        // Start Linphone iteration loop
        startIterating()

        updateState(_state.copy(serviceRunning = true))
        Log.i(TAG, "Bridge configured and started")
    }

    private fun startIterating() {
        handler.post(object : Runnable {
            override fun run() {
                sipManager.iterate()
                handler.postDelayed(this, ITERATE_INTERVAL_MS)
            }
        })
    }

    // --- SipEventListener ---

    override fun onRegistrationStateChanged(registered: Boolean, message: String) {
        Log.i(TAG, "SIP registration: $registered - $message")
        updateState(_state.copy(
            sipRegistered = registered,
            sipRegistrationMessage = message
        ))
        updateNotification(if (registered) "Registered as ${config?.sipExtension}" else message)
    }

    override fun onIncomingSipCall(call: Call, callerNumber: String, destinationNumber: String) {
        Log.i(TAG, "Incoming SIP call: $callerNumber -> $destinationNumber")
        callBridge.handleIncomingSipCall(call, callerNumber, destinationNumber)
        updateState(_state.copy(activeCalls = _state.activeCalls + 1))
    }

    override fun onCallStateChanged(call: Call, state: Call.State, message: String) {
        when (state) {
            Call.State.End, Call.State.Error, Call.State.Released -> {
                val newCount = (_state.activeCalls - 1).coerceAtLeast(0)
                val newTotal = _state.totalCallsBridged + if (state == Call.State.End) 1 else 0
                updateState(_state.copy(activeCalls = newCount, totalCallsBridged = newTotal))
            }
            else -> {}
        }
    }

    // --- State management ---

    private fun updateState(newState: BridgeState) {
        _state = newState
        stateListener?.invoke(newState)
    }

    // --- Notifications ---

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "TalkieBridge Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the SIP-GSM bridge running"
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("TalkieBridge")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        Log.i(TAG, "BridgeService destroying")
        handler.removeCallbacksAndMessages(null)
        sipManager.destroy()
        updateState(_state.copy(serviceRunning = false, sipRegistered = false))
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }
}
