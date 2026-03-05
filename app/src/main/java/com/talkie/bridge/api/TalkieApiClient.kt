package com.talkie.bridge.api

import android.util.Log
import com.google.gson.Gson
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class TalkieApiClient {

    companion object {
        private const val TAG = "TalkieApiClient"
        private val JSON_MEDIA = "application/json".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val gson = Gson()

    private var baseUrl: String = ""
    private var apiKey: String = ""

    fun configure(baseUrl: String, apiKey: String) {
        this.baseUrl = baseUrl.trimEnd('/')
        this.apiKey = apiKey
    }

    fun notifyInboundCall(
        fromNumber: String,
        toNumber: String,
        deviceId: String,
        callback: (success: Boolean, callId: String?) -> Unit
    ) {
        val body = mapOf(
            "from" to fromNumber,
            "to" to toNumber,
            "deviceId" to deviceId,
            "direction" to "inbound",
        )
        post("/v1/internal/bridge/call", body) { success, response ->
            val callId = if (success && response != null) {
                try { gson.fromJson(response, Map::class.java)["id"] as? String } catch (e: Exception) { null }
            } else null
            callback(success, callId)
        }
    }

    fun notifyCallEvent(callId: String, event: String, data: Map<String, Any> = emptyMap()) {
        val body = mapOf("callId" to callId, "event" to event) + data
        post("/v1/internal/bridge/event", body) { _, _ -> }
    }

    fun forwardInboundSms(from: String, to: String, body: String, callback: (Boolean) -> Unit) {
        val payload = mapOf("from" to from, "to" to to, "body" to body)
        post("/v1/internal/bridge/sms", payload) { success, _ -> callback(success) }
    }

    fun sendHeartbeat(deviceId: String, phoneNumber: String, battery: Int, signal: Int) {
        val body = mapOf(
            "deviceId" to deviceId,
            "phoneNumber" to phoneNumber,
            "battery" to battery,
            "signal" to signal,
        )
        post("/v1/internal/bridge/heartbeat", body) { _, _ -> }
    }

    private fun post(path: String, body: Any, callback: (Boolean, String?) -> Unit) {
        if (baseUrl.isEmpty()) {
            Log.w(TAG, "API not configured, skipping $path")
            callback(false, null)
            return
        }

        val json = gson.toJson(body)
        val request = Request.Builder()
            .url("$baseUrl$path")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(json.toRequestBody(JSON_MEDIA))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "API call failed: $path - ${e.message}")
                callback(false, null)
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBody = response.body?.string()
                if (response.isSuccessful) {
                    Log.d(TAG, "API call success: $path")
                    callback(true, responseBody)
                } else {
                    Log.e(TAG, "API call error: $path - ${response.code} $responseBody")
                    callback(false, responseBody)
                }
            }
        })
    }
}
