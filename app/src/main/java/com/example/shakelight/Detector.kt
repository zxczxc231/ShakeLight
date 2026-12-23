package com.example.shakelight

import androidx.annotation.StringRes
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

enum class Algo(@StringRes val titleRes: Int, val short: String, @StringRes val blurbRes: Int) {
    FLICK(R.string.algo_flick_title, "Flick", R.string.algo_flick_blurb),
    ANY(R.string.algo_any_title, "Any", R.string.algo_any_blurb),
    SHARP(R.string.algo_sharp_title, "Sharp", R.string.algo_sharp_blurb);

    val bit: Int get() = 1 shl ordinal

    fun create(): Detector = when (this) {
        FLICK -> FlickDetector()
        ANY -> AnyStrokeDetector()
        SHARP -> SharpDetector()
    }
}

class FlickDetector : Detector {
    private val c = FlickChain()
    override fun reset() = c.reset()
    override fun feed(x: Float, y: Float, z: Float, threshold: Float, shakes: Int, now: Long) =
        c.feed(x, y, z, threshold, shakes, now)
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
