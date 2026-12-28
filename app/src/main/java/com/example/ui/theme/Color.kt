package com.example.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

// Cyber OS — Obsidian Cyber-Minimalism Palette
val CyberVoid = Color(0xFF05080F)
val CyberSurface = Color(0xFF0B111C)
val CyberSurfaceElevated = Color(0xFF101929)
val CyberCard = Color(0xFF121C2E)
val CyberCardHighlight = Color(0xFF17253C)
val CyberBorder = Color(0xFF1E2F4A)
val CyberBorderGlow = Color(0xFF1B5B73)

val CyberCyan = Color(0xFF00E5FF)
val CyberCyanSoft = Color(0xFF66F0FF)
val CyberCyanContainer = Color(0xFF063240)

val CyberEmerald = Color(0xFF00F0A8)
val CyberEmeraldContainer = Color(0xFF07362A)

val CyberAmber = Color(0xFFFFB020)
val CyberAmberContainer = Color(0xFF3A2906)

val CyberRed = Color(0xFFFF4D6D)
val CyberRedContainer = Color(0xFF3F111E)

val CyberViolet = Color(0xFF7C8CFF)

val CyberTextPrimary = Color(0xFFF0F6FC)
val CyberTextSecondary = Color(0xFFA0B3CA)
val CyberTextMuted = Color(0xFF637894)

val CyberColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = Color(0xFF002027),
    primaryContainer = CyberCyanContainer,
    onPrimaryContainer = CyberCyanSoft,
    secondary = CyberEmerald,
    onSecondary = Color(0xFF002116),
    secondaryContainer = CyberEmeraldContainer,
    onSecondaryContainer = CyberEmerald,
    tertiary = CyberAmber,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = CyberAmberContainer,
    onTertiaryContainer = CyberAmber,
    background = CyberVoid,
    onBackground = CyberTextPrimary,
    surface = CyberSurface,
    onSurface = CyberTextPrimary,
    surfaceVariant = CyberCard,
    onSurfaceVariant = CyberTextSecondary,
    surfaceContainerLowest = CyberVoid,
    surfaceContainerLow = CyberSurface,
    surfaceContainer = CyberSurfaceElevated,
    surfaceContainerHigh = CyberCard,
    surfaceContainerHighest = CyberCardHighlight,
    outline = CyberBorder,
    outlineVariant = Color(0xFF152236),
    error = CyberRed,
    onError = Color(0xFF2E000A),
    errorContainer = CyberRedContainer,
    onErrorContainer = CyberRed
)
