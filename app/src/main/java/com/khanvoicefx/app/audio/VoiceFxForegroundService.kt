package com.khanvoicefx.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.khanvoicefx.app.MainActivity

/**
 * Foreground microphone service keeping low-latency Oboe processing stable
 * while the screen dims or the user checks notifications.
 */
class VoiceFxForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            sendBroadcast(Intent(BROADCAST_STOP_REQUESTED).setPackage(packageName))
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val effectName = intent?.getStringExtra(EXTRA_EFFECT_NAME) ?: "Normal Voice"
        ensureNotificationChannel()
        val notification = buildNotification(effectName)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_NOT_STICKY
    }

    private fun stopSelfCleanly() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Live Voice Processing",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Active while KHAN VOICE FX microphone processing is running"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(effectName: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, VoiceFxForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("KHAN VOICE FX")
            .setContentText("Live Mic Active • $effectName")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop Mic", stopPendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "khan_voice_fx_live"
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_STOP = "com.khanvoicefx.app.action.STOP_SERVICE"
        private const val EXTRA_EFFECT_NAME = "extra_effect_name"
        const val BROADCAST_STOP_REQUESTED = "com.khanvoicefx.app.action.BROADCAST_STOP"

        fun start(context: Context, effectName: String) {
            val intent = Intent(context, VoiceFxForegroundService::class.java).apply {
                putExtra(EXTRA_EFFECT_NAME, effectName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, VoiceFxForegroundService::class.java))
        }
    }
}
