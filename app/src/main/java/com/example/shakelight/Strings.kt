package com.example.shakelight

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class Language(val code: String, val nativeName: String) {
    EN("en", "English"),
    ES("es", "Español"),
    DE("de", "Deutsch"),
    BG("bg", "Български"),
}

/** A copy of this context whose resources use the app's chosen language, not the phone's. */
fun Context.localized(language: Language): Context {
    val cfg = Configuration(resources.configuration)
    cfg.setLocale(Locale(language.code))
    return createConfigurationContext(cfg)
}

/**
 * The real activity. LocalContext is replaced by a localized copy, which is no longer an
 * Activity, so code that needs the activity reads it from here.
 */
val LocalAct = staticCompositionLocalOf<ComponentActivity> { error("No activity provided") }
