package com.swipengo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF16131F)
val Lime = Color(0xFFD4FF3A)
private val Tangerine = Color(0xFFD93A12) // 4.6:1 with white text
private val TangerineBright = Color(0xFFFF7A55)

private val Light = lightColorScheme(
    primary = Tangerine, onPrimary = Color.White, primaryContainer = Color(0xFFFFE1D8), onPrimaryContainer = Color(0xFF4A1000),
    secondary = Ink, onSecondary = Color.White, secondaryContainer = Color(0xFFEAE7F2), onSecondaryContainer = Ink,
    tertiary = Lime, onTertiary = Ink, tertiaryContainer = Lime, onTertiaryContainer = Ink,
    background = Color(0xFFF8F7FB), onBackground = Ink, surface = Color(0xFFF8F7FB), onSurface = Ink,
    surfaceVariant = Color(0xFFECE9F3), onSurfaceVariant = Color(0xFF5D586B), outline = Color(0xFF8A8499), outlineVariant = Color(0xFFDAD6E4),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1EFF7), surfaceContainerHighest = Color(0xFFECE9F3),
)
private val Dark = darkColorScheme(
    primary = TangerineBright, onPrimary = Color(0xFF3A0C00), primaryContainer = Color(0xFF6B2008), onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFE6E1F0), onSecondary = Ink, secondaryContainer = Color(0xFF353043), onSecondaryContainer = Color(0xFFE6E1F0),
    tertiary = Lime, onTertiary = Ink, tertiaryContainer = Lime, onTertiaryContainer = Ink,
    background = Color(0xFF100E17), onBackground = Color(0xFFF1EEF8), surface = Color(0xFF100E17), onSurface = Color(0xFFF1EEF8),
    surfaceVariant = Color(0xFF2A2635), onSurfaceVariant = Color(0xFFB9B3C8), outline = Color(0xFF8A8499), outlineVariant = Color(0xFF3A3548),
    surfaceContainerLowest = Color(0xFF16131F), surfaceContainerLow = Color(0xFF1B1825), surfaceContainer = Color(0xFF1F1B2A),
    surfaceContainerHigh = Color(0xFF272333), surfaceContainerHighest = Color(0xFF2F2A3C),
)

private val base = Typography()
private val Type = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.03).em, fontSize = 40.sp, lineHeight = 42.sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.02).em),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.01).em),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
)

@Composable
fun SwipeNgoTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) Dark else Light,
    typography = Type,
    shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
    content = content,
)
