package com.talkie.bridge.bridge

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.TelecomManager
import android.util.Log
import com.talkie.bridge.api.TalkieApiClient
import com.talkie.bridge.service.SipManager
import org.linphone.core.Call

/**
 * Bridges SIP calls to/from cellular calls.
 *
 * Outbound flow (AI agent calls real number):
 *   Talkie API -> FreeSWITCH -> SIP INVITE -> this app -> cellular call -> recipient
 *
 * Inbound flow (someone calls the phone):
 *   Caller -> cellular -> this app -> SIP call to FreeSWITCH -> Talkie API
 */
class CallBridge(
    private val context: Context,
    private val sipManager: SipManager,
    private val apiClient: TalkieApiClient,
) {

    companion object {
        private const val TAG = "CallBridge"
    }

    // Track active bridged calls: SIP call UUID -> cellular call state
    private val activeBridges = mutableMapOf<String, BridgedCall>()

    data class BridgedCall(
        val sipCall: Call?,
        val direction: Direction,
        val destinationNumber: String,
        val talkieCallId: String? = null,
    )

    enum class Direction { SIP_TO_GSM, GSM_TO_SIP }

    /**
     * Handle an incoming SIP call from FreeSWITCH.
     * This means Talkie API wants to make a call to a real phone number.
     * The destination number comes from the SIP To header.
     */
    fun handleIncomingSipCall(call: Call, callerNumber: String, destinationNumber: String) {
        Log.i(TAG, "Bridging SIP->GSM: $callerNumber -> $destinationNumber")

        // Answer the SIP leg immediately to start audio
        sipManager.answerCall(call)

        // Store the bridge
        val callId = call.callLog.callId ?: "unknown"
        activeBridges[callId] = BridgedCall(
            sipCall = call,
            direction = Direction.SIP_TO_GSM,
            destinationNumber = destinationNumber,
        )

        // Make the cellular call
        makeCellularCall(destinationNumber)

        // TODO Phase 2: Bridge audio between SIP and cellular
        // This requires:
        // 1. Setting audio routing so the SIP audio goes to the cellular call
        // 2. Linphone's audio will go through the speaker/mic
        // 3. The cellular call audio also goes through speaker/mic
        // 4. They share the same audio path = bridged
        //
        // For proper bridging without speaker, use ConnectionService API
        // to manage the cellular call audio programmatically
    }

    /**
     * Handle an incoming cellular call.
     * Forward it to FreeSWITCH/Talkie API for AI agent handling.
     */
    fun handleIncomingCellularCall(callerNumber: String, phoneNumber: String) {
        Log.i(TAG, "Bridging GSM->SIP: $callerNumber -> Talkie API")

        // Notify Talkie API of inbound call
        apiClient.notifyInboundCall(
            fromNumber = callerNumber,
            toNumber = phoneNumber,
            deviceId = getDeviceId(),
        ) { success, talkieCallId ->
            if (success && talkieCallId != null) {
                Log.i(TAG, "Talkie API accepted inbound call: $talkieCallId")
                // Make SIP call to FreeSWITCH inbound handler (extension 2001)
                val sipCall = sipManager.makeCall("2001")
                if (sipCall != null) {
                    activeBridges[talkieCallId] = BridgedCall(
                        sipCall = sipCall,
                        direction = Direction.GSM_TO_SIP,
                        destinationNumber = callerNumber,
                        talkieCallId = talkieCallId,
                    )
                }
            } else {
                Log.e(TAG, "Talkie API rejected inbound call")
            }
        }
    }

    /**
     * Called when a bridged call ends on either leg.
     */
    fun onCallEnded(callId: String) {
        val bridge = activeBridges.remove(callId)
        if (bridge != null) {
            Log.i(TAG, "Bridge ended: $callId (${bridge.direction})")
            // Hang up the other leg if still active
            bridge.sipCall?.let {
                if (it.state != Call.State.End && it.state != Call.State.Released) {
                    sipManager.hangupCall(it)
                }
            }
            bridge.talkieCallId?.let {
                apiClient.notifyCallEvent(it, "call.ended")
            }
        }
    }

    private fun makeCellularCall(number: String) {
        Log.i(TAG, "Making cellular call to $number")
        val intent = Intent(Intent.ACTION_CALL).apply {
            data = Uri.parse("tel:$number")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    private fun getDeviceId(): String {
        return android.provider.Settings.Secure.getString(
            context.contentResolver,
            android.provider.Settings.Secure.ANDROID_ID
        ) ?: "unknown"
    }
}
