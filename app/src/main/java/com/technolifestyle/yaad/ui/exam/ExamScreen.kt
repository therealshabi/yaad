package com.technolifestyle.yaad.ui.exam

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.evals.ExamRun
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.Kind
import com.technolifestyle.yaad.evals.ReportCard
import com.technolifestyle.yaad.evals.withCosine
import com.technolifestyle.yaad.ui.meaning.MissingModelCard
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun ExamScreen(
	onBack: () -> Unit,
	viewModel: ExamViewModel = viewModel(),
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
		disabledBorderColor = colors.edge,
		disabledLabelColor = colors.muted,
		disabledTextColor = colors.muted,
	)

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.verticalScroll(rememberScrollState())
			.padding(20.dp),
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.Top,
		) {
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = "Exam",
					style = MaterialTheme.typography.headlineLarge,
					color = colors.brand,
				)
				Spacer(Modifier.height(4.dp))
				Text(
					text = "Twenty questions on a fixed notebook. Scores are comparable across runs.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			}
			TextButton(onClick = onBack) {
				Text("Back", color = colors.teal)
			}
		}

		Spacer(Modifier.height(20.dp))

		if (state.modelMissing) {
			MissingModelCard()
			Spacer(Modifier.height(20.dp))
		}

		FilterChip(
			selected = state.offline,
			onClick = { viewModel.setOffline(!state.offline) },
			enabled = !state.running && state.localReady,
			label = {
				Text(if (state.localReady) "On this phone" else "On this phone · no Gemma")
			},
			colors = FilterChipDefaults.filterChipColors(
				containerColor = colors.frost,
				labelColor = colors.brand,
				selectedContainerColor = colors.cautionWash,
				selectedLabelColor = colors.caution,
			),
		)
		Spacer(Modifier.height(12.dp))

		OutlinedTextField(
			value = state.label,
			onValueChange = viewModel::onLabel,
			label = { Text("Label") },
			placeholder = { Text("baseline, k = 3…") },
			modifier = Modifier.fillMaxWidth(),
			enabled = !state.running,
			singleLine = true,
			shape = RoundedCornerShape(14.dp),
			colors = fieldColors,
		)
		Spacer(Modifier.height(12.dp))
		Button(
			onClick = viewModel::run,
			enabled = !state.running && !state.modelMissing,
			modifier = Modifier
				.fillMaxWidth()
				.height(52.dp),
			shape = RoundedCornerShape(16.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.teal,
				contentColor = colors.onTeal,
			),
		) {
			Text("Run the exam", style = MaterialTheme.typography.labelLarge)
		}
		Spacer(Modifier.height(4.dp))
		TextButton(
			onClick = viewModel::runThreeTimes,
			enabled = !state.running && !state.modelMissing,
		) {
			Text("Run three times", color = colors.teal)
		}
		TextButton(
			onClick = viewModel::compareAskModels,
			enabled = !state.running && !state.modelMissing && !state.offline,
		) {
			Text("Lite vs 3.8-flash", color = colors.teal)
		}
		TextButton(
			onClick = viewModel::runAgent,
			enabled = !state.running && !state.modelMissing,
		) {
			Text("Exam the agent", color = colors.teal)
		}

		if (state.running) {
			Spacer(Modifier.height(16.dp))
			Text(
				text = buildString {
					if (state.phase.isNotBlank()) append(state.phase).append(" · ")
					append(
						if (state.question == 0) "Starting…"
						else "Question ${state.question} of ${state.total}",
					)
				},
				style = MaterialTheme.typography.titleMedium,
				color = colors.brand,
			)
			Spacer(Modifier.height(8.dp))
			LinearProgressIndicator(
				progress = {
					if (state.total == 0) 0f else state.question.toFloat() / state.total
				},
				modifier = Modifier
					.fillMaxWidth()
					.height(8.dp)
					.clip(RoundedCornerShape(4.dp)),
				color = colors.mint,
				trackColor = colors.edge.copy(alpha = 0.4f),
			)
		}

		state.error?.let { message ->
			Spacer(Modifier.height(16.dp))
			Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
		}

		state.flakes?.let { weak ->
			Spacer(Modifier.height(24.dp))
			Text(
				"Pass sometimes, fail sometimes",
				style = MaterialTheme.typography.titleMedium,
				color = if (weak.isEmpty()) colors.brand else colors.caution,
			)
			Spacer(Modifier.height(8.dp))
			if (weak.isEmpty()) {
				Text(
					"None flipped across three runs.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			} else {
				weak.forEach { question ->
					Text(
						question,
						style = MaterialTheme.typography.bodyMedium,
						color = colors.brand,
						modifier = Modifier.padding(vertical = 4.dp),
					)
				}
			}
		}

		if (state.models.isNotEmpty()) {
			Spacer(Modifier.height(24.dp))
			Text("Lite vs 3.8-flash", style = MaterialTheme.typography.titleMedium, color = colors.brand)
			Spacer(Modifier.height(8.dp))
			state.models.forEach { score ->
				Text(
					score.line(),
					style = MaterialTheme.typography.bodyMedium,
					color = colors.brand,
					modifier = Modifier.padding(vertical = 4.dp),
				)
			}
		}

		state.agentScore?.let { (score, total) ->
			Spacer(Modifier.height(24.dp))
			Text(
				"Agent $score / $total",
				style = MaterialTheme.typography.titleMedium,
				color = colors.brand,
			)
			Spacer(Modifier.height(4.dp))
			Text(
				"Graded the tool changes, not the summary.",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}

		if (state.agentFailed.isNotEmpty()) {
			Spacer(Modifier.height(12.dp))
			state.agentFailed.forEach { graded ->
				Column(
					modifier = Modifier
						.fillMaxWidth()
						.background(colors.frost, RoundedCornerShape(16.dp))
						.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
						.padding(14.dp),
				) {
					Text(graded.case.goal, style = MaterialTheme.typography.titleSmall, color = colors.brand)
					Spacer(Modifier.height(6.dp))
					Text(graded.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
					if (graded.changes.isNotEmpty()) {
						Spacer(Modifier.height(6.dp))
						graded.changes.forEach { change ->
							Text(change, style = MaterialTheme.typography.bodySmall, color = colors.teal)
						}
					}
				}
				Spacer(Modifier.height(10.dp))
			}
		}

		if (state.regressions.isNotEmpty()) {
			Spacer(Modifier.height(24.dp))
			Text(
				"Passed last time, fails now",
				style = MaterialTheme.typography.titleMedium,
				color = MaterialTheme.colorScheme.error,
			)
			Spacer(Modifier.height(8.dp))
			state.regressions.forEach { graded ->
				Text(
					graded.case.question,
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.error,
					modifier = Modifier.padding(vertical = 4.dp),
				)
			}
		}

		state.card?.let { card ->
			Spacer(Modifier.height(24.dp))
			ReportCardBlock(card)
		}

		if (state.failed.isNotEmpty()) {
			Spacer(Modifier.height(24.dp))
			Text("Failed", style = MaterialTheme.typography.titleMedium, color = colors.brand)
			Spacer(Modifier.height(8.dp))
			state.failed.forEach { graded ->
				FailedRow(
					graded = graded,
					expanded = graded.case.question in state.expanded,
					onClick = { viewModel.toggleFailed(graded.case.question) },
				)
				Spacer(Modifier.height(10.dp))
			}
		}

		if (state.history.isNotEmpty()) {
			Spacer(Modifier.height(8.dp))
			Text("History", style = MaterialTheme.typography.titleMedium, color = colors.brand)
			Spacer(Modifier.height(10.dp))
			ScoreHistoryChart(runs = state.history)
		}
	}
}

@Composable
private fun ReportCardBlock(card: ReportCard) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(18.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(18.dp))
			.padding(18.dp),
	) {
		Text(
			text = "${card.score} / ${card.total}",
			style = MaterialTheme.typography.displayMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(4.dp))
		Text(
			text = "${card.label} · median ${card.medianMs} ms" +
				if (card.tokens > 0) " · ${card.tokens} tokens" else "",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
		Spacer(Modifier.height(14.dp))
		FlowRow(
			horizontalArrangement = Arrangement.spacedBy(8.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {
			Kind.entries.forEach { kind ->
				val score = card.byKind[kind] ?: return@forEach
				KindChip(kind = kind, score = score)
			}
		}
	}
}

@Composable
private fun KindChip(kind: Kind, score: String) {
	val colors = YaadTheme.colors
	val perfect = score.isPerfect()
	val label = when (kind) {
		Kind.ANSWER -> "Should answer $score"
		Kind.NOT_IN_NOTES -> "Should refuse $score"
		Kind.TRICKY -> "Tricky $score"
	}
	Text(
		text = label,
		style = MaterialTheme.typography.labelLarge,
		color = if (perfect) colors.brand else colors.caution,
		modifier = Modifier
			.background(
				if (perfect) colors.frost else colors.cautionWash,
				RoundedCornerShape(50),
			)
			.border(
				1.dp,
				if (perfect) colors.edge else colors.caution,
				RoundedCornerShape(50),
			)
			.padding(horizontal = 12.dp, vertical = 8.dp),
	)
}

@Composable
private fun FailedRow(
	graded: Graded,
	expanded: Boolean,
	onClick: () -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.clickable(onClick = onClick)
			.padding(14.dp),
	) {
		Text(
			text = graded.case.question,
			style = MaterialTheme.typography.titleSmall,
			color = colors.brand,
		)
		if (graded.reply.isNotBlank()) {
			Spacer(Modifier.height(6.dp))
			Text(
				text = graded.reply,
				style = MaterialTheme.typography.bodyMedium,
				color = colors.muted,
				maxLines = if (expanded) Int.MAX_VALUE else 2,
				overflow = TextOverflow.Ellipsis,
			)
		}
		Spacer(Modifier.height(6.dp))
		Text(
			text = graded.why,
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.error,
		)
		Spacer(Modifier.height(8.dp))
		Text(
			text = if (graded.offline) "Gemma · on this phone" else "Gemini · online",
			style = MaterialTheme.typography.labelLarge,
			color = colors.teal,
		)
		Spacer(Modifier.height(8.dp))
		Text("RAG", style = MaterialTheme.typography.labelLarge, color = colors.muted)
		if (graded.matchedNotes.isEmpty()) {
			Text(
				text = "No notes in the top 5.",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		} else {
			graded.matchedNotes.forEach { match ->
				Text(
					text = match.withCosine(),
					style = MaterialTheme.typography.bodySmall,
					color = colors.brand,
				)
			}
		}
		if (graded.citations.isNotEmpty()) {
			Spacer(Modifier.height(6.dp))
			Text(
				text = "Cited",
				style = MaterialTheme.typography.labelLarge,
				color = colors.muted,
			)
			graded.citations.forEach { citation ->
				Spacer(Modifier.height(4.dp))
				Text(
					text = citation.source.note.title.withCosine(citation.source.cosine),
					style = MaterialTheme.typography.titleSmall,
					color = colors.teal,
				)
				if (expanded || citation.quote.isNotBlank()) {
					Text(
						text = "“${citation.quote}”",
						style = MaterialTheme.typography.bodySmall,
						color = colors.brand,
						fontStyle = FontStyle.Italic,
						maxLines = if (expanded) Int.MAX_VALUE else 2,
						overflow = TextOverflow.Ellipsis,
					)
				}
			}
		}
	}
}

@Composable
private fun ScoreHistoryChart(runs: List<ExamRun>) {
	val colors = YaadTheme.colors
	val shown = runs.takeLast(12)
	val line = colors.teal
	val dot = colors.mint
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Canvas(
			modifier = Modifier
				.fillMaxWidth()
				.height(96.dp),
		) {
			val maxY = shown.maxOf { it.total }.coerceAtLeast(1).toFloat()
			val pad = 6.dp.toPx()
			val w = size.width
			val h = size.height
			val points = shown.mapIndexed { i, run ->
				val x = if (shown.size == 1) w / 2f else i * (w / (shown.size - 1))
				val y = h - pad - (run.score / maxY) * (h - pad * 2)
				Offset(x, y)
			}
			if (points.size >= 2) {
				val path = Path().apply {
					moveTo(points.first().x, points.first().y)
					points.drop(1).forEach { lineTo(it.x, it.y) }
				}
				drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
			}
			points.forEach { drawCircle(dot, radius = 5.dp.toPx(), center = it) }
		}
	}
}

internal fun String.isPerfect(): Boolean {
	val parts = split("/")
	return parts.size == 2 && parts[0] == parts[1]
}
