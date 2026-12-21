package com.watchdog.commandcenter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class BackgroundService : Service() {

    companion object {
        const val ACTION_START = "com.watchdog.commandcenter.START"
        private const val CHANNEL_ID = "watchdog_background"
        private const val NOTIFICATION_ID = 7301
    }

    private val running = AtomicBoolean(false)

    @Volatile
    private var thermalStatus = PowerManager.THERMAL_STATUS_NONE

    private var workerThread: Thread? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        startThermalMonitoring()
        startWorker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START && !running.get()) {
            startWorker()
        }
        return START_STICKY
    }

    private fun startWorker() {
        if (!running.compareAndSet(false, true)) return

        workerThread = thread(name = "WatchdogWorker", isDaemon = true) {
            while (running.get()) {
                try {
                    // Qui metti il lavoro vero del servizio.
                    // Esempio: controllo periodico leggero ogni secondo.
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }

    private fun startThermalMonitoring() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        val power = getSystemService(POWER_SERVICE) as PowerManager
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            thermalStatus = status
            updateNotification()
        }

        thermalListener = listener
        power.addThermalStatusChangedListener(listener)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Watchdog Background",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val open = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("Watchdog.exe attivo")
            .setContentText("Stato termico: $thermalStatus")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        running.set(false)
        workerThread?.interrupt()
        workerThread = null
        thermalListener = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
