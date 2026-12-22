package com.example.shakelight

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Mode { TORCH, STROBE, SOS, SCREEN }
enum class Gesture { SHAKE, CHOP }
enum class Vib { OFF, LIGHT, STRONG }
enum class ThemePref { SYSTEM, DARK, LIGHT }

data class Config(
    val shakeEnabled: Boolean = true,
    val gesture: Gesture = Gesture.SHAKE,
    /** Peak acceleration in g a shake stroke must exceed. Range 1.5 .. 8.0 */
    val forceG: Float = 4.0f,
    /** Back-and-forth shakes needed (2 or 3) */
    val shakes: Int = 2,
    /** Bitmask of enabled detection methods (see Algo.bit). Default: Flick only. */
    val algos: Int = 1,
    /** Wait after a gesture before switching, 100..600 ms. */
    val confirmMs: Int = 200,
    val protection: Boolean = true,
    val pocketGuard: Boolean = true,
    val autoOffMin: Int = 10,
    val vibration: Vib = Vib.STRONG,
    val background: Boolean = true,
    val onlyAtNight: Boolean = false,
    val pauseBelowPct: Int = 0,
    val brightnessPct: Int = 100,
    val mode: Mode = Mode.TORCH,
    val theme: ThemePref = ThemePref.SYSTEM,
)

object Store {
    private lateinit var prefs: SharedPreferences
    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> = _config.asStateFlow()

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        prefs = ctx.applicationContext.getSharedPreferences("shakelight", Context.MODE_PRIVATE)
        val d = Config()
        _config.value = Config(
            shakeEnabled = prefs.getBoolean("shakeEnabled", d.shakeEnabled),
            gesture = enumOf(prefs.getString("gesture", null), d.gesture),
            forceG = prefs.getFloat("forceG", d.forceG),
            shakes = prefs.getInt("shakes", d.shakes),
            algos = prefs.getInt("algos", d.algos),
            confirmMs = prefs.getInt("confirmMs", d.confirmMs),
            protection = prefs.getBoolean("protection", d.protection),
            pocketGuard = prefs.getBoolean("pocketGuard", d.pocketGuard),
            autoOffMin = prefs.getInt("autoOffMin", d.autoOffMin),
            vibration = enumOf(prefs.getString("vibration", null), d.vibration),
            background = prefs.getBoolean("background", d.background),
            onlyAtNight = prefs.getBoolean("onlyAtNight", d.onlyAtNight),
            pauseBelowPct = prefs.getInt("pauseBelowPct", d.pauseBelowPct),
            brightnessPct = prefs.getInt("brightnessPct", d.brightnessPct),
            mode = enumOf(prefs.getString("mode", null), d.mode),
            theme = enumOf(prefs.getString("theme", null), d.theme),
        )
    }

    fun update(block: (Config) -> Config) {
        _config.update(block)
        if (::prefs.isInitialized) save(_config.value)
    }

    private fun save(c: Config) {
        prefs.edit()
            .putBoolean("shakeEnabled", c.shakeEnabled)
            .putString("gesture", c.gesture.name)
            .putFloat("forceG", c.forceG)
            .putInt("shakes", c.shakes)
            .putInt("algos", c.algos)
            .putInt("confirmMs", c.confirmMs)
            .putBoolean("protection", c.protection)
            .putBoolean("pocketGuard", c.pocketGuard)
            .putInt("autoOffMin", c.autoOffMin)
            .putString("vibration", c.vibration.name)
            .putBoolean("background", c.background)
            .putBoolean("onlyAtNight", c.onlyAtNight)
            .putInt("pauseBelowPct", c.pauseBelowPct)
            .putInt("brightnessPct", c.brightnessPct)
            .putString("mode", c.mode.name)
            .putString("theme", c.theme.name)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOf(s: String?, def: E): E =
        enumValues<E>().firstOrNull { it.name == s } ?: def
}
