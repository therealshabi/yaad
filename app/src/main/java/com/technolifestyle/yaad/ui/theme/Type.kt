package com.technolifestyle.yaad.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.technolifestyle.yaad.R

val SyneFamily = FontFamily(
	Font(R.font.syne_semibold, FontWeight.SemiBold),
	Font(R.font.syne_extrabold, FontWeight.ExtraBold),
)

val OutfitFamily = FontFamily(
	Font(R.font.outfit_regular, FontWeight.Normal),
	Font(R.font.outfit_medium, FontWeight.Medium),
	Font(R.font.outfit_semibold, FontWeight.SemiBold),
)

val Typography = Typography(
	displayLarge = TextStyle(
		fontFamily = SyneFamily,
		fontWeight = FontWeight.ExtraBold,
		fontSize = 56.sp,
		lineHeight = 60.sp,
		letterSpacing = (-1.5).sp,
	),
	displayMedium = TextStyle(
		fontFamily = SyneFamily,
		fontWeight = FontWeight.ExtraBold,
		fontSize = 40.sp,
		lineHeight = 44.sp,
		letterSpacing = (-1).sp,
	),
	headlineLarge = TextStyle(
		fontFamily = SyneFamily,
		fontWeight = FontWeight.ExtraBold,
		fontSize = 32.sp,
		lineHeight = 36.sp,
		letterSpacing = (-0.5).sp,
	),
	headlineMedium = TextStyle(
		fontFamily = SyneFamily,
		fontWeight = FontWeight.SemiBold,
		fontSize = 24.sp,
		lineHeight = 30.sp,
	),
	titleLarge = TextStyle(
		fontFamily = SyneFamily,
		fontWeight = FontWeight.SemiBold,
		fontSize = 20.sp,
		lineHeight = 26.sp,
	),
	titleMedium = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.SemiBold,
		fontSize = 16.sp,
		lineHeight = 22.sp,
		letterSpacing = 0.1.sp,
	),
	titleSmall = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.Medium,
		fontSize = 14.sp,
		lineHeight = 20.sp,
		letterSpacing = 0.1.sp,
	),
	bodyLarge = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.Normal,
		fontSize = 16.sp,
		lineHeight = 24.sp,
		letterSpacing = 0.15.sp,
	),
	bodyMedium = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.Normal,
		fontSize = 14.sp,
		lineHeight = 20.sp,
		letterSpacing = 0.15.sp,
	),
	bodySmall = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.Normal,
		fontSize = 12.sp,
		lineHeight = 16.sp,
		letterSpacing = 0.2.sp,
	),
	labelLarge = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.SemiBold,
		fontSize = 14.sp,
		lineHeight = 20.sp,
		letterSpacing = 0.4.sp,
	),
	labelMedium = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.Medium,
		fontSize = 12.sp,
		lineHeight = 16.sp,
		letterSpacing = 0.5.sp,
	),
	labelSmall = TextStyle(
		fontFamily = OutfitFamily,
		fontWeight = FontWeight.Medium,
		fontSize = 11.sp,
		lineHeight = 14.sp,
		letterSpacing = 0.6.sp,
	),
)
