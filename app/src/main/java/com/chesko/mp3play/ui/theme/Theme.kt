package com.chesko.mp3play.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = MusicAccentPurple,
    secondary = MusicAccentBlue,
    tertiary = MusicAccentPurple.copy(alpha = 0.7f),
    background = MusicBackground,
    surface = MusicSurface,
    surfaceVariant = MusicSurfaceVariant,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = MusicOnBackground,
    onSurface = MusicOnSurface,
    onSurfaceVariant = MusicTextSecondary,
    outline = GlassBorder
)

private val LightColorScheme = lightColorScheme(
    primary = MusicAccentPurple,
    secondary = MusicAccentBlue,
    tertiary = MusicAccentPurple.copy(alpha = 0.7f),
    background = Color(0xFFF8F9FE),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F4F9),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF1A1C1E),
    onSurface = Color(0xFF1A1C1E),
    onSurfaceVariant = Color(0xFF44474E),
    outline = Color(0xFF74777F)
)

@Composable
fun VibeMusicTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
