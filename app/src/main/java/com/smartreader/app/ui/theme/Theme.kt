package com.smartreader.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Identidade visual própria: azul-petróleo + âmbar (marca-texto).
val InkBlue = Color(0xFF1B3A5C)
val AccentAmber = Color(0xFFF5B942)
val PaperCream = Color(0xFFFDF8EF)
val SepiaPaper = Color(0xFFF4E8D1)
val SepiaInk = Color(0xFF5B4636)

private val LightColors = lightColorScheme(
    primary = InkBlue,
    onPrimary = Color.White,
    secondary = AccentAmber,
    onSecondary = Color(0xFF3A2B00),
    background = Color(0xFFFAFBFD),
    onBackground = Color(0xFF1A1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE7EAF0),
    primaryContainer = Color(0xFFD6E4F5),
    secondaryContainer = Color(0xFFFFE7B8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC3F0),
    onPrimary = Color(0xFF0B2438),
    secondary = Color(0xFFF5B942),
    onSecondary = Color(0xFF3A2B00),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE2E3E6),
    surface = Color(0xFF171B20),
    onSurface = Color(0xFFE2E3E6),
    surfaceVariant = Color(0xFF2A2F36),
    primaryContainer = Color(0xFF1B3A5C),
    secondaryContainer = Color(0xFF4A3A10),
)

private val AppTypography = androidx.compose.material3.Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
)

@Composable
fun SmartReaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
