package com.rakshith.mypersonalos.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * Play Store Material - crisp white canvas, cool neutrals and Google blue.
 *
 * The palette keeps the 60-30-10 balance (clean neutral surfaces ~60%, cool
 * charcoal ink ~30%, Play blue accent ~10%) with zero green anywhere. Text
 * roles are chosen for WCAG AA contrast in both light and dark themes.
 */

// Light neutrals - crisp white canvas, soft cool-grey containers, charcoal ink
val CanvasLight = Color(0xFFFFFFFF)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceMutedLight = Color(0xFFF1F3F4)
val Ink = Color(0xFF1F1F1F)
val InkSoft = Color(0xFF5F6368)
val InkMuted = Color(0xFF70757A)
val Line = Color(0xFFDADCE0)

// Dark neutrals - Play Store dark base, elevated graphite containers, crisp text
val CanvasDark = Color(0xFF131314)
val NightSurface = Color(0xFF1E1F20)
val NightElevated = Color(0xFF282A2C)
val NightLine = Color(0xFF3C4043)
val NightText = Color(0xFFF1F3F4)
val NightMuted = Color(0xFF9AA0A6)

// Signature accent - Google Play blue
val PlayBlue = Color(0xFF1A73E8)
val PlayBlueDeep = Color(0xFF174EA6)
val PlayBlueLight = Color(0xFF8AB4F8)
val PlayBlueDark = Color(0xFF1E3A5F)
val PlayBlueWash = Color(0xFFE8F0FE)
val PlayBlueWashDeep = Color(0xFF174EA6)

// Soft hero cards - clean blue-tinted material wash in light, deep slate in dark
val HeroStartLight = Color(0xFFE8F0FE)
val HeroEndLight = Color(0xFFD2E3FC)
val HeroBorderLight = Color(0xFFC3D7F5)
val HeroMutedLight = Color(0xFF4A5A70)
val HeroStartDark = Color(0xFF1B2635)
val HeroEndDark = Color(0xFF223652)
val HeroBorderDark = Color(0xFF30486B)
val HeroMutedDark = Color(0xFFB6C6DB)

// Semantic data colours - meaning only, never decoration. All pass AA.
val IncomeInk = Color(0xFF3949AB)        // indigo
val IncomeInkDark = Color(0xFFAECBFA)
val ExpenseInk = Color(0xFFD93025)       // Google red
val ExpenseInkDark = Color(0xFFF28B82)
val InvestmentInk = Color(0xFF7B3FE4)    // crisp violet
val InvestmentInkDark = Color(0xFFD7AEFB)
val WarningInk = Color(0xFFB06000)       // deep amber
val WarningInkDark = Color(0xFFFFB547)
val SkyInk = Color(0xFF0B57D0)           // Play blue 700
val SkyInkDark = Color(0xFF8AB4F8)

// Fixed light text for content laid over photos/scrims (never theme-aware).
val OnImageText = Color(0xFFFFFFFF)
val OnImageMuted = Color(0xFFE8EAED)
