package com.technolifestyle.yaad.ui.meaning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun MeaningLabScreen(
	onBack: () -> Unit,
	viewModel: MeaningLabViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val state by viewModel.ui.collectAsStateWithLifecycle()
	val fieldColors = OutlinedTextFieldDefaults.colors(
		focusedBorderColor = colors.teal,
		unfocusedBorderColor = colors.edge,
		focusedLabelColor = colors.teal,
		unfocusedLabelColor = colors.muted,
		cursorColor = colors.teal,
		focusedTextColor = colors.brand,
		unfocusedTextColor = colors.brand,
		focusedContainerColor = colors.frost,
		unfocusedContainerColor = colors.frost.copy(alpha = 0.7f),
	)

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.verticalScroll(rememberScrollState())
			.padding(20.dp),
	) {
		Text(
			text = "Meaning lab",
			style = MaterialTheme.typography.headlineLarge,
			color = colors.brand,
		)
		Spacer(Modifier.height(4.dp))
		Text(
			text = "Compare two phrases, or run the built-in set to calibrate your limit.",
			style = MaterialTheme.typography.bodyMedium,
			color = colors.muted,
		)

		Spacer(Modifier.height(20.dp))

		if (state.modelMissing) {
			MissingModelCard()
			Spacer(Modifier.height(20.dp))
		}

		OutlinedTextField(
			value = state.textA,
			onValueChange = viewModel::onTextA,
			label = { Text("Phrase A") },
			modifier = Modifier.fillMaxWidth(),
			minLines = 2,
			shape = RoundedCornerShape(14.dp),
			colors = fieldColors,
			enabled = !state.busy,
		)
		Spacer(Modifier.height(12.dp))
		OutlinedTextField(
			value = state.textB,
			onValueChange = viewModel::onTextB,
			label = { Text("Phrase B") },
			modifier = Modifier.fillMaxWidth(),
			minLines = 2,
			shape = RoundedCornerShape(14.dp),
			colors = fieldColors,
			enabled = !state.busy,
		)

		Spacer(Modifier.height(16.dp))

		Button(
			onClick = viewModel::compare,
			enabled = !state.busy && !state.modelMissing,
			modifier = Modifier
				.fillMaxWidth()
				.height(52.dp),
			shape = RoundedCornerShape(16.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.teal,
				contentColor = colors.onTeal,
			),
		) {
			Text(
				if (state.comparing) "Loading model…" else "Compare",
				style = MaterialTheme.typography.labelLarge,
			)
		}

		Spacer(Modifier.height(10.dp))

		if (state.calibrating) {
			OutlinedButton(
				onClick = viewModel::stopCalibration,
				modifier = Modifier
					.fillMaxWidth()
					.height(52.dp),
				shape = RoundedCornerShape(16.dp),
			) {
				Text(
					"Stop · ${state.calibrationStep}/${state.calibrationTotal}",
					style = MaterialTheme.typography.labelLarge,
				)
			}
			Spacer(Modifier.height(10.dp))
			LinearProgressIndicator(
				progress = {
					if (state.calibrationTotal == 0) {
						0f
					} else {
						state.calibrationStep.toFloat() / state.calibrationTotal
					}
				},
				modifier = Modifier
					.fillMaxWidth()
					.height(8.dp)
					.clip(RoundedCornerShape(4.dp)),
				color = colors.mint,
				trackColor = colors.edge.copy(alpha = 0.4f),
			)
		} else {
			OutlinedButton(
				onClick = viewModel::runCalibration,
				enabled = !state.busy && !state.modelMissing,
				modifier = Modifier
					.fillMaxWidth()
					.height(52.dp),
				shape = RoundedCornerShape(16.dp),
			) {
				Text("Run calibration (10 pairs)", style = MaterialTheme.typography.labelLarge)
			}
		}

		state.error?.let {
			Spacer(Modifier.height(10.dp))
			Text(it, style = MaterialTheme.typography.bodySmall, color = colors.caution)
		}

		state.liveScore?.let { score ->
			Spacer(Modifier.height(20.dp))
			Text(
				text = "%.2f".format(score),
				style = MaterialTheme.typography.displayMedium,
				color = colors.brand,
			)
			Spacer(Modifier.height(10.dp))
			LinearProgressIndicator(
				progress = { score.coerceIn(0f, 1f) },
				modifier = Modifier
					.fillMaxWidth()
					.height(10.dp)
					.clip(RoundedCornerShape(6.dp)),
				color = colors.mint,
				trackColor = colors.edge.copy(alpha = 0.4f),
			)
		}

		if (state.history.isNotEmpty()) {
			Spacer(Modifier.height(28.dp))
			Text(
				text = "History",
				style = MaterialTheme.typography.titleLarge,
				color = colors.brand,
			)
			Spacer(Modifier.height(12.dp))
			Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
				state.history.forEachIndexed { index, trial ->
					HistoryRow(
						trial = trial,
						enabled = !state.busy,
						onSameChange = { viewModel.setSameMeaning(index, it) },
					)
				}
			}

			Spacer(Modifier.height(24.dp))
			Text(
				text = "Calibration",
				style = MaterialTheme.typography.titleMedium,
				color = colors.brand,
			)
			Spacer(Modifier.height(8.dp))
			Text(
				text = "Lowest “same”: " +
					(state.lowestSame?.let { "%.2f".format(it) } ?: "—"),
				style = MaterialTheme.typography.bodyMedium,
				color = colors.muted,
			)
			Text(
				text = "Highest “different”: " +
					(state.highestDifferent?.let { "%.2f".format(it) } ?: "—"),
				style = MaterialTheme.typography.bodyMedium,
				color = colors.muted,
			)
			state.suggestedLimit?.let { suggested ->
				Spacer(Modifier.height(6.dp))
				Text(
					text = "Suggested similar-note limit: %.2f".format(suggested),
					style = MaterialTheme.typography.titleMedium,
					color = colors.teal,
				)
				val gapOk = (state.lowestSame ?: 0f) > (state.highestDifferent ?: 1f)
				Text(
					text = if (gapOk) {
						"Same and different scores separate — use this as SIMILAR_NOTE_LIMIT."
					} else {
						"Same and different overlap — raise the limit cautiously or add clearer pairs."
					},
					style = MaterialTheme.typography.bodySmall,
					color = colors.muted,
				)
			}
		}

		Spacer(Modifier.height(28.dp))
		OutlinedButton(
			onClick = onBack,
			enabled = !state.calibrating,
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
private fun HistoryRow(
	trial: MeaningTrial,
	enabled: Boolean,
	onSameChange: (Boolean) -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(12.dp),
	) {
		Text(
			text = "%.2f".format(trial.score),
			style = MaterialTheme.typography.titleMedium,
			color = colors.teal,
		)
		Spacer(Modifier.height(4.dp))
		Text(trial.a, style = MaterialTheme.typography.bodyMedium, color = colors.brand)
		Text(trial.b, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
		Spacer(Modifier.height(8.dp))
		Row(
			modifier = Modifier.fillMaxWidth(),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.SpaceBetween,
		) {
			Text(
				text = if (trial.sameMeaning) "Same meaning" else "Different",
				style = MaterialTheme.typography.labelLarge,
				color = colors.brand,
			)
			Switch(
				checked = trial.sameMeaning,
				onCheckedChange = onSameChange,
				enabled = enabled,
			)
		}
		Box(
			modifier = Modifier
				.fillMaxWidth()
				.padding(top = 8.dp)
				.height(6.dp)
				.clip(RoundedCornerShape(4.dp))
				.background(colors.edge.copy(alpha = 0.35f)),
		) {
			Box(
				modifier = Modifier
					.fillMaxWidth(trial.score.coerceIn(0f, 1f))
					.height(6.dp)
					.background(colors.mint, RoundedCornerShape(4.dp)),
			)
		}
	}
}
