package com.captionai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Purple = Color(0xFF6C47FF)
val AppBg = Color(0xFF0E0E12)
val CardBg = Color(0xFF1A1A22)
val CardHi = Color(0xFF262633)
val MutedText = Color(0xFFA9A9BA)

private val scheme = darkColorScheme(
    primary = Purple,
    onPrimary = Color.White,
    secondary = Purple,
    background = AppBg,
    onBackground = Color.White,
    surface = CardBg,
    onSurface = Color.White,
    surfaceVariant = CardHi,
    onSurfaceVariant = MutedText,
    error = Color(0xFFFF6B6B)
)

@Composable
fun CaptionAITheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
