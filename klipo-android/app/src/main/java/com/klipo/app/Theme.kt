package com.klipo.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KlipoColors = darkColorScheme(
    primary = Color(0xFF8B7CFF),
    onPrimary = Color(0xFF14102E),
    secondary = Color(0xFF2DD4BF),
    background = Color(0xFF0F1220),
    onBackground = Color(0xFFECEBFF),
    surface = Color(0xFF181C31),
    onSurface = Color(0xFFECEBFF),
    surfaceVariant = Color(0xFF232844),
    onSurfaceVariant = Color(0xFFA7ABCB),
    error = Color(0xFFFF6B7A)
)

@Composable
fun KlipoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KlipoColors, content = content)
}
