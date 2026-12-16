package com.technolifestyle.yaad.ui.meaning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.technolifestyle.yaad.mapSentences
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun SimilarityMapScreen(
	scores: List<List<Float>>?,
	loading: Boolean,
	error: String?,
	onBack: () -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.verticalScroll(rememberScrollState())
			.padding(20.dp),
	) {
		Text(
			text = "Similarity map",
			style = MaterialTheme.typography.headlineLarge,
			color = colors.brand,
		)
		Spacer(Modifier.height(4.dp))
		Text(
			text = "Ten phrases in a 10×10 grid. Brighter cells mean higher cosine score.",
			style = MaterialTheme.typography.bodyMedium,
			color = colors.muted,
		)

		Spacer(Modifier.height(20.dp))

		when {
			error == "missing-model" -> MissingModelCard()
			error != null -> Text(error, color = colors.caution, style = MaterialTheme.typography.bodyMedium)
			loading || scores == null -> {
				Text("Building map…", color = colors.muted, style = MaterialTheme.typography.bodyMedium)
				Spacer(Modifier.height(12.dp))
				LinearProgressIndicator(
					modifier = Modifier
						.fillMaxWidth()
						.height(8.dp)
						.clip(RoundedCornerShape(4.dp)),
					color = colors.mint,
					trackColor = colors.edge.copy(alpha = 0.4f),
				)
			}

			else -> {
				SimilarityGrid(scores = scores)
				Spacer(Modifier.height(20.dp))
				Text(
					text = "Legend",
					style = MaterialTheme.typography.titleMedium,
					color = colors.brand,
				)
				Spacer(Modifier.height(8.dp))
				Row(verticalAlignment = Alignment.CenterVertically) {
					LegendSwatch(color = scoreColor(0.70f, colors.frost, colors.mint))
					Spacer(Modifier.width(8.dp))
					Text("~0.70", color = colors.muted, style = MaterialTheme.typography.labelMedium)
					Spacer(Modifier.width(16.dp))
					LegendSwatch(color = scoreColor(0.85f, colors.frost, colors.mint))
					Spacer(Modifier.width(8.dp))
					Text("~0.85", color = colors.muted, style = MaterialTheme.typography.labelMedium)
					Spacer(Modifier.width(16.dp))
					LegendSwatch(color = scoreColor(1f, colors.frost, colors.mint))
					Spacer(Modifier.width(8.dp))
					Text("1.00", color = colors.muted, style = MaterialTheme.typography.labelMedium)
				}
				Spacer(Modifier.height(20.dp))
				Text(
					text = "Sentences",
					style = MaterialTheme.typography.titleMedium,
					color = colors.brand,
				)
				Spacer(Modifier.height(8.dp))
				mapSentences.forEachIndexed { index, sentence ->
					Text(
						text = "${index + 1}. $sentence",
						style = MaterialTheme.typography.bodySmall,
						color = colors.muted,
						modifier = Modifier.padding(vertical = 2.dp),
					)
				}
			}
		}

		Spacer(Modifier.height(28.dp))
		OutlinedButton(
			onClick = onBack,
			modifier = Modifier
				.fillMaxWidth()
				.height(52.dp),
			shape = RoundedCornerShape(16.dp),
		) {
			Text("Back", style = MaterialTheme.typography.labelLarge)
		}
	}
}

@Composable
private fun SimilarityGrid(scores: List<List<Float>>) {
	val colors = YaadTheme.colors
	val n = scores.size
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(8.dp),
		verticalArrangement = Arrangement.spacedBy(2.dp),
	) {
		Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
			Box(Modifier.weight(0.7f))
			repeat(n) { col ->
				Box(
					modifier = Modifier.weight(1f),
					contentAlignment = Alignment.Center,
				) {
					Text(
						text = "${col + 1}",
						style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
						color = colors.muted,
					)
				}
			}
		}
		scores.forEachIndexed { row, rowScores ->
			Row(
				horizontalArrangement = Arrangement.spacedBy(2.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Box(
					modifier = Modifier.weight(0.7f),
					contentAlignment = Alignment.CenterStart,
				) {
					Text(
						text = "${row + 1}",
						style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
						color = colors.muted,
					)
				}
				rowScores.forEach { score ->
					Box(
						modifier = Modifier
							.weight(1f)
							.aspectRatio(1f)
							.clip(RoundedCornerShape(3.dp))
							.background(scoreColor(score, colors.frost, colors.mint)),
					)
				}
			}
		}
	}
}

@Composable
private fun LegendSwatch(color: Color) {
	Box(
		modifier = Modifier
			.width(18.dp)
			.height(18.dp)
			.clip(RoundedCornerShape(4.dp))
			.background(color)
			.border(1.dp, YaadTheme.colors.edge, RoundedCornerShape(4.dp)),
	)
}

private fun scoreColor(score: Float, low: Color, high: Color): Color {
	// Map typical EmbeddingGemma band (~0.65–1.0) into a visible ramp.
	val t = ((score - 0.65f) / 0.35f).coerceIn(0f, 1f)
	return Color(
		red = low.red + (high.red - low.red) * t,
		green = low.green + (high.green - low.green) * t,
		blue = low.blue + (high.blue - low.blue) * t,
		alpha = 1f,
	)
}
