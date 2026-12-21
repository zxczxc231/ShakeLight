package com.example.shakelight

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Owns all sensor listening: shake/chop detection, accident protection,
 * pocket detection and the "when to listen" rules.
 *
 * Pocket detection: Samsung's own pocket mode has no public API, so this does the
 * same thing with the same sensors - proximity "near" plus a dark light sensor.
 */
object Engine : SensorEventListener {
    enum class Status { OFF, APP_ONLY, ALWAYS, POCKET, PAUSED_NIGHT, PAUSED_BATTERY }

    private const val G = 9.80665f
    private const val COOLDOWN_MS = 1200L
    private const val CONFIRM_MS = 450L

    private lateinit var app: Context
    private lateinit var sm: SensorManager
    private lateinit var bm: BatteryManager
    private val main = Handler(Looper.getMainLooper())

    private val accel get() = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro get() = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val steps get() = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val prox get() = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val light get() = sm.getDefaultSensor(Sensor.TYPE_LIGHT)

    // ---- state ----
    private var uiVisible = false
    private var testMode = false
    private var motionOn = false
    private var motionGesture = Gesture.SHAKE
    private var stepOn = false
    private var pocketOn = false
    private var batteryPaused = false

    private val chain = PeakChain()
    private var cooldownUntil = 0L
    private var freefallUntil = 0L
    private var lastStepAt = -100_000L
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var gravInit = false

    private var near = false
    private var lux = Float.MAX_VALUE
    private var inPocket = false
    private var pocketPending = false

    /** Live force for the test meter, in g (peak-hold, decays). */
    val liveG = MutableStateFlow(0f)
    val testHits = MutableStateFlow(0)
    val status = MutableStateFlow(Status.OFF)

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        sm = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        bm = app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    }

    fun setUiVisible(v: Boolean) {
        uiVisible = v
        refresh()
    }

    fun setTestMode(v: Boolean) {
        testMode = v
        if (v) {
            testHits.value = 0
            liveG.value = 0f
        }
        refresh()
    }

    // ------------------------------------------------------------------ rules

    private fun nightOk(c: Config): Boolean {
        if (!c.onlyAtNight) return true
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return h >= 18 || h < 7
    }

    private fun updateBatteryPause(c: Config) {
        if (c.pauseBelowPct == 0) {
            batteryPaused = false
            return
        }
        if (bm.isCharging) {
            batteryPaused = false
        } else {
            val lvl = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (lvl in 1 until c.pauseBelowPct) batteryPaused = true
        }
    }

    private fun backgroundAllowed(c: Config) = c.background && nightOk(c) && !batteryPaused

    /** Re-evaluates what should be listening. Cheap; call on any relevant change. */
    fun refresh() {
        if (!::app.isInitialized) return
        val c = Store.config.value
        updateBatteryPause(c)
        val bgOk = backgroundAllowed(c)
        val wantMotion = testMode || (c.shakeEnabled && (uiVisible || bgOk))
        val wantPocket = c.pocketGuard && (wantMotion || Torch.lit.value)
        setMotion(wantMotion, c)
        setPocket(wantPocket)
        if (wantPocket) evalPocket()

        status.value = when {
            !c.shakeEnabled -> Status.OFF
            inPocket && c.pocketGuard -> Status.POCKET
            bgOk -> Status.ALWAYS
            uiVisible || !c.background -> Status.APP_ONLY
            !nightOk(c) -> Status.PAUSED_NIGHT
            else -> Status.PAUSED_BATTERY
        }
    }

    // ---------------------------------------------------------- registration

    private fun hasActivityPermission(): Boolean =
        Build.VERSION.SDK_INT < 29 ||
            app.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    private fun setMotion(want: Boolean, c: Config) {
        if (want) {
            val wantSteps = c.protection && hasActivityPermission()
            if (!motionOn || motionGesture != c.gesture || stepOn != wantSteps) {
                sm.unregisterListener(this, accel)
                gyro?.let { sm.unregisterListener(this, it) }
                steps?.let { sm.unregisterListener(this, it) }
                gravInit = false
                chain.reset()
                accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, main) }
                if (c.gesture == Gesture.CHOP) {
                    gyro?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, main) }
                }
                stepOn = false
                if (wantSteps) {
                    steps?.let {
                        sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, main)
                        stepOn = true
                    }
                }
                motionOn = true
                motionGesture = c.gesture
            }
        } else if (motionOn) {
            sm.unregisterListener(this, accel)
            gyro?.let { sm.unregisterListener(this, it) }
            steps?.let { sm.unregisterListener(this, it) }
            motionOn = false
            stepOn = false
            chain.reset()
        }
    }

    private fun setPocket(want: Boolean) {
        if (want && !pocketOn) {
            prox?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, main) }
            light?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, main) }
            pocketOn = true
        } else if (!want && pocketOn) {
            prox?.let { sm.unregisterListener(this, it) }
            light?.let { sm.unregisterListener(this, it) }
            pocketOn = false
            main.removeCallbacks(pocketRunnable)
            pocketPending = false
            near = false
            lux = Float.MAX_VALUE
            inPocket = false
        }
    }

    // --------------------------------------------------------------- sensors

    override fun onSensorChanged(e: SensorEvent) {
        val now = SystemClock.elapsedRealtime()
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> onAccel(e.values[0], e.values[1], e.values[2], now)
            Sensor.TYPE_GYROSCOPE -> onGyro(e.values[0], now)
            Sensor.TYPE_STEP_DETECTOR -> lastStepAt = now
            Sensor.TYPE_PROXIMITY -> {
                near = e.values[0] < min(e.sensor.maximumRange, 5f)
                evalPocket()
            }
            Sensor.TYPE_LIGHT -> {
                lux = e.values[0]
                evalPocket()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun onAccel(x: Float, y: Float, z: Float, now: Long) {
        if (!gravInit) {
            gx = x; gy = y; gz = z
            gravInit = true
        } else {
            gx = 0.9f * gx + 0.1f * x
            gy = 0.9f * gy + 0.1f * y
            gz = 0.9f * gz + 0.1f * z
        }
        if (sqrt(x * x + y * y + z * z) / G < 0.35f) freefallUntil = now + 1500

        val c = Store.config.value
        if (c.gesture != Gesture.SHAKE) return
        val hit = chain.feed((x - gx) / G, (y - gy) / G, (z - gz) / G, c.forceG, c.shakes * 2, now)
        publishLive(chain.live)
        if (hit) trigger(now)
    }

    private fun onGyro(rate: Float, now: Long) {
        val c = Store.config.value
        if (c.gesture != Gesture.CHOP) return
        // chop = quick wrist flick about the phone's x axis; force slider scales rad/s
        val hit = chain.feed(rate, 0f, 0f, c.forceG * 1.6f, c.shakes * 2, now)
        publishLive(chain.live / 1.6f)
        if (hit) trigger(now)
    }

    private fun publishLive(v: Float) {
        if (testMode) liveG.value = max(v, liveG.value * 0.96f)
    }

    // ---------------------------------------------------------------- pocket

    private val pocketRunnable = Runnable {
        pocketPending = false
        inPocket = true
        val c = Store.config.value
        if (c.pocketGuard && Torch.lit.value) Torch.turnOff()
        refresh()
    }

    private fun evalPocket() {
        val lit = Torch.lit.value
        // With the flash on, light bounces around inside the pocket, so rely on the
        // proximity sensor alone (held a bit longer to avoid a thumb over the sensor).
        val dark = light == null || lux < 4f
        val cond = near && (lit || dark)
        if (cond) {
            if (!inPocket && !pocketPending) {
                pocketPending = true
                main.postDelayed(pocketRunnable, if (lit) 2500L else 1200L)
            }
        } else {
            main.removeCallbacks(pocketRunnable)
            pocketPending = false
            if (inPocket) {
                inPocket = false
                refresh()
            }
        }
    }

    // --------------------------------------------------------------- trigger

    private fun trigger(now: Long) {
        val c = Store.config.value
        if (now < cooldownUntil) return
        if (testMode) {
            cooldownUntil = now + COOLDOWN_MS
            testHits.value = testHits.value + 1
            Vibe.buzz(app, c.vibration)
            return
        }
        if (c.protection) {
            if (now < freefallUntil) return
            if (stepOn && now - lastStepAt < 2500) return
        }
        if (c.pocketGuard && inPocket) return
        if (!uiVisible && !backgroundAllowed(c)) return
        if (c.mode == Mode.SCREEN && !uiVisible) return
        if (confirmPending) return
        // Don't switch yet: wait CONFIRM_MS, then re-check (see confirmRunnable).
        cooldownUntil = now + COOLDOWN_MS
        confirmPending = true
        main.postDelayed(confirmRunnable, CONFIRM_MS)
    }

    private var confirmPending = false

    /**
     * Runs shortly after a shake was detected. Cancels the switch if, in the meantime,
     * the phone was covered (pocket), dropped, or a step was taken. Nothing has been
     * switched or vibrated before this point, so a cancelled shake leaves no trace.
     */
    private val confirmRunnable = Runnable {
        confirmPending = false
        val c = Store.config.value
        val now = SystemClock.elapsedRealtime()
        if (c.pocketGuard && (inPocket || near)) return@Runnable
        if (c.protection) {
            if (now < freefallUntil) return@Runnable
            if (stepOn && now - lastStepAt < 2500) return@Runnable
        }
        if (!uiVisible && !backgroundAllowed(c)) return@Runnable
        if (c.mode == Mode.SCREEN && !uiVisible) return@Runnable
        Vibe.buzz(app, c.vibration)
        Torch.toggle()
    }
}
