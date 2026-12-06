package com.zamantv.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Nostalgic broadcast palette: deep CRT black, warm valve amber, dusty cream,
// a little teal from 90s station idents and a warning red for "off air".
val Ink = Color(0xFF07080C)
val DeepInk = Color(0xFF040509)
val Panel = Color(0xFF101319)
val PanelRaised = Color(0xFF171B24)
val Amber = Color(0xFFF2B24B)
val AmberSoft = Color(0xFFFFD89A)
val Cream = Color(0xFFF6E7C8)
val Muted = Color(0xFF8C8578)
val Teal = Color(0xFF3FB6A8)
val SignalRed = Color(0xFFE85D75)
val Scanline = Color(0x14000000)

val DisplayFamily = FontFamily.SansSerif
val MonoFamily = FontFamily.Monospace

private val TvColors = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    secondary = Teal,
    onSecondary = Ink,
    tertiary = SignalRed,
    background = Ink,
    onBackground = Cream,
    surface = Panel,
    onSurface = Cream,
    surfaceVariant = PanelRaised,
    onSurfaceVariant = Cream,
    error = SignalRed,
    onError = Ink
)

private val TvTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Black,
        fontSize = 64.sp,
        letterSpacing = 6.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        letterSpacing = 2.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = 1.sp
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = 1.sp
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        letterSpacing = 0.5.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = Muted
    ),
    labelLarge = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp
    )
)

@Composable
fun ZamanTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TvColors,
        typography = TvTypography,
        content = content
    )
}
