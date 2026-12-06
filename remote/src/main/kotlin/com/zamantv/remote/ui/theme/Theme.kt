package com.zamantv.remote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Night = Color(0xFF08090D)
val NightRaised = Color(0xFF101319)
val Panel = Color(0xFF151922)
val PanelHi = Color(0xFF1D2230)
val Amber = Color(0xFFF2B24B)
val AmberSoft = Color(0xFFFFD89A)
val Cream = Color(0xFFF6E7C8)
val Sand = Color(0xFF9A9285)
val Teal = Color(0xFF3FB6A8)
val Coral = Color(0xFFE85D75)

private val RemoteColors = darkColorScheme(
    primary = Amber,
    onPrimary = Night,
    secondary = Teal,
    onSecondary = Night,
    tertiary = Coral,
    background = Night,
    onBackground = Cream,
    surface = Panel,
    onSurface = Cream,
    surfaceVariant = PanelHi,
    onSurfaceVariant = Cream,
    error = Coral,
    onError = Night
)

private val RemoteTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        letterSpacing = 1.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 1.5.sp
    )
)

@Composable
fun ZamanRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RemoteColors,
        typography = RemoteTypography,
        content = content
    )
}
