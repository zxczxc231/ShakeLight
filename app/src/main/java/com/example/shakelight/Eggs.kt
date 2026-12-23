package com.example.shakelight

import android.content.Context
import android.provider.Settings

/** One card of an easter egg: the text and how big it is drawn. */
data class EggCard(val text: String, val sizeSp: Int)

/**
 * Hidden messages for particular people, picked by the phone's own name (Settings > About
 * phone > Phone name). Each one is shown once per install.
 */
object Eggs {
    private val evelina = listOf(
        EggCard("Евееееее", 52),
        EggCard("Ти успя да го инсталираш.", 34),
        EggCard("Я си признай колко време го гледа като теле в железница", 26),
        EggCard("Значи не си съвсем зле с техниката.", 32),
    )

    private val georgi = listOf(
        EggCard("Чичкааа", 54),
        EggCard("Я кажи колко пъти му тегли майната преди да инсталираш", 26),
        EggCard("Някой ти помогна нали ?", 34),
        EggCard("Еми ти е тази техника си малко на \"вие\"", 30),
    )

    /** The cards to show on this phone right now, or null. Marks the egg as seen. */
    fun pending(ctx: Context): List<EggCard>? = try {
        val name = Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)
            ?.lowercase().orEmpty()
        when {
            ("evelina" in name || "евелина" in name) && !Store.eggSeen("evelina") -> {
                Store.markEggSeen("evelina")
                evelina
            }
            ("georgi" in name || "георги" in name) && !Store.eggSeen("georgi") -> {
                Store.markEggSeen("georgi")
                georgi
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}
