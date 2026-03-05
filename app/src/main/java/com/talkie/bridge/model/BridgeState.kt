package com.talkie.bridge.model

data class BridgeState(
    val sipRegistered: Boolean = false,
    val sipRegistrationMessage: String = "Not connected",
    val serviceRunning: Boolean = false,
    val activeCalls: Int = 0,
    val phoneNumber: String = "",
    val batteryLevel: Int = 0,
    val signalStrength: Int = 0,
    val totalCallsBridged: Long = 0,
    val totalSmsBridged: Long = 0,
    val lastError: String? = null,
)
