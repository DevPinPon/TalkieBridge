package com.talkie.bridge.bridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.talkie.bridge.api.TalkieApiClient

/**
 * Receives incoming SMS and forwards them to Talkie API.
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SmsReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        // Combine multi-part SMS
        val from = messages[0].displayOriginatingAddress ?: return
        val body = messages.joinToString("") { it.displayMessageBody ?: "" }
        val to = messages[0].displayMessageBody // TODO: get phone's own number from config

        Log.i(TAG, "SMS received from $from: ${body.take(50)}...")

        // Forward to Talkie API
        // Note: In production, get the API client from the running BridgeService
        // For now this is a placeholder - the service will handle SMS forwarding
        val prefs = context.getSharedPreferences("talkie_bridge", Context.MODE_PRIVATE)
        val apiUrl = prefs.getString("talkie_api_url", "") ?: ""
        val apiKey = prefs.getString("talkie_api_key", "") ?: ""

        if (apiUrl.isNotEmpty() && apiKey.isNotEmpty()) {
            val client = TalkieApiClient().apply { configure(apiUrl, apiKey) }
            client.forwardInboundSms(
                from = from,
                to = prefs.getString("phone_number", "") ?: "",
                body = body,
            ) { success ->
                Log.i(TAG, "SMS forwarded to Talkie API: success=$success")
            }
        }
    }
}
