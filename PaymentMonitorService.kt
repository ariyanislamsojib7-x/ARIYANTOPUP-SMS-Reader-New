package com.ariyantopup.smsreader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class PaymentMonitorService : Service() {
    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences("payment_sms", MODE_PRIVATE)
        if (!prefs.getBoolean("capture_enabled", false)) {
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "ARIYANTOPUP SMS Reader", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows when payment SMS monitoring is active"
            })
        }
    }

    private fun buildNotification(): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_notify_sync)
        .setContentTitle("ARIYANTOPUP SMS Reader is running")
        .setContentText("bKash / Nagad SMS monitoring is enabled")
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .build()

    companion object {
        const val CHANNEL_ID = "ariyantopup_sms_monitor"
        const val NOTIFICATION_ID = 1430
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("payment_sms", Context.MODE_PRIVATE)
        if (prefs.getBoolean("capture_enabled", false)) {
            try {
                val service = Intent(context, PaymentMonitorService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(service)
                else context.startService(service)
            } catch (_: Exception) {
                // Some Android builds restrict automatic starts after reboot; open the app once if needed.
            }
        }

    }
}
