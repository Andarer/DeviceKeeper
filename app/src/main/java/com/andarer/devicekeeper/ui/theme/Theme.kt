/**
 * DeviceKeeper visual theme.
 * Author: Andarer (Артур Гиренко)
 * Copyright (c) 2026 Andarer.
 */
package com.andarer.devicekeeper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DeviceKeeperColors = lightColorScheme(
    primary = Color(0xFF245B9E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E3F8),
    onPrimaryContainer = Color(0xFF071B35),
    secondary = Color(0xFF526174),
    secondaryContainer = Color(0xFFE1E8F1),
    background = Color(0xFFF7F8FA),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191C20),
    onSurfaceVariant = Color(0xFF44474E)
)

@Composable
fun DeviceKeeperTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DeviceKeeperColors, content = content)
}
