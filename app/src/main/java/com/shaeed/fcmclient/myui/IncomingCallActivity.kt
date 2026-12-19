package com.shaeed.fcmclient.myui

import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.shaeed.fcmclient.data.addCallerToDb
import com.shaeed.fcmclient.util.UtilFunctions
import com.shaeed.fcmclient.util.VoipAppHelper

class IncomingCallActivity: AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        super.onCreate(savedInstanceState)
        Log.d("IncomingCallActivity", "Incoming call notification tapped")

        // Get data from the Intent
        val from = intent.getStringExtra("from") ?: "Unknown"
        val timestampStr = intent.getStringExtra("timestamp") ?: "unknown"
        val timestamp = UtilFunctions.isoToMillis(timestampStr)
        addCallerToDb(from, "Incoming", timestamp, applicationContext)

        // Hand off to whichever SIP client is selected in Settings
        VoipAppHelper.openApp(this)

        finish()
    }
}
