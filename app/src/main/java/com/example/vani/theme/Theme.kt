package com.example.vani.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

@Composable
fun VaniTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkVaniColors else LightVaniColors

    // Material parts (Switch, dialogs, text fields, ripples) follow VANI's colors too
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = Color.White,
            primaryContainer = colors.torchBg,
            onPrimaryContainer = colors.torch,
            secondary = colors.primaryLight,
            background = colors.bgBottom,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.card,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.cardBorder,
            outlineVariant = colors.divider,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = Color.White,
            primaryContainer = colors.torchBg,
            onPrimaryContainer = colors.torch,
            secondary = colors.primaryLight,
            background = colors.bgBottom,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.bgTop,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.cardBorder,
            outlineVariant = colors.divider,
        )
    }

    CompositionLocalProvider(LocalVaniColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography, // from Type.kt (was not connected before)
            content = content,
        )
    }
}

object VaniTheme {
    val colors: VaniColors
        @Composable @ReadOnlyComposable get() = LocalVaniColors.current
}