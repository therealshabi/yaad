package com.technolifestyle.yaad.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightScheme = lightColorScheme(
	primary = TealInk,
	onPrimary = Color.White,
	primaryContainer = AquaWash,
	onPrimaryContainer = TealInk,
	secondary = SignalMint,
	onSecondary = ArchiveInk,
	secondaryContainer = Color(0xFFC8F2E7),
	onSecondaryContainer = TealInk,
	tertiary = CautionAmber,
	onTertiary = ArchiveInk,
	tertiaryContainer = CautionWash,
	onTertiaryContainer = ArchiveInk,
	background = Mist,
	onBackground = ArchiveInk,
	surface = Mist,
	onSurface = ArchiveInk,
	surfaceVariant = Frost,
	onSurfaceVariant = QuietInk,
	outline = EdgeLine,
	outlineVariant = Color(0xFFD5E3E0),
	error = Color(0xFFB3261E),
	onError = Color.White,
)

private val DarkScheme = darkColorScheme(
	primary = TealBright,
	onPrimary = NightVoid,
	primaryContainer = NightTeal,
	onPrimaryContainer = MoonInk,
	secondary = MintBright,
	onSecondary = NightVoid,
	secondaryContainer = Color(0xFF163532),
	onSecondaryContainer = MintBright,
	tertiary = CautionAmber,
	onTertiary = NightVoid,
	tertiaryContainer = CautionWashNight,
	onTertiaryContainer = CautionAmber,
	background = NightVoid,
	onBackground = MoonInk,
	surface = NightVoid,
	onSurface = MoonInk,
	surfaceVariant = FrostNight,
	onSurfaceVariant = QuietMoon,
	outline = EdgeNight,
	outlineVariant = Color(0xFF1E2E2C),
	error = Color(0xFFFFB4AB),
	onError = Color(0xFF690005),
)

object YaadTheme {
	val colors: YaadColors
		@Composable
		@ReadOnlyComposable
		get() = LocalYaadColors.current
}

@Composable
fun YaadTheme(
	darkTheme: Boolean = isSystemInDarkTheme(),
	content: @Composable () -> Unit,
) {
	val yaadColors = if (darkTheme) DarkYaadColors else LightYaadColors
	val colorScheme = if (darkTheme) DarkScheme else LightScheme
	val view = LocalView.current

	if (!view.isInEditMode) {
		SideEffect {
			val window = (view.context as Activity).window
			WindowCompat.getInsetsController(window, view).apply {
				isAppearanceLightStatusBars = !darkTheme
				isAppearanceLightNavigationBars = !darkTheme
			}
		}
	}

	CompositionLocalProvider(LocalYaadColors provides yaadColors) {
		MaterialTheme(
			colorScheme = colorScheme,
			typography = Typography,
			content = content,
		)
	}
}
