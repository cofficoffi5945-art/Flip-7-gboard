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
import android.view.inputmethod.InputMethodManager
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
    private lateinit var imm: InputMethodManager
    private val handler = Handler(Looper.getMainLooper())
    private val gboardId = "com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME"
    private var isCoverActive = false

    private val watchRunnable = object : Runnable {
        override fun run() {
            if (isCoverActive) {
                enforceGboard()
                handler.postDelayed(this, 600)
            }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = checkDisplays()
        override fun onDisplayRemoved(displayId: Int) = checkDisplays()
        override fun onDisplayChanged(displayId: Int) = checkDisplays()
    }

    private fun checkDisplays() {
        val displays = displayManager.displays
        val coverOn = displays.any { it.displayId != Display.DEFAULT_DISPLAY && it.state == Display.STATE_ON }
        if (coverOn && !isCoverActive) {
            isCoverActive = true
            // Разрешаем экранную клавиатуру поверх режима эмуляции
            try {
                Settings.Secure.putInt(contentResolver, "show_ime_with_hard_keyboard", 1)
            } catch (_: Exception) {}
            handler.removeCallbacks(watchRunnable)
            handler.post(watchRunnable)
        } else if (!coverOn && isCoverActive) {
            isCoverActive = false
            handler.removeCallbacks(watchRunnable)
        }
    }

    private fun enforceGboard() {
        try {
            val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            if (current != gboardId) {
                Settings.Secure.putString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, gboardId)
                // Вызов системного переключателя IME
                @Suppress("DEPRECATION")
                imm.setInputMethod(null, gboardId)
            }
        } catch (_: Exception) {
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        displayManager.registerDisplayListener(displayListener, handler)
        checkDisplays()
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
        handler.removeCallbacks(watchRunnable)
        displayManager.unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
