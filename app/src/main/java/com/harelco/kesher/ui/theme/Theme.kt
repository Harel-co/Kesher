package com.harelco.kesher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val KesherBlue = Color(0xFF0B57D0)
private val KesherBlueDark = Color(0xFFA8C7FA)

private val LightScheme = lightColorScheme(
    primary = KesherBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF00639B),
    surface = Color(0xFFFDFCFF),
    surfaceVariant = Color(0xFFE1E2EC),
)

private val DarkScheme = darkColorScheme(
    primary = KesherBlueDark,
    onPrimary = Color(0xFF00275C),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF7FCFFF),
    surface = Color(0xFF111318),
    surfaceVariant = Color(0xFF44474F),
)

/**
 * Material 3 with the phone's own palette where Android 12+ offers one, so the app
 * sits next to Google's dialer instead of fighting it.
 */
@Composable
fun KesherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
