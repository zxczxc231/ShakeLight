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
    /** Bitmask of enabled detection methods (see Algo.bit). Default: Flick only. 0 means none. */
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
    val theme: ThemePref = ThemePref.DARK,
    /** 0..7 = preset accent (see Accents), 8 = custom colour. */
    val accent: Int = 0,
    /** Custom accent as ARGB. */
    val customAccent: Int = 0xFFFF4D8D.toInt(),
    val language: Language = Language.EN,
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
            algos = loadAlgos(d.algos),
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
            theme = enumOf(prefs.getString("theme2", null), d.theme),
            accent = prefs.getInt("accent", d.accent).coerceIn(0, 8),
            customAccent = prefs.getInt("customAccent", d.customAccent),
            language = if (prefs.contains("language")) {
                enumOf(prefs.getString("language", null), d.language)
            } else {
                // First launch after install: use the phone's language if the app has it,
                // otherwise English. Saved right away, so later changes are the user's own.
                detectLanguage().also { prefs.edit().putString("language", it.name).apply() }
            },
        )
    }

    /** The phone's language if it is one of the built-in ones, otherwise English. */
    private fun detectLanguage(): Language {
        val code = java.util.Locale.getDefault().language
        return Language.entries.firstOrNull { it.code == code } ?: Language.EN
    }

    /**
     * Detection methods used to be Flick, Alternating, Any, Energy, Sharp (bits 0..4). Alternating
     * and Energy are gone, so old settings are converted once. A removed method that was the only
     * one on falls back to Flick.
     */
    private fun loadAlgos(def: Int): Int {
        if (prefs.contains("algos2")) return prefs.getInt("algos2", def).and(0b111)
        if (!prefs.contains("algos")) return def
        val old = prefs.getInt("algos", 1)
        var m = (old and 1) or (((old shr 2) and 1) shl 1) or (((old shr 4) and 1) shl 2)
        if (m == 0 && old != 0) m = 1
        return m
    }

    /** Easter eggs are shown once per install; this remembers which ones were shown. */
    fun eggSeen(key: String): Boolean = ::prefs.isInitialized && prefs.getBoolean("egg_$key", false)

    fun markEggSeen(key: String) {
        if (::prefs.isInitialized) prefs.edit().putBoolean("egg_$key", true).apply()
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
            .putInt("algos2", c.algos)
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
            .putString("theme2", c.theme.name)
            .putInt("accent", c.accent)
            .putInt("customAccent", c.customAccent)
            .putString("language", c.language.name)
            .apply()
    }

    private inline fun <reified E : Enum<E>> enumOf(s: String?, def: E): E =
        enumValues<E>().firstOrNull { it.name == s } ?: def
}
