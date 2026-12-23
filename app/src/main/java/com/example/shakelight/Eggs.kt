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

    /** The cards to show on this phone right now, or null. Marks the egg as seen. */
    fun pending(ctx: Context): List<EggCard>? = try {
        val name = Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)
            ?.lowercase().orEmpty()
        if (("evelina" in name || "евелина" in name) && !Store.eggSeen("evelina")) {
            Store.markEggSeen("evelina")
            evelina
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}
