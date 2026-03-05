package com.talkie.bridge

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.talkie.bridge.model.BridgeConfig
import com.talkie.bridge.model.BridgeState
import com.talkie.bridge.service.BridgeService
import com.talkie.bridge.ui.BridgeScreen

class MainActivity : ComponentActivity() {

    private val bridgeState = mutableStateOf(BridgeState())
    private val config = mutableStateOf(loadConfig())
    private val isServiceBound = mutableStateOf(false)
    private var bridgeService: BridgeService? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            bridgeService = (service as BridgeService.LocalBinder).getService()
            bridgeService?.setStateListener { state ->
                bridgeState.value = state
            }
            isServiceBound.value = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            bridgeService = null
            isServiceBound.value = false
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        if (allGranted) {
            startBridge()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            BridgeScreen(
                state = bridgeState.value,
                config = config.value,
                onConfigChange = { newConfig ->
                    config.value = newConfig
                    saveConfig(newConfig)
                },
                onStartBridge = { requestPermissionsAndStart() },
                onStopBridge = { stopBridge() },
            )
        }
    }

    private fun requestPermissionsAndStart() {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_PHONE_NUMBERS,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.READ_CONTACTS,
        )

        val needed = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            startBridge()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun startBridge() {
        val cfg = config.value
        if (cfg.sipServer.isEmpty() || cfg.sipExtension.isEmpty()) return

        BridgeService.start(this)
        bindService(
            Intent(this, BridgeService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE
        )

        // Give the service a moment to start, then configure
        window.decorView.postDelayed({
            bridgeService?.configure(cfg)
        }, 500)
    }

    private fun stopBridge() {
        if (isServiceBound.value) {
            unbindService(serviceConnection)
            isServiceBound.value = false
        }
        BridgeService.stop(this)
        bridgeState.value = BridgeState()
    }

    private fun loadConfig(): BridgeConfig {
        val prefs = getSharedPreferences("talkie_bridge", MODE_PRIVATE)
        return BridgeConfig(
            sipServer = prefs.getString("sip_server", "") ?: "",
            sipPort = prefs.getInt("sip_port", 5062),
            sipExtension = prefs.getString("sip_extension", "") ?: "",
            sipPassword = prefs.getString("sip_password", "") ?: "",
            sipDomain = prefs.getString("sip_domain", "") ?: "",
            talkieApiUrl = prefs.getString("talkie_api_url", "") ?: "",
            talkieApiKey = prefs.getString("talkie_api_key", "") ?: "",
        )
    }

    private fun saveConfig(config: BridgeConfig) {
        getSharedPreferences("talkie_bridge", MODE_PRIVATE).edit().apply {
            putString("sip_server", config.sipServer)
            putInt("sip_port", config.sipPort)
            putString("sip_extension", config.sipExtension)
            putString("sip_password", config.sipPassword)
            putString("sip_domain", config.sipDomain)
            putString("talkie_api_url", config.talkieApiUrl)
            putString("talkie_api_key", config.talkieApiKey)
            apply()
        }
    }

    override fun onDestroy() {
        if (isServiceBound.value) {
            unbindService(serviceConnection)
        }
        super.onDestroy()
    }
}
