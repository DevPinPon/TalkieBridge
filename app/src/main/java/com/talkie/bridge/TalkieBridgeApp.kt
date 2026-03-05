package com.talkie.bridge

import android.app.Application
import android.util.Log

class TalkieBridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.i("TalkieBridgeApp", "Application started")
    }
}
