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
    primary = TarikiColors.PastelYellow,
    onPrimary = TarikiColors.Black,
    primaryContainer = TarikiColors.KeyCream,
    onPrimaryContainer = TarikiColors.Black,
    secondary = TarikiColors.Black,
    onSecondary = TarikiColors.White,
    background = TarikiColors.White,
    onBackground = TarikiColors.Black,
    surface = TarikiColors.White,
    onSurface = TarikiColors.Black,
    surfaceVariant = TarikiColors.LightBeige,
    onSurfaceVariant = TarikiColors.TextMuted,
    outline = TarikiColors.Border,
    error = TarikiColors.Error,
    onError = TarikiColors.White
)

private val TarikiDarkColorScheme = darkColorScheme(
    primary = TarikiColors.PastelYellow,
    onPrimary = TarikiColors.Black,
    primaryContainer = Color(0xFF33301C),
    onPrimaryContainer = TarikiColors.PastelYellow,
    secondary = TarikiColors.White,
    onSecondary = TarikiColors.Black,
    background = TarikiColors.BlackSurface,
    onBackground = TarikiColors.White,
    surface = TarikiColors.BlackCard,
    onSurface = TarikiColors.White,
    surfaceVariant = Color(0xFF2C2C2C),
    onSurfaceVariant = Color(0xFFCCCCCC),
    outline = Color(0xFF444444),
    error = Color(0xFFCF6679),
    onError = TarikiColors.Black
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
