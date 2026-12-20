package com.docscankit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PrimaryBlue = Color(0xFF2563EB)
val PrimaryBlueDark = Color(0xFF1E40AF)
val PrimaryBlueSoft = Color(0xFFEFF6FF)
val PrimaryDark = Color(0xFF0F172A)
val TextSecondary = Color(0xFF475569)
val TextMuted = Color(0xFF94A3B8)
val TrustGreen = Color(0xFF059669)
val TrustGreenBg = Color(0xFFECFDF5)
val WarningAmber = Color(0xFFD97706)
val WarningAmberBg = Color(0xFFFFFBEB)
val SurfaceBg = Color(0xFFF1F5F9)
val CardWhite = Color(0xFFFFFFFF)
val BorderGray = Color(0xFFE2E8F0)
val GuideAccent = Color(0xFFF97316)

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    secondary = TrustGreen,
    onSecondary = Color.White,
    background = SurfaceBg,
    onBackground = PrimaryDark,
    surface = CardWhite,
    onSurface = PrimaryDark,
    outline = BorderGray
)

@Composable
fun DocScanKitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
