package com.raulalvarado.nakama.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import com.raulalvarado.nakama.R

val NakamaBg = Color(0xFF07080A)
val NakamaBg2 = Color(0xFF0B0D11)
val NakamaSurface = Color(0xFF11151B)
val NakamaSurface2 = Color(0xFF171C24)
val NakamaRed = Color(0xFFE11D2E)
val NakamaRed2 = Color(0xFFFF3B4E)
val NakamaText = Color(0xFFF4F0E8)
val NakamaMuted = Color(0xFF9AA3AF)
val NakamaCyan = Color(0xFF6EE7F9)
val NakamaGold = Color(0xFFF6C453)

val Bebas = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))
val NakamaSans = FontFamily.SansSerif

private val colors = darkColorScheme(
    primary = NakamaRed,
    onPrimary = Color.White,
    secondary = NakamaCyan,
    onSecondary = Color(0xFF041014),
    background = NakamaBg,
    onBackground = NakamaText,
    surface = NakamaSurface,
    onSurface = NakamaText,
    surfaceVariant = NakamaSurface2,
    onSurfaceVariant = NakamaMuted,
    error = NakamaRed2,
)

private val type = Typography(
    displayLarge = TextStyle(fontFamily = Bebas, fontSize = 64.sp, lineHeight = 58.sp, color = NakamaText),
    displayMedium = TextStyle(fontFamily = Bebas, fontSize = 48.sp, lineHeight = 44.sp, color = NakamaText),
    headlineLarge = TextStyle(fontFamily = Bebas, fontSize = 36.sp, lineHeight = 34.sp, color = NakamaText),
    headlineMedium = TextStyle(fontFamily = Bebas, fontSize = 28.sp, lineHeight = 26.sp, color = NakamaText),
    titleLarge = TextStyle(fontFamily = Bebas, fontSize = 22.sp, lineHeight = 22.sp, color = NakamaText),
    titleMedium = TextStyle(fontFamily = NakamaSans, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = NakamaText),
    bodyLarge = TextStyle(fontFamily = NakamaSans, fontSize = 15.sp, lineHeight = 22.sp, color = NakamaText),
    bodyMedium = TextStyle(fontFamily = NakamaSans, fontSize = 13.sp, lineHeight = 19.sp, color = NakamaText),
    bodySmall = TextStyle(fontFamily = NakamaSans, fontSize = 11.sp, lineHeight = 16.sp, color = NakamaMuted),
    labelLarge = TextStyle(fontFamily = NakamaSans, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NakamaText),
)

@Composable
fun NakamaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = type,
        content = content,
    )
}
