package com.lithiofactor.launcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun LithioTheme(
    dark: Boolean,
    accent: Color,
    content: @Composable () -> Unit
) {
    val colors = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF10131B),
            secondary = Color(0xFF9AADE5),
            background = Color(0xFF080B12),
            onBackground = Color(0xFFF4F6FB),
            surface = Color(0xFF121722),
            onSurface = Color(0xFFF4F6FB),
            surfaceVariant = Color(0xFF202838),
            onSurfaceVariant = Color(0xFFB8C1D1),
            outline = Color(0xFF485366)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = Color(0xFF52658B),
            background = Color(0xFFF2F4F8),
            onBackground = Color(0xFF151A25),
            surface = Color(0xFFF9FAFC),
            onSurface = Color(0xFF151A25),
            surfaceVariant = Color(0xFFE7EAF0),
            onSurfaceVariant = Color(0xFF596273),
            outline = Color(0xFFB8C0CC)
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
