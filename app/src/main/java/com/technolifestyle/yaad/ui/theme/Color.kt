package com.technolifestyle.yaad.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// —— Light (luminous mist) ——

val Mist = Color(0xFFF3F7F8)
val AquaWash = Color(0xFFD7ECE8)
val SkyMist = Color(0xFFE8F4F7)
val TealInk = Color(0xFF0B5F5C)
val SignalMint = Color(0xFF1AB89A)
val ArchiveInk = Color(0xFF0B1420)
val QuietInk = Color(0xFF5A6A72)
val EdgeLine = Color(0xFFB7CCC8)
val Frost = Color(0xE6FFFFFF)
val CautionAmber = Color(0xFFFFB020)
val CautionWash = Color(0xFFFFF4DF)

// —— Dark (nocturnal archive) ——

val NightVoid = Color(0xFF080D10)
val NightDepth = Color(0xFF0C1618)
val NightTeal = Color(0xFF102422)
val MintBright = Color(0xFF2EC4A7)
val TealBright = Color(0xFF1A9E8F)
val MoonInk = Color(0xFFE6F0EE)
val QuietMoon = Color(0xFF8A9EA0)
val EdgeNight = Color(0xFF2A3F3D)
val FrostNight = Color(0xE6141E22)
val CautionWashNight = Color(0xFF2A2110)

@Immutable
data class YaadColors(
	val brand: Color,
	val muted: Color,
	val edge: Color,
	val frost: Color,
	val mint: Color,
	val teal: Color,
	val onTeal: Color,
	val caution: Color,
	val cautionWash: Color,
	val panel: Color,
	val atmosphereTop: Color,
	val atmosphereMid: Color,
	val atmosphereBottom: Color,
	val orbMint: Color,
	val orbTeal: Color,
	val grid: Color,
	val ring: Color,
	val accentStroke: Color,
	val isDark: Boolean,
)

val LightYaadColors = YaadColors(
	brand = ArchiveInk,
	muted = QuietInk,
	edge = EdgeLine,
	frost = Frost,
	mint = SignalMint,
	teal = TealInk,
	onTeal = Color.White,
	caution = CautionAmber,
	cautionWash = CautionWash,
	panel = Color.White.copy(alpha = 0.55f),
	atmosphereTop = SkyMist,
	atmosphereMid = Mist,
	atmosphereBottom = AquaWash.copy(alpha = 0.55f),
	orbMint = SignalMint.copy(alpha = 0.14f),
	orbTeal = TealInk.copy(alpha = 0.08f),
	grid = TealInk.copy(alpha = 0.06f),
	ring = TealInk.copy(alpha = 0.12f),
	accentStroke = SignalMint.copy(alpha = 0.45f),
	isDark = false,
)

val DarkYaadColors = YaadColors(
	brand = MoonInk,
	muted = QuietMoon,
	edge = EdgeNight,
	frost = FrostNight,
	mint = MintBright,
	teal = TealBright,
	onTeal = NightVoid,
	caution = CautionAmber,
	cautionWash = CautionWashNight,
	panel = Color.White.copy(alpha = 0.06f),
	atmosphereTop = NightDepth,
	atmosphereMid = NightVoid,
	atmosphereBottom = NightTeal,
	orbMint = MintBright.copy(alpha = 0.12f),
	orbTeal = TealBright.copy(alpha = 0.10f),
	grid = MintBright.copy(alpha = 0.05f),
	ring = MintBright.copy(alpha = 0.16f),
	accentStroke = MintBright.copy(alpha = 0.4f),
	isDark = true,
)

val LocalYaadColors = staticCompositionLocalOf { LightYaadColors }
