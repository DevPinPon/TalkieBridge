package com.talkie.bridge.model

data class BridgeConfig(
    val sipServer: String = "",
    val sipPort: Int = 5062,
    val sipExtension: String = "",
    val sipPassword: String = "",
    val sipDomain: String = "",
    val sipTransport: String = "UDP",
    val talkieApiUrl: String = "",
    val talkieApiKey: String = "",
    val autoAnswer: Boolean = true,
    val bridgeInboundCalls: Boolean = true,
    val bridgeInboundSms: Boolean = true,
)
