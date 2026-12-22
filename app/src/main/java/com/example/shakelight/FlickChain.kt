package com.example.shakelight

import kotlin.math.sqrt

/**
 * Chop detector: counts fast flicks in ONE direction. The slower return stroke of a
 * karate chop points the opposite way and is ignored, so lopsided chops still count.
 * Works on the full 3D rotation-rate vector, so it doesn't matter which way the wrist turns.
 */
class FlickChain {
    private var armed = true
    private var count = 0
    private var dx = 0f
    private var dy = 0f
    private var dz = 0f
    private var dm = 0f
    private var lastT = 0L

    /** Magnitude of the latest sample (rad/s). */
    var live = 0f
        private set

    fun reset() {
        armed = true
        count = 0
        live = 0f
    }

    fun feed(x: Float, y: Float, z: Float, threshold: Float, needed: Int, now: Long): Boolean {
        val mag = sqrt(x * x + y * y + z * z)
        live = mag
        if (count > 0 && now - lastT > MAX_GAP_MS) count = 0

        if (!armed) {
            if (mag < threshold * 0.5f) armed = true
            return false
        }
        if (mag < threshold) return false

        // rising edge of a flick; it is consumed until the rate falls back down
        armed = false
        if (count > 0) {
            if (now - lastT < MIN_GAP_MS) return false
            // strongly opposite direction = the return stroke -> ignore it
            if (x * dx + y * dy + z * dz < -0.3f * mag * dm) return false
        } else {
            dx = x; dy = y; dz = z
            dm = mag
        }
        count++
        lastT = now
        if (count >= needed) {
            count = 0
            return true
        }
        return false
    }

    companion object {
        const val MIN_GAP_MS = 180L
        const val MAX_GAP_MS = 1000L
    }
}
