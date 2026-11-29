package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Deep Black & Dark Navy Luxury Terminal Palette
val ObsidianBlack = Color(0xFF05070D)
val DeepNavy = Color(0xFF0A101F)
val MidnightNavy = Color(0xFF0E172A)
val ElevatedNavy = Color(0xFF142038)
val GlassSurface = Color(0xCC111C33)
val GlassBorder = Color(0x33D4AF37)
val SubtleBorder = Color(0x2694A3B8)

// Metallic Gold Primary Palette
val MetallicGold = Color(0xFFD4AF37)
val BrightGold = Color(0xFFF3D67B)
val ChampagneGold = Color(0xFFFBE7A1)
val DeepGold = Color(0xFF9F7A1C)
val GoldContainer = Color(0x29D4AF37)
val OnGold = Color(0xFF0A0D14)

// Text & Neutrals
val CrispWhite = Color(0xFFF8FAFC)
val LightGrey = Color(0xFFCBD5E1)
val MutedSlate = Color(0xFF8A99B3)
val DividerNavy = Color(0xFF1E2D4A)

// Semantic Trading Colors
val ProfitGreen = Color(0xFF10D484)
val ProfitGreenSurface = Color(0x2410D484)
val LossRed = Color(0xFFF2485B)
val LossRedSurface = Color(0x24F2485B)
val BreakevenSlate = Color(0xFF94A3B8)
val BreakevenSurface = Color(0x2494A3B8)
val WarningAmber = Color(0xFFF59E0B)
val WarningAmberSurface = Color(0x26F59E0B)

// Asset Category Accents
val GoldAssetColor = Color(0xFFE6C15A)
val SilverAssetColor = Color(0xFFD1D9E6)
val ForexAssetColor = Color(0xFF38BDF8)
val IndicesAssetColor = Color(0xFFA78BFA)
val CryptoAssetColor = Color(0xFFFB923C)

// Luxury Brushes
val GoldGradientBrush = Brush.horizontalGradient(
    colors = listOf(DeepGold, MetallicGold, BrightGold, MetallicGold)
)

val BackgroundTerminalBrush = Brush.verticalGradient(
    colors = listOf(ObsidianBlack, DeepNavy, ObsidianBlack)
)

val GlassCardBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xE6131E36),
        Color(0xCC0B1222)
    )
)
