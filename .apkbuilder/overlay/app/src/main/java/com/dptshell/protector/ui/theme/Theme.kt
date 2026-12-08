package com.dptshell.protector.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// iOS-style dark palette (true-black background, grouped-list row color, system accent colors)
val IosBlack = Color(0xFF000000)
val IosRowBg = Color(0xFF1C1C1E)
val IosRowBgElevated = Color(0xFF2C2C2E)
val IosDivider = Color(0xFF38383A)
val IosSecondaryText = Color(0xFFAEAEB2)

val IosPurple = Color(0xFF9D6BFF)
val IosBlue = Color(0xFF0A84FF)
val IosCyan = Color(0xFF32ADE6)
val IosGreen = Color(0xFF30D158)
val IosOrange = Color(0xFFFF9F0A)
val IosPink = Color(0xFFFF375F)

private val DptShellDarkColors = darkColorScheme(
    primary = IosPurple,
    onPrimary = Color.White,
    background = IosBlack,
    onBackground = Color.White,
    surface = IosRowBg,
    onSurface = Color.White,
    surfaceVariant = IosRowBgElevated,
    onSurfaceVariant = IosSecondaryText,
    error = IosPink,
    onError = Color.White,
    outline = IosDivider
)

@Composable
fun DptShellTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DptShellDarkColors,
        content = content
    )
}
