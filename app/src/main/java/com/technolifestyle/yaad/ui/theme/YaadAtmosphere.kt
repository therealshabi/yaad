package com.technolifestyle.yaad.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Shared luminous atmosphere — light mist or nocturnal archive.
 */
@Composable
fun YaadAtmosphere(
	modifier: Modifier = Modifier,
	animated: Boolean = true,
	content: @Composable BoxScope.() -> Unit,
) {
	val colors = YaadTheme.colors
	val drift = if (animated) {
		val transition = rememberInfiniteTransition(label = "atmosphere")
		val value by transition.animateFloat(
			initialValue = 0f,
			targetValue = 1f,
			animationSpec = infiniteRepeatable(
				animation = tween(14_000, easing = LinearEasing),
				repeatMode = RepeatMode.Reverse,
			),
			label = "drift",
		)
		value
	} else {
		0.35f
	}

	Box(
		modifier = modifier
			.fillMaxSize()
			.background(
				Brush.verticalGradient(
					colors = listOf(
						colors.atmosphereTop,
						colors.atmosphereMid,
						colors.atmosphereBottom,
					),
				),
			),
	) {
		Canvas(modifier = Modifier.fillMaxSize()) {
			val w = size.width
			val h = size.height

			drawCircle(
				brush = Brush.radialGradient(
					colors = listOf(colors.orbMint, Color.Transparent),
					center = Offset(w * (0.15f + drift * 0.08f), h * 0.18f),
					radius = w * 0.55f,
				),
				center = Offset(w * (0.15f + drift * 0.08f), h * 0.18f),
				radius = w * 0.55f,
			)
			drawCircle(
				brush = Brush.radialGradient(
					colors = listOf(colors.orbTeal, Color.Transparent),
					center = Offset(w * (0.88f - drift * 0.06f), h * 0.72f),
					radius = w * 0.5f,
				),
				center = Offset(w * (0.88f - drift * 0.06f), h * 0.72f),
				radius = w * 0.5f,
			)

			val step = 48.dp.toPx()
			var x = 0f
			while (x < w) {
				drawLine(
					color = colors.grid,
					start = Offset(x, 0f),
					end = Offset(x, h),
					strokeWidth = 1f,
				)
				x += step
			}
			var y = 0f
			while (y < h) {
				drawLine(
					color = colors.grid,
					start = Offset(0f, y),
					end = Offset(w, y),
					strokeWidth = 1f,
				)
				y += step
			}

			val ringCenter = Offset(w * 0.78f, h * 0.22f)
			val base = minOf(w, h) * 0.18f
			for (i in 0..2) {
				drawCircle(
					color = colors.ring.copy(alpha = colors.ring.alpha - i * 0.03f),
					radius = base + i * 28.dp.toPx() + drift * 8.dp.toPx(),
					center = ringCenter,
					style = Stroke(width = 1.2.dp.toPx()),
				)
			}

			val path = Path().apply {
				moveTo(w * 0.02f, h * 0.92f)
				lineTo(w * 0.18f, h * 0.92f)
				lineTo(w * 0.14f, h * 0.98f)
			}
			drawPath(
				path = path,
				color = colors.accentStroke,
				style = Stroke(width = 2.dp.toPx()),
			)
		}

		content()
	}
}
