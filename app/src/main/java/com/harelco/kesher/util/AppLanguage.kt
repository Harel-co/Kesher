package com.harelco.kesher.util

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The language the app is set to, independent of the device. MainActivity provides the
 * value he picked in settings, so dates and day names follow the same language as the
 * rest of the text instead of whatever the phone is set to.
 */
val LocalAppLanguage = staticCompositionLocalOf { "he" }
