package com.example.shakelight

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Flashlight control. Uses the Android 13+ torch strength API so the app slider
 * and the system (Samsung) flashlight slider stay in sync in both directions.
 */
object Torch {
    private var cm: CameraManager? = null
    private var camId: String? = null
    private var maxLevel = 1
    private val main = Handler(Looper.getMainLooper())

    private val _lit = MutableStateFlow(false)
    val lit: StateFlow<Boolean> = _lit.asStateFlow()
    val available: Boolean get() = camId != null

    private var patternRunning = false
    private var pattern: List<Pair<Boolean, Long>> = emptyList()
    private var patternIdx = 0

    private val step = object : Runnable {
        override fun run() {
            if (!patternRunning) return
            val (on, ms) = pattern[patternIdx]
            hw(on)
            patternIdx = (patternIdx + 1) % pattern.size
            main.postDelayed(this, ms)
        }
    }
    private val autoOff = Runnable { turnOff() }

    private val strobePattern = listOf(true to 70L, false to 70L)

    private val sosPattern: List<Pair<Boolean, Long>> by lazy {
        val u = 180L
        val out = ArrayList<Pair<Boolean, Long>>()
        val letters = listOf(listOf(1, 1, 1), listOf(3, 3, 3), listOf(1, 1, 1)) // S O S
        letters.forEachIndexed { li, letter ->
            letter.forEachIndexed { i, len ->
                out.add(true to len * u)
                val gap = when {
                    i < letter.size - 1 -> 1
                    li == letters.lastIndex -> 7
                    else -> 3
                }
                out.add(false to gap * u)
            }
        }
        out
    }

    fun init(ctx: Context) {
        if (cm != null) return
        val m = ctx.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cm = m
        try {
            for (id in m.cameraIdList) {
                val ch = m.getCameraCharacteristics(id)
                if (ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) continue
                val back = ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                if (camId == null || back) {
                    camId = id
                    maxLevel = if (Build.VERSION.SDK_INT >= 33) {
                        ch.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    } else 1
                }
                if (back) break
            }
        } catch (_: CameraAccessException) {
        }

        m.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId != camId || patternRunning) return
                if (Store.config.value.mode == Mode.TORCH && _lit.value != enabled) {
                    _lit.value = enabled
                    if (!enabled) main.removeCallbacks(autoOff)
                }
            }

            // Fires when the system flashlight slider (or anything else) changes the strength.
            override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                if (cameraId != camId || maxLevel <= 1 || patternRunning) return
                if (newStrengthLevel == levelFor(Store.config.value.brightnessPct)) return
                val pct = (newStrengthLevel * 100f / maxLevel).roundToInt().coerceIn(1, 100)
                Store.update { it.copy(brightnessPct = pct) }
            }
        }, main)
    }

    private fun levelFor(pct: Int): Int =
        (maxLevel * pct / 100.0).roundToInt().coerceIn(1, maxLevel)

    private fun hw(on: Boolean) {
        val m = cm ?: return
        val id = camId ?: return
        try {
            if (on && Build.VERSION.SDK_INT >= 33 && maxLevel > 1) {
                m.turnOnTorchWithStrengthLevel(id, levelFor(Store.config.value.brightnessPct))
            } else {
                m.setTorchMode(id, on)
            }
        } catch (_: CameraAccessException) {
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun startPattern(p: List<Pair<Boolean, Long>>) {
        pattern = p
        patternIdx = 0
        patternRunning = true
        main.post(step)
    }

    private fun stopPattern() {
        patternRunning = false
        main.removeCallbacks(step)
    }

    fun toggle() {
        if (_lit.value) turnOff() else turnOn()
    }

    fun turnOn() {
        stopPattern()
        when (Store.config.value.mode) {
            Mode.TORCH -> hw(true)
            Mode.STROBE -> startPattern(strobePattern)
            Mode.SOS -> startPattern(sosPattern)
            Mode.SCREEN -> Unit
        }
        _lit.value = true
        main.removeCallbacks(autoOff)
        val min = Store.config.value.autoOffMin
        if (min > 0) main.postDelayed(autoOff, min * 60_000L)
    }

    fun turnOff() {
        stopPattern()
        main.removeCallbacks(autoOff)
        if (Store.config.value.mode != Mode.SCREEN) hw(false)
        _lit.value = false
    }

    fun setMode(m: Mode) {
        turnOff()
        Store.update { it.copy(mode = m) }
    }

    fun setBrightness(pct: Int) {
        Store.update { it.copy(brightnessPct = pct.coerceIn(1, 100)) }
        if (_lit.value && Store.config.value.mode == Mode.TORCH) hw(true)
    }
}
