package com.momento.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Midnight Navy, Deep Blue, and Turquoise accents from the MOMENTO brief. */
val MidnightNavy = Color(0xFF0A1A2F)
val DeepBlue = Color(0xFF13406E)
val Turquoise = Color(0xFF2EC4B6)
val TurquoiseSoft = Color(0xFF8FE3DA)
val Amber = Color(0xFFF4B942)
val Coral = Color(0xFFFF7A59)

private val DarkScheme = darkColorScheme(
    primary = Turquoise,
    onPrimary = MidnightNavy,
    primaryContainer = DeepBlue,
    onPrimaryContainer = Color(0xFFE6F7F5),
    secondary = TurquoiseSoft,
    onSecondary = MidnightNavy,
    secondaryContainer = Color(0xFF1B3A57),
    onSecondaryContainer = Color(0xFFD7F5F1),
    tertiary = Amber,
    onTertiary = MidnightNavy,
    background = MidnightNavy,
    onBackground = Color(0xFFE8F1FF),
    surface = Color(0xFF10263F),
    onSurface = Color(0xFFE8F1FF),
    surfaceVariant = Color(0xFF1A3350),
    onSurfaceVariant = Color(0xFFA9BDD6),
    outline = Color(0xFF3F5B7A),
    error = Color(0xFFFF6B6B),
    onError = MidnightNavy,
)

private val LightScheme = lightColorScheme(
    primary = DeepBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFEFEB),
    onPrimaryContainer = MidnightNavy,
    secondary = Color(0xFF0E8C82),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF4F1),
    onSecondaryContainer = MidnightNavy,
    tertiary = Color(0xFFB7791F),
    onTertiary = Color.White,
    background = Color(0xFFF3F8FD),
    onBackground = MidnightNavy,
    surface = Color.White,
    onSurface = MidnightNavy,
    surfaceVariant = Color(0xFFE4EDF7),
    onSurfaceVariant = Color(0xFF41546E),
    outline = Color(0xFF8FA3BC),
    error = Color(0xFFC62828),
    onError = Color.White,
)

@Composable
fun MomentoTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = Typography(),
        content = content,
    )
}
