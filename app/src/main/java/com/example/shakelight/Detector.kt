package com.example.shakelight

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/** One way of deciding "that was the gesture". All of them see the same sensor samples. */
interface Detector {
    fun reset()

    /**
     * Feed one sample (3D vector: rad/s for chop, g for shake). [threshold] comes from the
     * force slider and [shakes] is 2 or 3. Returns true when the gesture is recognised.
     */
    fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long): Boolean
}

enum class Algo(val title: String, val short: String, val blurb: String) {
    FLICK("Flick (one-way)", "Flick", "Fast flicks in one direction. The return stroke is ignored"),
    ALTERNATING("Alternating strokes", "Alt", "Old method: every stroke back and forth must be hard"),
    ANY("Any stroke", "Any", "Counts every hard stroke in either direction. Most lenient"),
    ENERGY("Energy", "Energy", "Adds up the movement over half a second, shape does not matter"),
    SHARP("Sharp start", "Sharp", "Looks for sudden speed-ups, however long the stroke lasts");

    val bit: Int get() = 1 shl ordinal

    fun create(): Detector = when (this) {
        FLICK -> FlickDetector()
        ALTERNATING -> AlternatingDetector()
        ANY -> AnyStrokeDetector()
        ENERGY -> EnergyDetector()
        SHARP -> SharpDetector()
    }
}

class FlickDetector : Detector {
    private val c = FlickChain()
    override fun reset() = c.reset()
    override fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long) =
        c.feed(x, y, z, threshold, shakes, now)
}

class AlternatingDetector : Detector {
    private val c = PeakChain()
    override fun reset() = c.reset()
    override fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long) =
        c.feed(x, y, z, threshold, shakes * 2, now)
}

/** Every hard stroke counts, whatever its direction, so a chop plus its return counts as two. */
class AnyStrokeDetector : Detector {
    private var armed = true
    private var count = 0
    private var lastT = 0L

    override fun reset() {
        armed = true
        count = 0
    }

    override fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long): Boolean {
        val mag = sqrt(x * x + y * y + z * z)
        if (count > 0 && now - lastT > 1000L) count = 0
        if (!armed) {
            if (mag < threshold * 0.5f) armed = true
            return false
        }
        if (mag < threshold) return false
        armed = false
        if (count > 0 && now - lastT < 120L) return false
        count++
        lastT = now
        if (count >= shakes) {
            count = 0
            return true
        }
        return false
    }
}

/** Leaky integrator of movement above half the threshold. Tolerant of lopsided shapes. */
class EnergyDetector : Detector {
    private var e = 0f
    private var lastT = 0L

    override fun reset() {
        e = 0f
        lastT = 0L
    }

    override fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long): Boolean {
        val mag = sqrt(x * x + y * y + z * z)
        val dt = if (lastT == 0L) 0f else minOf(now - lastT, 50L) / 1000f
        lastT = now
        e = e * exp(-dt / TAU) + max(0f, mag - 0.5f * threshold) * dt
        if (e >= LIMIT * threshold * shakes) {
            e = 0f
            return true
        }
        return false
    }

    companion object {
        const val TAU = 0.5f
        const val LIMIT = 0.1f
    }
}

/** Counts moments where the speed jumps up by a lot within 40 ms. */
class SharpDetector : Detector {
    private val t = LongArray(SIZE)
    private val m = FloatArray(SIZE)
    private var head = 0
    private var n = 0
    private var armed = true
    private var count = 0
    private var lastT = 0L

    override fun reset() {
        n = 0
        armed = true
        count = 0
    }

    override fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long): Boolean {
        val mag = sqrt(x * x + y * y + z * z)
        t[head] = now
        m[head] = mag
        head = (head + 1) % SIZE
        if (n < SIZE) n++

        var old = -1f
        var k = 1
        while (k < n) {
            val idx = (head - 1 - k + 2 * SIZE) % SIZE
            if (now - t[idx] >= 40L) {
                old = m[idx]
                break
            }
            k++
        }
        if (old < 0f) return false
        val gain = mag - old

        if (count > 0 && now - lastT > 1000L) count = 0
        if (!armed) {
            if (gain < threshold * 0.3f) armed = true
            return false
        }
        if (gain < threshold * 0.8f) return false
        armed = false
        if (count > 0 && now - lastT < 200L) return false
        count++
        lastT = now
        if (count >= shakes) {
            count = 0
            return true
        }
        return false
    }

    companion object {
        const val SIZE = 24
    }
}
