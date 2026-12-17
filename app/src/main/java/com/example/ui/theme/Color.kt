package com.example.ui.theme

import androidx.compose.ui.graphics.Color

object TarikiColors {
    // Primary Brand Palette (White, Black, Pastel Yellow #FFEE8C)
    val PastelYellow       = Color(0xFFFFEE8C)   // Brand Pastel Yellow (#FFEE8C)
    val PastelYellowDark   = Color(0xFFE5D06C)   // Slightly darker pastel yellow for pressed/border states
    val PastelYellowLight  = Color(0xFFFFF9DB)   // Very light pastel yellow tint for container backgrounds

    // Neutral Palette
    val White              = Color(0xFFFFFFFF)   // Pure White (#FFFFFF)
    val Black              = Color(0xFF000000)   // Pure Black (#000000)
    val BlackSurface       = Color(0xFF121212)   // Dark theme screen background
    val BlackCard          = Color(0xFF1E1E1E)   // Dark theme card surface

    // Brand mapping aliases for codebase compatibility
    val Cream              = Color(0xFFFFFFFF)   // Main light background (Pure White)
    val DarkCream          = Color(0xFFFFEE8C)   // Primary action / accent color (Pastel Yellow #FFEE8C)
    val KeyCream           = Color(0xFFFFF7CB)   // Light Pastel Yellow container for keys

    // Text Colors
    val TextPrimary        = Color(0xFF000000)   // Primary Text (Black)
    val TextMuted          = Color(0xFF666666)   // Secondary Text (Muted Gray)

    // Borders & Dividers
    val Border             = Color(0xFFE0E0E0)   // Light Gray Border
    val LightBeige         = Color(0xFFF5F5F5)   // Secondary surface container (Off-White / Light Gray)

    // Semantic Colors
    val Success            = Color(0xFF2E7D32)   // Success Green
    val Error              = Color(0xFFD32F2F)   // Error Red
    val Warning            = Color(0xFFFFEE8C)   // Pastel Yellow Warning
}
