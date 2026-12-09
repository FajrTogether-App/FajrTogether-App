package com.fajr.together.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FajrDarkColors = darkColorScheme(
    primary = Color(0xFF4DB6AC),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005048),
    secondary = Color(0xFFFFB74D),
    background = Color(0xFF0F171A),
    surface = Color(0xFF182429),
    onBackground = Color(0xFFE1E8EB),
    onSurface = Color(0xFFE1E8EB)
)

@Composable
fun FajrTogetherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FajrDarkColors,
        content = content
    )
}
