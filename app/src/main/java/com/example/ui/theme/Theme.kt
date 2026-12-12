package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
  darkColorScheme(
    primary = ViceMagenta,
    onPrimary = Color.White,
    primaryContainer = ViceMagentaMuted,
    onPrimaryContainer = Color(0xFFFFD8E9),
    secondary = ViceCyan,
    onSecondary = ViceObsidian,
    secondaryContainer = ViceCyanMuted,
    onSecondaryContainer = Color(0xFFC4F8FF),
    tertiary = ViceAmber,
    onTertiary = ViceObsidian,
    tertiaryContainer = ViceAmberMuted,
    onTertiaryContainer = Color(0xFFFFE5AE),
    background = ViceObsidian,
    onBackground = ViceTextPrimary,
    surface = ViceMidnight,
    onSurface = ViceTextPrimary,
    surfaceVariant = ViceSlate,
    onSurfaceVariant = ViceTextSecondary,
    surfaceContainerLow = ViceMidnight,
    surfaceContainer = ViceSlate,
    surfaceContainerHigh = ViceSlateHigh,
    outline = ViceOutline,
    outlineVariant = Color(0xFF20283E),
    error = ViceCrimson,
    onError = Color.White,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = StudioMagenta,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD8E8),
    onPrimaryContainer = Color(0xFF470022),
    secondary = StudioCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCF0FA),
    onSecondaryContainer = Color(0xFF002D3D),
    tertiary = StudioAmber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8C2),
    onTertiaryContainer = Color(0xFF3A2100),
    background = StudioAlabaster,
    onBackground = StudioTextPrimary,
    surface = StudioPaper,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLow = StudioPaper,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = Color(0xFFE1E6F2),
    outline = StudioOutline,
    outlineVariant = Color(0xFFE5EAF3),
    error = Color(0xFFBA1A3D),
    onError = Color.White,
  )

val ViceShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
  )

@Composable
fun ViceStudioTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = ViceShapes,
    content = content,
  )
}
