package com.jimpraise.instru

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun JimTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFFB9A8FF),
            onPrimary = Color(0xFF2B1B7A),
            primaryContainer = Color(0xFF42329A),
            secondary = Color(0xFFFFC857),
            tertiary = Color(0xFFFF7EB6),
            background = Color(0xFF0F0D1A),
            surface = Color(0xFF16132A)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF5B4BDB),
            secondary = Color(0xFFB8860B),
            tertiary = Color(0xFFD6336C),
            background = Color(0xFFFBF9FF),
            surface = Color(0xFFFBF9FF)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
