package com.presenz.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF0B6CA3)
val BrandDark = Color(0xFF084C75)
val Sky = Color(0xFFBFE2F8)
val Bg = Color(0xFFEAF4FB)
val Ink = Color(0xFF0E2A3F)
val Muted = Color(0xFF65809A)
val Line = Color(0xFFD3E4F1)
val Good = Color(0xFF1E9E60)
val Warn = Color(0xFFD98A00)
val Bad = Color(0xFFD94452)

private val Scheme = lightColorScheme(
    primary = Brand, onPrimary = Color.White, secondary = BrandDark,
    background = Bg, surface = Color.White, onBackground = Ink, onSurface = Ink
)

@Composable
fun PresenzTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Scheme, typography = Typography(), content = content)
