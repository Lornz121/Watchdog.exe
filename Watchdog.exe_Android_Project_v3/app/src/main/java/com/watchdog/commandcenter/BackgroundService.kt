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
    @Volatile private var cpuDutyPercent = 25
    private var cpuThread: Thread? = null
    private var ramReservation: ByteArray? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        // Allocazione-obiettivo: Android può comunque recuperare memoria quando necessario.
        ramReservation = ByteArray(80 * 1024 * 1024)
        startThermalMonitoring()
        startCpuWorker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START && !running.get()) startCpuWorker()
        return START_STICKY
    }

    private fun startCpuWorker() {
        if (!running.compareAndSet(false, true)) return
        cpuThread = thread(name = "WatchdogCpuWorker", isDaemon = true) {
            var accumulator = 0L
            while (running.get()) {
                val duty = cpuDutyPercent.coerceIn(1, 30)
                val cycleMs = 200L
                val workMs = (cycleMs * duty / 100).coerceAtLeast(2L)
                val until = System.nanoTime() + workMs * 1_000_000L
                while (running.get() && System.nanoTime() < until) {
                    accumulator = accumulator * 1664525L + 1013904223L
                }
                try {
                    Thread.sleep(cycleMs - workMs)
                } catch (_: InterruptedException) {
                    // Il ciclo viene terminato da onDestroy.
                }
            }
            // Evita che il compilatore elimini il lavoro del ciclo.
            if (accumulator == Long.MIN_VALUE) android.util.Log.d("Watchdog", "CPU worker")
        }
    }

    private fun startThermalMonitoring() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val power = getSystemService(POWER_SERVICE) as PowerManager
            val listener = PowerManager.OnThermalStatusChangedListener { status ->
                // Nessun arresto a tempo: il carico viene ridotto progressivamente se il
                // dispositivo si scalda, e torna al livello base quando la temperatura cala.
                cpuDutyPercent = when {
                    status >= PowerManager.THERMAL_STATUS_CRITICAL -> 1
                    status >= PowerManager.THERMAL_STATUS_SEVERE -> 3
                    status >= PowerManager.THERMAL_STATUS_MODERATE -> 8
                    status >= PowerManager.THERMAL_STATUS_LIGHT -> 15
                    else -> 25
                }
                updateNotification()
            }
            thermalListener = listener
            power.addThermalStatusListener(mainExecutor, listener)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Watchdog background service", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Stato del servizio Watchdog" }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("Watchdog.exe attivo")
            .setContentText("Carico CPU controllato: ${cpuDutyPercent}% · RAM obiettivo 80 MB")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .setContentIntent(openApp)
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        running.set(false)
        cpuThread?.interrupt()
        cpuThread = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = thermalListener
            if (listener != null) {
                val power = getSystemService(POWER_SERVICE) as PowerManager
                power.removeThermalStatusChangedListener(listener)
            }
        }
        ramReservation = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
