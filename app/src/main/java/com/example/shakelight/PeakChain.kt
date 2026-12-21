package com.example.shakelight

import kotlin.math.sqrt

/**
 * Detects a chain of strong strokes that alternate in direction (back-and-forth).
 * Feed it a 3D vector per sample; it returns true once [needed] alternating peaks
 * have arrived with no pause longer than [MAX_GAP_MS] between them.
 */
class PeakChain {
    private var inExcursion = false
    private var maxMag = 0f
    private var px = 0f
    private var py = 0f
    private var pz = 0f
    private var lx = 0f
    private var ly = 0f
    private var lz = 0f
    private var lastPeakT = 0L
    private var startT = 0L
    private var count = 0

    /** Magnitude of the latest sample (same unit as the input). */
    var live = 0f
        private set

    fun reset() {
        inExcursion = false
        count = 0
        live = 0f
    }

    fun feed(x: Float, y: Float, z: Float, threshold: Float, needed: Int, now: Long): Boolean {
        val mag = sqrt(x * x + y * y + z * z)
        live = mag
        if (count > 0 && (now - lastPeakT > MAX_GAP_MS || now - startT > MAX_CHAIN_MS)) count = 0

        if (!inExcursion) {
            if (mag > threshold) {
                inExcursion = true
                maxMag = mag
                px = x; py = y; pz = z
            }
            return false
        }
        if (mag > maxMag) {
            maxMag = mag
            px = x; py = y; pz = z
        }
        if (mag >= threshold * 0.6f) return false

        // excursion finished -> one peak with direction (px, py, pz)
        inExcursion = false
        val opposite = (px * lx + py * ly + pz * lz) < 0f
        if (count > 0 && opposite) {
            count++
        } else {
            count = 1
            startT = now
        }
        lx = px; ly = py; lz = pz
        lastPeakT = now
        if (count >= needed) {
            count = 0
            return true
        }
        return false
    }

    companion object {
        const val MAX_GAP_MS = 600L
        const val MAX_CHAIN_MS = 2500L
    }
}
