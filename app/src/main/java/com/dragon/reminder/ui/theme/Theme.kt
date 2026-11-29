package com.dragon.reminder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

object DragonColors {
    val Black = Color(0xFF050806)
    val Surface = Color(0xFF0D1410)
    val Card = Color(0xFF121C16)
    val CardHigh = Color(0xFF182620)
    val GreenDeep = Color(0xFF0B2E21)
    val Green = Color(0xFF145C3D)
    val GreenBright = Color(0xFF2E9E6A)
    val Gold = Color(0xFFD4AF37)
    val GoldLight = Color(0xFFF1D27A)
    val Text = Color(0xFFECE9DF)
    val TextDim = Color(0xFFA6B0A9)
    val Outline = Color(0xFF2C3A32)
    val Danger = Color(0xFFE5484D)
}

private val DragonScheme = darkColorScheme(
    primary = DragonColors.Gold,
    onPrimary = DragonColors.Black,
    primaryContainer = DragonColors.GreenDeep,
    onPrimaryContainer = DragonColors.GoldLight,
    secondary = DragonColors.GreenBright,
    onSecondary = Color.White,
    secondaryContainer = DragonColors.Green,
    onSecondaryContainer = Color(0xFFE6F4EC),
    tertiary = DragonColors.GoldLight,
    onTertiary = DragonColors.Black,
    background = DragonColors.Black,
    onBackground = DragonColors.Text,
    surface = DragonColors.Surface,
    onSurface = DragonColors.Text,
    surfaceVariant = DragonColors.Card,
    onSurfaceVariant = DragonColors.TextDim,
    surfaceContainer = DragonColors.Card,
    surfaceContainerHigh = DragonColors.CardHigh,
    surfaceContainerHighest = DragonColors.CardHigh,
    surfaceContainerLow = DragonColors.Surface,
    outline = DragonColors.Outline,
    outlineVariant = DragonColors.Outline,
    error = DragonColors.Danger,
    onError = Color.White,
)

private val base = Typography()
private val DragonTypography = base.copy(
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 16.sp),
)

@Composable
fun DragonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DragonScheme, typography = DragonTypography) {
        // Arabic app: force right-to-left on every screen regardless of phone language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            content()
        }
    }
}
