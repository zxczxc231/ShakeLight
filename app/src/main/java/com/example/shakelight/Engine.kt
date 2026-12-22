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

    /** Pause after the light actually switched (or a test hit), so the next gesture works quickly. */
    private const val COOLDOWN_MS = 600L
    private const val CONFIRM_MS = 450L
    private const val FAST_US = 10_000 // 100 Hz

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

    private val detectors = Array(Algo.entries.size) { Algo.entries[it].create() }
    private var cooldownUntil = 0L
    private var confirmPending = false

    private var freefallUntil = 0L
    private var lowGSince = 0L
    private val stepT = LongArray(4)
    private var stepN = 0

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

    /** Test sheet: how many times each method fired, and which fired in the last moment. */
    val algoHits = MutableStateFlow(List(Algo.entries.size) { 0 })
    val algoFlash = MutableStateFlow(0)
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
            algoHits.value = List(Algo.entries.size) { 0 }
            algoFlash.value = 0
        }
        resetChains()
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

    private fun unregisterMotion() {
        accel?.let { sm.unregisterListener(this, it) }
        gyro?.let { sm.unregisterListener(this, it) }
        steps?.let { sm.unregisterListener(this, it) }
    }

    private fun resetChains() {
        for (d in detectors) d.reset()
    }

    /** Feeds one sample to every enabled method (all five while the Test sheet is open). */
    private fun feedDetectors(x: Float, y: Float, z: Float, thr: Float, c: Config, now: Long) {
        var mask = 0
        for (a in Algo.entries) {
            if (!testMode && (c.algos and a.bit) == 0) continue
            if (detectors[a.ordinal].feed(x, y, z, thr, c.shakes, now)) mask = mask or a.bit
        }
        if (mask != 0) onFired(mask, now)
    }

    private fun onFired(mask: Int, now: Long) {
        val c = Store.config.value
        if (testMode) {
            algoHits.value = algoHits.value.mapIndexed { i, n -> if ((mask and (1 shl i)) != 0) n + 1 else n }
            algoFlash.value = algoFlash.value or mask
            main.postDelayed({ algoFlash.value = algoFlash.value and mask.inv() }, 350L)
            if (now >= cooldownUntil) {
                cooldownUntil = now + 700L
                testHits.value = testHits.value + 1
                Vibe.buzz(app, c.vibration)
            }
            return
        }
        trigger(now, mask)
    }

    private fun setMotion(want: Boolean, c: Config) {
        if (want) {
            val wantSteps = c.protection && hasActivityPermission()
            if (!motionOn || motionGesture != c.gesture || stepOn != wantSteps) {
                unregisterMotion()
                gravInit = false
                resetChains()
                lowGSince = 0L
                stepN = 0
                val accelRate = if (c.gesture == Gesture.SHAKE) FAST_US else SensorManager.SENSOR_DELAY_GAME
                accel?.let { sm.registerListener(this, it, accelRate, main) }
                if (c.gesture == Gesture.CHOP) {
                    gyro?.let { sm.registerListener(this, it, FAST_US, main) }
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
                DebugLog.add("listening: ${c.gesture}, steps=${stepOn}, gyro=${gyro != null}")
            }
        } else if (motionOn) {
            unregisterMotion()
            motionOn = false
            stepOn = false
            resetChains()
            DebugLog.add("stopped listening")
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
            Sensor.TYPE_GYROSCOPE -> onGyro(e.values[0], e.values[1], e.values[2], now)
            Sensor.TYPE_STEP_DETECTOR -> onStep(now)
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

        // Free fall = near-zero reading that LASTS. A hard shake or chop only dips for a
        // sample or two, so it must stay low for 100 ms before it counts as a drop.
        val raw = sqrt(x * x + y * y + z * z) / G
        if (raw < 0.35f) {
            if (lowGSince == 0L) lowGSince = now
            if (now - lowGSince >= 100L) freefallUntil = now + 1500
        } else {
            lowGSince = 0L
        }

        val c = Store.config.value
        if (c.gesture != Gesture.SHAKE) return
        val lx = (x - gx) / G
        val ly = (y - gy) / G
        val lz = (z - gz) / G
        publishLive(sqrt(lx * lx + ly * ly + lz * lz))
        feedDetectors(lx, ly, lz, c.forceG, c, now)
    }

    private fun onGyro(x: Float, y: Float, z: Float, now: Long) {
        val c = Store.config.value
        if (c.gesture != Gesture.CHOP) return
        // chop = rotation on any axis; the force slider scales the rad/s threshold
        publishLive(sqrt(x * x + y * y + z * z) / 1.6f)
        feedDetectors(x, y, z, c.forceG * 1.6f, c, now)
    }

    private fun publishLive(v: Float) {
        if (testMode) liveG.value = max(v, liveG.value * 0.96f)
    }

    // ----------------------------------------------------------------- steps

    private fun onStep(now: Long) {
        for (i in 0..2) stepT[i] = stepT[i + 1]
        stepT[3] = now
        if (stepN < 4) stepN++
    }

    /**
     * Walking = four steps in a row at a walking rhythm (0.3 - 1.1 s apart), the latest one
     * recent. A single false step from waving the phone does not count.
     */
    private fun walking(now: Long): Boolean {
        if (stepN < 4 || now - stepT[3] > 1500) return false
        for (i in 0..2) {
            val d = stepT[i + 1] - stepT[i]
            if (d < 300 || d > 1100) return false
        }
        return true
    }

    // ---------------------------------------------------------------- pocket

    private val pocketRunnable = Runnable {
        pocketPending = false
        inPocket = true
        DebugLog.add("pocket: entered")
        val c = Store.config.value
        if (c.pocketGuard && Torch.lit.value) {
            Torch.turnOff()
            DebugLog.add("pocket: light switched off")
        }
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
                DebugLog.add("pocket: left")
                refresh()
            }
        }
    }

    // --------------------------------------------------------------- trigger

    private fun trigger(now: Long, mask: Int) {
        val c = Store.config.value
        if (now < cooldownUntil || confirmPending) return
        val who = Algo.entries.filter { (mask and it.bit) != 0 }.joinToString("+") { it.short }
        DebugLog.add("${c.gesture} detected by $who")
        if (c.protection) {
            if (now < freefallUntil) {
                DebugLog.add("blocked: drop check")
                return
            }
            if (stepOn && walking(now)) {
                DebugLog.add("blocked: walking")
                return
            }
        }
        if (c.pocketGuard && inPocket) {
            DebugLog.add("blocked: in pocket")
            return
        }
        if (!uiVisible && !backgroundAllowed(c)) {
            DebugLog.add("blocked: listening rules")
            return
        }
        if (c.mode == Mode.SCREEN && !uiVisible) return
        // Don't switch yet: wait CONFIRM_MS, then re-check (see confirmRunnable).
        confirmPending = true
        main.postDelayed(confirmRunnable, CONFIRM_MS)
    }

    /**
     * Runs shortly after a gesture was detected. Cancels the switch if, in the meantime,
     * the phone was covered (pocket), dropped, or walking was detected. Nothing has been
     * switched or vibrated before this point, so a cancelled gesture leaves no trace.
     */
    private val confirmRunnable = Runnable {
        confirmPending = false
        val c = Store.config.value
        val now = SystemClock.elapsedRealtime()
        if (c.pocketGuard && (inPocket || near)) {
            DebugLog.add("cancelled: phone covered (proximity)")
            return@Runnable
        }
        if (c.protection) {
            if (now < freefallUntil) {
                DebugLog.add("cancelled: drop check")
                return@Runnable
            }
            if (stepOn && walking(now)) {
                DebugLog.add("cancelled: walking")
                return@Runnable
            }
        }
        if (!uiVisible && !backgroundAllowed(c)) return@Runnable
        if (c.mode == Mode.SCREEN && !uiVisible) return@Runnable
        Vibe.buzz(app, c.vibration)
        Torch.toggle()
        DebugLog.add("light -> ${if (Torch.lit.value) "ON" else "OFF"}")
        // Start the short pause only now, and drop motion left over from this gesture.
        cooldownUntil = SystemClock.elapsedRealtime() + COOLDOWN_MS
        resetChains()
    }
}
