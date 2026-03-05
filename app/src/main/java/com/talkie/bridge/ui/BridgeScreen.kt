package com.talkie.bridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talkie.bridge.model.BridgeConfig
import com.talkie.bridge.model.BridgeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BridgeScreen(
    state: BridgeState,
    config: BridgeConfig,
    onConfigChange: (BridgeConfig) -> Unit,
    onStartBridge: () -> Unit,
    onStopBridge: () -> Unit,
) {
    MaterialTheme(
        colorScheme = darkColorScheme()
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("TalkieBridge") },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // --- Status Card ---
                StatusCard(state)

                // --- SIP Config ---
                Text("SIP Configuration", fontWeight = FontWeight.Bold, fontSize = 18.sp)

                OutlinedTextField(
                    value = config.sipServer,
                    onValueChange = { onConfigChange(config.copy(sipServer = it)) },
                    label = { Text("FreeSWITCH Server IP") },
                    placeholder = { Text("192.168.1.229") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.serviceRunning,
                )

                OutlinedTextField(
                    value = config.sipPort.toString(),
                    onValueChange = { onConfigChange(config.copy(sipPort = it.toIntOrNull() ?: 5062)) },
                    label = { Text("SIP Port") },
                    placeholder = { Text("5062") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    enabled = !state.serviceRunning,
                )

                OutlinedTextField(
                    value = config.sipExtension,
                    onValueChange = { onConfigChange(config.copy(sipExtension = it)) },
                    label = { Text("Extension") },
                    placeholder = { Text("1002") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.serviceRunning,
                )

                OutlinedTextField(
                    value = config.sipDomain,
                    onValueChange = { onConfigChange(config.copy(sipDomain = it)) },
                    label = { Text("SIP Domain") },
                    placeholder = { Text("192.168.1.229") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.serviceRunning,
                )

                OutlinedTextField(
                    value = config.sipPassword,
                    onValueChange = { onConfigChange(config.copy(sipPassword = it)) },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !state.serviceRunning,
                )

                // --- Talkie API Config ---
                Text("Talkie API", fontWeight = FontWeight.Bold, fontSize = 18.sp)

                OutlinedTextField(
                    value = config.talkieApiUrl,
                    onValueChange = { onConfigChange(config.copy(talkieApiUrl = it)) },
                    label = { Text("API URL") },
                    placeholder = { Text("http://192.168.1.229:3000") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.serviceRunning,
                )

                OutlinedTextField(
                    value = config.talkieApiKey,
                    onValueChange = { onConfigChange(config.copy(talkieApiKey = it)) },
                    label = { Text("API Key") },
                    placeholder = { Text("tk_...") },
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    enabled = !state.serviceRunning,
                )

                // --- Start/Stop Button ---
                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = { if (state.serviceRunning) onStopBridge() else onStartBridge() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.serviceRunning)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(
                        if (state.serviceRunning) "Stop Bridge" else "Start Bridge",
                        fontSize = 18.sp
                    )
                }

                // --- Error ---
                state.lastError?.let { error ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = error,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
fun StatusCard(state: BridgeState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Status indicator dot
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                state.sipRegistered -> Color(0xFF4CAF50) // Green
                                state.serviceRunning -> Color(0xFFFFC107) // Yellow
                                else -> Color(0xFF9E9E9E) // Grey
                            }
                        )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.sipRegistrationMessage,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }

            if (state.serviceRunning) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem("Active Calls", state.activeCalls.toString())
                    StatItem("Calls Bridged", state.totalCallsBridged.toString())
                    StatItem("SMS Bridged", state.totalSmsBridged.toString())
                }
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
