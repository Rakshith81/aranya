package com.rakshith.mypersonalos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalAppDarkTheme = staticCompositionLocalOf { false }

// Play Store Material roles: crisp white/fog surfaces in light, #131314 graphite
// in dark, with Google Play blue reserved for primary actions and selection.
private val LightColorScheme = lightColorScheme(
    primary = PlayBlue,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = PlayBlueWash,
    onPrimaryContainer = PlayBlueWashDeep,
    secondary = InkSoft,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8EAED),
    onSecondaryContainer = Ink,
    tertiary = InvestmentInk,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF3ECFD),
    onTertiaryContainer = Color(0xFF2D1654),
    background = CanvasLight,
    onBackground = Ink,
    surface = SurfaceLight,
    onSurface = Ink,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = InkSoft,
    surfaceTint = SurfaceLight,
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE8EAED),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FA),
    surfaceContainer = Color(0xFFF1F3F4),
    surfaceContainerHigh = Color(0xFFE8EAED),
    surfaceContainerHighest = Color(0xFFE3E5E8),
    outline = Color(0xFF80868B),
    outlineVariant = Line,
    error = Color(0xFFD93025),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF601410),
    inverseSurface = Ink,
    inverseOnSurface = CanvasLight,
    inversePrimary = PlayBlueLight
)

private val DarkColorScheme = darkColorScheme(
    primary = PlayBlueLight,
    onPrimary = Color(0xFF0B2A52),
    primaryContainer = PlayBlueDark,
    onPrimaryContainer = Color(0xFFD2E3FC),
    secondary = Color(0xFFBDC1C6),
    onSecondary = Color(0xFF202124),
    secondaryContainer = Color(0xFF3C4043),
    onSecondaryContainer = Color(0xFFE8EAED),
    tertiary = InvestmentInkDark,
    onTertiary = Color(0xFF3A1A5E),
    tertiaryContainer = Color(0xFF4A2A73),
    onTertiaryContainer = Color(0xFFF0DBFF),
    background = CanvasDark,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightElevated,
    onSurfaceVariant = NightMuted,
    surfaceTint = NightSurface,
    surfaceBright = Color(0xFF3C4043),
    surfaceDim = CanvasDark,
    surfaceContainerLowest = Color(0xFF0E0F0F),
    surfaceContainerLow = Color(0xFF1A1B1C),
    surfaceContainer = Color(0xFF1E1F20),
    surfaceContainerHigh = Color(0xFF282A2C),
    surfaceContainerHighest = Color(0xFF303134),
    outline = Color(0xFF9AA0A6),
    outlineVariant = NightLine,
    error = Color(0xFFF28B82),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = NightText,
    inverseOnSurface = Color(0xFF1E1F20),
    inversePrimary = PlayBlue
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(9.dp),
    small = RoundedCornerShape(13.dp),
    medium = RoundedCornerShape(17.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AranyaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalAppDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

/** Semantic data colours, used only where the number itself has meaning. */
@Composable
fun incomeColor(): Color = if (LocalAppDarkTheme.current) IncomeInkDark else IncomeInk

@Composable
fun expenseColor(): Color = if (LocalAppDarkTheme.current) ExpenseInkDark else ExpenseInk

@Composable
fun investmentColor(): Color = if (LocalAppDarkTheme.current) InvestmentInkDark else InvestmentInk

@Composable
fun warningColor(): Color = if (LocalAppDarkTheme.current) WarningInkDark else WarningInk

@Composable
fun skyColor(): Color = if (LocalAppDarkTheme.current) SkyInkDark else SkyInk

/**
 * Soft hero card wash: crisp blue-tinted material in light, deep slate in dark.
 */
@Composable
fun heroBrush(): Brush = Brush.linearGradient(
    0f to if (LocalAppDarkTheme.current) HeroStartDark else HeroStartLight,
    1f to if (LocalAppDarkTheme.current) HeroEndDark else HeroEndLight
)

@Composable
fun heroTextColor(): Color = if (LocalAppDarkTheme.current) NightText else Ink

@Composable
fun heroMutedColor(): Color = if (LocalAppDarkTheme.current) HeroMutedDark else HeroMutedLight

@Composable
fun heroLineColor(): Color = if (LocalAppDarkTheme.current) HeroBorderDark else HeroBorderLight
