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
import com.example.MainActivity
import com.example.R
import com.example.audio.SpeakerControllerHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class AutoEqForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            SpeakerControllerHolder.getInstance(applicationContext)
                .setBackgroundAutoEqEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }

        val holder = SpeakerControllerHolder.getInstance(applicationContext)
        val initialFx = holder.audioFxState.value
        val initialNotification = buildNotification(
            deviceName = initialFx.activeDeviceName.ifBlank { "Phone / Bluetooth" },
            presetName = initialFx.selectedPreset.name,
            bassPercent = initialFx.bassStrength / 10,
            boostDb = initialFx.boostDb
        )

        val hasBtConnectPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val started = runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    startForeground(
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && hasBtConnectPermission -> {
                    startForeground(
                        NOTIFICATION_ID,
                        initialNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    )
                }
                else -> {
                    startForeground(NOTIFICATION_ID, initialNotification)
                }
            }
        }.isSuccess

        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            combine(holder.bluetoothState, holder.audioFxState) { bt, fx ->
                val label = if (bt.isConnected) {
                    bt.connectedDeviceName ?: fx.activeDeviceName
                } else {
                    "Phone Speaker / Wired"
                }
                Triple(label, fx.selectedPreset.name, fx.bassStrength / 10 to fx.boostDb)
            }.collect { (deviceLabel, presetLabel, boostPair) ->
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        deviceName = deviceLabel,
                        presetName = presetLabel,
                        bassPercent = boostPair.first,
                        boostDb = boostPair.second
                    )
                )
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(
        deviceName: String,
        presetName: String,
        bassPercent: Int,
        boostDb: Float
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AutoEqForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val boostSuffix = if (boostDb > 0.1f) " · +${String.format("%.1f", boostDb)}dB" else ""
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("System DSP Active · $deviceName")
            .setContentText("YouTube & Apps · $presetName · Bass $bassPercent%$boostSuffix")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "System Audio DSP & Auto-EQ",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps equalizer, bass boost, and loudness active for YouTube and external apps"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "smart_speaker_auto_eq"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_STOP = "com.example.service.ACTION_STOP_AUTO_EQ"

        fun start(context: Context) {
            val intent = Intent(context, AutoEqForegroundService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, AutoEqForegroundService::class.java))
            }
        }
    }
}
