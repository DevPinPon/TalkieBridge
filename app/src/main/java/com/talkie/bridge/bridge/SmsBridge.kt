package com.talkie.bridge.bridge

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.util.Log

/**
 * Handles outbound SMS sending via the phone's SIM card.
 */
class SmsBridge(private val context: Context) {

    companion object {
        private const val TAG = "SmsBridge"
    }

    fun sendSms(to: String, body: String, callback: (Boolean) -> Unit) {
        try {
            val smsManager = context.getSystemService(SmsManager::class.java)

            if (body.length <= 160) {
                smsManager.sendTextMessage(to, null, body, null, null)
            } else {
                val parts = smsManager.divideMessage(body)
                smsManager.sendMultipartTextMessage(to, null, parts, null, null)
            }

            Log.i(TAG, "SMS sent to $to (${body.length} chars)")
            callback(true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send SMS to $to: ${e.message}")
            callback(false)
        }
    }
}
