package com.example.ruteta.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colores principales
val RutetaPink = Color(0xFFF4A7C5)
val RutetaPinkDark = Color(0xFFEA8FB4)

val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF8F5F7)
val LightText = Color(0xFF29252A)

val DarkBackground = Color(0xFF263746)
val DarkSurface = Color(0xFF304454)
val DarkText = Color(0xFFF4F1F5)

private val LightColors = lightColorScheme(
    primary = RutetaPinkDark,
    onPrimary = Color(0xFF351321),

    secondary = RutetaPink,
    onSecondary = Color(0xFF351321),

    background = LightBackground,
    onBackground = LightText,

    surface = LightSurface,
    onSurface = LightText,

    surfaceVariant = Color(0xFFF0E8ED),
    onSurfaceVariant = Color(0xFF625660),

    outline = Color(0xFFD8CCD3)
)

private val DarkColors = darkColorScheme(
    primary = RutetaPink,
    onPrimary = Color(0xFF351321),

    secondary = RutetaPinkDark,
    onSecondary = Color(0xFF351321),

    background = DarkBackground,
    onBackground = DarkText,

    surface = DarkSurface,
    onSurface = DarkText,

    surfaceVariant = Color(0xFF3B4F60),
    onSurfaceVariant = Color(0xFFD3C7D0),

    outline = Color(0xFF607180)
)

@Composable
fun RutetaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}