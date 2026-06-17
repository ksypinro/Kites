package com.example.camerappg.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CameraPpgLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF166534),
    onPrimary = Color.White,
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    error = Color(0xFFB91C1C),
    onError = Color.White
)

@Composable
fun CameraPpgTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CameraPpgLightColors,
        typography = MaterialTheme.typography,
        content = content
    )
}

