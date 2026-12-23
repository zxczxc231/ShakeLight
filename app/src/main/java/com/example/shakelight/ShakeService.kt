package com.example.shakelight

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Foreground service that keeps the process (and its sensor listeners) alive. */
class ShakeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tick = Handler(Looper.getMainLooper())
    private val tickRun = object : Runnable {
        override fun run() {
            Engine.refresh()
            tick.postDelayed(this, 60_000L)
        }
    }
    private var collecting = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Store.update { it.copy(background = false) }
                if (!Torch.lit.value) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_LIGHT_OFF -> Torch.turnOff()
        }
        createChannel()
        val n = build(Torch.lit.value, Engine.status.value)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, n)
        }
        if (!collecting) {
            collecting = true
            scope.launch {
                combine(Torch.lit, Engine.status) { l, s -> l to s }.collect { (l, s) ->
                    getSystemService(NotificationManager::class.java).notify(ID, build(l, s))
                }
            }
            tick.postDelayed(tickRun, 60_000L)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        tick.removeCallbacks(tickRun)
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, localized(Store.config.value.language).getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun build(lit: Boolean, s: Engine.Status): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ShakeService::class.java).setAction(ACTION_STOP), flags
        )
        val off = PendingIntent.getService(
            this, 2, Intent(this, ShakeService::class.java).setAction(ACTION_LIGHT_OFF), flags
        )
        val lc = localized(Store.config.value.language)
        val text = lc.getString(
            when {
                lit -> R.string.notif_on
                s == Engine.Status.POCKET -> R.string.status_pocket
                s == Engine.Status.ALWAYS -> R.string.notif_listening
                s == Engine.Status.PAUSED_NIGHT -> R.string.status_night
                s == Engine.Status.PAUSED_BATTERY -> R.string.status_battery
                else -> R.string.notif_ready
            }
        )
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("ShakeLight")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
        if (lit) b.addAction(0, lc.getString(R.string.light_off), off)
        b.addAction(0, lc.getString(R.string.notif_stop), stop)
        return b.build()
    }

    companion object {
        const val CHANNEL = "listen"
        const val ID = 1
        const val ACTION_STOP = "com.example.shakelight.STOP"
        const val ACTION_LIGHT_OFF = "com.example.shakelight.LIGHT_OFF"

        @Volatile
        var running = false
    }
}

/** Starts/stops the service depending on what is needed. */
object ServiceCtl {
    fun sync(ctx: Context) {
        val c = Store.config.value
        val need = (c.shakeEnabled && c.background) || Torch.lit.value
        val i = Intent(ctx, ShakeService::class.java)
        try {
            if (need) {
                if (!ShakeService.running) ctx.startForegroundService(i)
            } else {
                ctx.stopService(i)
            }
        } catch (_: Exception) {
            // Android 12+ refuses to start a foreground service from the background;
            // it will start the next time the app is opened.
        }
    }
}
