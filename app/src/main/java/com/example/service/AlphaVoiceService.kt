package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.AlphaCoordinator
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AlphaVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var coordinator: AlphaCoordinator

    override fun onCreate() {
        super.onCreate()
        coordinator = AlphaCoordinator.getInstance(applicationContext)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Uygulama dışındayken sesli komutlara hazır")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        when (intent?.action) {
            ACTION_LISTEN -> {
                updateNotification("Alpha sizi dinliyor...")
                coordinator.startVoiceListening(fromBackground = true)
            }
            ACTION_STOP_SPEECH -> {
                coordinator.voiceController.stopListening()
                coordinator.voiceController.stopSpeaking()
                updateNotification("Uygulama dışındayken sesli komutlara hazır")
            }
            ACTION_STOP_SERVICE -> {
                coordinator.voiceController.stopListening()
                coordinator.voiceController.stopSpeaking()
                serviceScope.launch {
                    coordinator.preferences.setBackgroundVoiceEnabled(false)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }

        return START_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Alpha Arka Plan Sesli Asistan",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Uygulamadan çıkınca Alpha'nın sesli olarak çalışmasını sağlar."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(statusText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun buildNotification(statusText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val listenIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, AlphaVoiceService::class.java).setAction(ACTION_LISTEN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopSpeechIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, AlphaVoiceService::class.java).setAction(ACTION_STOP_SPEECH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val closeServiceIntent = PendingIntent.getService(
            this,
            103,
            Intent(this, AlphaVoiceService::class.java).setAction(ACTION_STOP_SERVICE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Alpha Sesli Asistan Aktif")
            .setContentText(statusText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_btn_speak_now, "Konuş", listenIntent)
            .addAction(android.R.drawable.ic_media_pause, "Durdur", stopSpeechIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Kapat", closeServiceIntent)
            .build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "alpha_voice_bg_channel"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_LISTEN = "com.example.action.ALPHA_LISTEN"
        const val ACTION_STOP_SPEECH = "com.example.action.ALPHA_STOP_SPEECH"
        const val ACTION_STOP_SERVICE = "com.example.action.ALPHA_STOP_SERVICE"

        fun start(context: Context) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return
            }
            val intent = Intent(context, AlphaVoiceService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AlphaVoiceService::class.java))
        }
    }
}
