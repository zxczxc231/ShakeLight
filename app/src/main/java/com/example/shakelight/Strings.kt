package com.example.shakelight

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.ComponentActivity
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class Language(val code: String, val nativeName: String) {
    EN("en", "English"),
    ES("es", "Español"),
    DE("de", "Deutsch"),
    BG("bg", "Български"),
}

/**
 * This context with its resources switched to the app's chosen language, not the phone's.
 * It is a wrapper around the original, so the activity can still be found underneath it
 * (the back handler and the permission launchers look for it there).
 */
fun Context.localized(language: Language): Context {
    val cfg = Configuration(resources.configuration)
    cfg.setLocale(Locale(language.code))
    val localizedResources: Resources = createConfigurationContext(cfg).resources
    return object : ContextWrapper(this) {
        override fun getResources(): Resources = localizedResources
    }
}

/**
 * The real activity. LocalContext is replaced by a localized copy, which is no longer an
 * Activity, so code that needs the activity reads it from here.
 */
val LocalAct = staticCompositionLocalOf<ComponentActivity> { error("No activity provided") }
