package com.wristify.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

val SpotifyGreen = Color(0xFF1ED760)
val SpotifyDarkBg = Color(0xFF07090C)
val SurfaceCard = Color(0xFF171C24)
val TextPrimary = Color(0xFFF5F7FA)
val TextSecondary = Color(0xFF9AA4B4)

private val WristifyColors = Colors(
    primary = SpotifyGreen,
    primaryVariant = Color(0xFF1DB954),
    secondary = Color(0xFF283142),
    background = SpotifyDarkBg,
    surface = SurfaceCard,
    onPrimary = Color(0xFF05130A),
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

@Composable
fun WristifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = WristifyColors,
        content = content
    )
}
