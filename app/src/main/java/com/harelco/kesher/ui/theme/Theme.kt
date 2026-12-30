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
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FB),
    surfaceContainer = Color(0xFFF1F3F8),
    surfaceContainerHigh = Color(0xFFE9EBF1),
    surfaceContainerHighest = Color(0xFFE1E3EA),
)

private val DarkScheme = darkColorScheme(
    primary = KesherBlueDark,
    onPrimary = Color(0xFF00275C),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF7FCFFF),
    onSecondary = Color(0xFF00344F),
    background = Color(0xFF101216),
    onBackground = Color(0xFFE3E2E6),
    surface = Color(0xFF101216),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF41474F),
    onSurfaceVariant = Color(0xFFC1C7D0),
    surfaceContainerLowest = Color(0xFF0B0D11),
    surfaceContainerLow = Color(0xFF14171C),
    surfaceContainer = Color(0xFF181B21),
    surfaceContainerHigh = Color(0xFF22262C),
    surfaceContainerHighest = Color(0xFF2D3138),
    outline = Color(0xFF8B919B),
    outlineVariant = Color(0xFF41474F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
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
