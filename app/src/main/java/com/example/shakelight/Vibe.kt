package com.example.shakelight

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

object Vibe {
    fun buzz(ctx: Context, level: Vib) {
        if (level == Vib.OFF) return
        val v = ctx.getSystemService(Vibrator::class.java) ?: return
        val ms = if (level == Vib.LIGHT) 30L else 160L
        val amp = if (level == Vib.LIGHT) 70 else 255
        try {
            v.vibrate(VibrationEffect.createOneShot(ms, amp))
        } catch (_: Exception) {
        }
    }
}
