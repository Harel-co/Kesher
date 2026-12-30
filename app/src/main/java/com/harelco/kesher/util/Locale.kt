package com.harelco.kesher.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app's own language choice, applied without restarting: the chosen locale is
 * pushed into a configuration context that the whole Compose tree reads from.
 *
 * The language is a display choice only. Hebrew contacts are still searched and shown
 * in the car when the interface is in English.
 */
fun Context.withLanguage(tag: String): Context {
    val locale = Locale(tag)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    return createConfigurationContext(configuration)
}
