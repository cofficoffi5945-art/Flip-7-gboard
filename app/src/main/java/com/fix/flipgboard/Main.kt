package com.fix.flipgboard

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startForegroundService(Intent(this, DisplayWatchService::class.java))
        Toast.makeText(this, "Служба Gboard запущена", Toast.LENGTH_SHORT).show()
        finish()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            context.startForegroundService(Intent(context, DisplayWatchService::class.java))
        }
    }
}

class DisplayWatchService : Service() {

    private lateinit var displayManager: DisplayManager
    private val handler = Handler(Looper.getMainLooper())
    private val gboardId = "com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME"

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = forceGboard()
        override fun onDisplayRemoved(displayId: Int) = forceGboard()
        override fun onDisplayChanged(displayId: Int) {
            val display = displayManager.getDisplay(displayId)
            if (display != null && display.displayId != Display.DEFAULT_DISPLAY && display.state == Display.STATE_ON) {
                forceGboard()
            }
        }
    }

    private fun forceGboard() {
        handler.postDelayed({
            try {
                Settings.Secure.putString(
                    contentResolver,
                    Settings.Secure.DEFAULT_INPUT_METHOD,
                    gboardId
                )
            } catch (_: SecurityException) {
            }
        }, 400)
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        displayManager.registerDisplayListener(displayListener, handler)
    }

    private fun startForegroundNotification() {
        val channelId = "flip_gboard_channel"
        val channel = NotificationChannel(channelId, "Flip Gboard Service", NotificationManager.IMPORTANCE_MIN)
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Gboard для внешнего экрана активен")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, notification)
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
