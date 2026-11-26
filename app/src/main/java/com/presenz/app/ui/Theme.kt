package com.presenz.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF0A0E22)
val Indigo = Color(0xFF1A1F4D)
val Aurora = Color(0xFF2DE2C4)
val Sky = Color(0xFF5AA9FF)
val Violet = Color(0xFF8B6BFF)
val Coral = Color(0xFFFF6B8A)
val Gold = Color(0xFFFFC857)

private val Scheme = darkColorScheme(
    primary = Aurora, secondary = Violet, tertiary = Coral,
    background = Night, surface = Indigo,
    onPrimary = Night, onBackground = Color.White, onSurface = Color.White
)

@Composable
fun PresenzTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Scheme, typography = Typography(), content = content)
