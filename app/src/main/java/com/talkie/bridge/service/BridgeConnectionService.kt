package com.talkie.bridge.service

import android.telecom.Connection
import android.telecom.ConnectionRequest
import android.telecom.ConnectionService
import android.telecom.PhoneAccountHandle
import android.util.Log

/**
 * Android Telecom ConnectionService for managing cellular calls programmatically.
 * This allows the app to control call audio routing without using the dialer UI.
 *
 * TODO Phase 2: Implement full audio bridge between SIP and cellular.
 */
class BridgeConnectionService : ConnectionService() {

    companion object {
        private const val TAG = "BridgeConnectionService"
    }

    override fun onCreateOutgoingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        Log.i(TAG, "Creating outgoing connection to ${request?.address}")
        return BridgeConnection().apply {
            setInitializing()
        }
    }

    override fun onCreateIncomingConnection(
        connectionManagerPhoneAccount: PhoneAccountHandle?,
        request: ConnectionRequest?
    ): Connection {
        Log.i(TAG, "Creating incoming connection")
        return BridgeConnection().apply {
            setRinging()
        }
    }

    class BridgeConnection : Connection() {
        override fun onAnswer() {
            Log.i(TAG, "Call answered")
            setActive()
        }

        override fun onDisconnect() {
            Log.i(TAG, "Call disconnected")
            setDisconnected(android.telecom.DisconnectCause(android.telecom.DisconnectCause.LOCAL))
            destroy()
        }

        override fun onAbort() {
            Log.i(TAG, "Call aborted")
            setDisconnected(android.telecom.DisconnectCause(android.telecom.DisconnectCause.CANCELED))
            destroy()
        }
    }
}
