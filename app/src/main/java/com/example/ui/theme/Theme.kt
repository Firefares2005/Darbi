package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TarikiLightColorScheme = lightColorScheme(
    primary = TarikiColors.DarkCream,
    onPrimary = Color.White,
    primaryContainer = TarikiColors.KeyCream,
    onPrimaryContainer = Color(0xFF2D2924),
    secondary = TarikiColors.DarkCream,
    onSecondary = Color.White,
    background = TarikiColors.Cream,
    onBackground = TarikiColors.TextPrimary,
    surface = TarikiColors.White,
    onSurface = TarikiColors.TextPrimary,
    surfaceVariant = TarikiColors.LightBeige,
    onSurfaceVariant = TarikiColors.TextMuted,
    outline = TarikiColors.Border,
    error = TarikiColors.Error,
    onError = Color.White
)

private val TarikiDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD4B483),
    onPrimary = Color(0xFF3E2D12),
    primaryContainer = Color(0xFF5A462A),
    onPrimaryContainer = Color(0xFFF5EBD8),
    secondary = Color(0xFFD4B483),
    onSecondary = Color(0xFF3E2D12),
    background = TarikiColors.BlackSurface,
    onBackground = Color(0xFFEEE5D3),
    surface = Color(0xFF1C1B17),
    onSurface = Color(0xFFEEE5D3),
    surfaceVariant = Color(0xFF4D4639),
    onSurfaceVariant = Color(0xFFD0C5B4),
    outline = Color(0xFF998F80),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun TarikiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        TarikiDarkColorScheme
    } else {
        TarikiLightColorScheme
    }

    // Wrap with Surface to ensure background color is applied correctly
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography
    ) {
        Surface(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            color = colorScheme.background,
            content = content
        )
    }
}

// Keep MyApplicationTheme for backward-compatibility alias
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // disabled dynamicColor to preserve Tariki's exact brand colors
    content: @Composable () -> Unit
) {
    TarikiTheme(darkTheme = darkTheme, content = content)
}
