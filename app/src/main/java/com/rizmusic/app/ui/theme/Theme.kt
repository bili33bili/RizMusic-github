package com.rizmusic.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Palet warna RizMusic: hitam hangat + aksen api (bukan ungu/pink). */
object Riz {
    val Bg = Color(0xFF0B0B0C)
    val Surface = Color(0xFF161618)
    val SurfaceHigh = Color(0xFF222226)
    val Outline = Color(0xFF2E2E33)
    val Text = Color(0xFFF2F0EC)
    val TextDim = Color(0xFF9A9894)
    val Accent = Color(0xFFFF5B3A)
    val AccentSoft = Color(0xFF3A1D15)
    val AccentText = Color(0xFFFFB29F)
    val OnAccent = Color(0xFF1A0803)
}

private val RizColors = darkColorScheme(
    primary = Riz.Accent,
    onPrimary = Riz.OnAccent,
    background = Riz.Bg,
    onBackground = Riz.Text,
    surface = Riz.Surface,
    onSurface = Riz.Text,
    surfaceVariant = Riz.SurfaceHigh,
    onSurfaceVariant = Riz.TextDim,
    outline = Riz.Outline,
    secondaryContainer = Riz.AccentSoft,
    onSecondaryContainer = Riz.AccentText
)

// Font sistem (Roboto / Google Sans bila tersedia), tanpa mengunduh font apa pun.
private val RizTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp
    )
)

@Composable
fun RizTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RizColors, typography = RizTypography, content = content)
}
