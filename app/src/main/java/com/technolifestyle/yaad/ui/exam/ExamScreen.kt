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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.BuildConfig
import com.technolifestyle.yaad.evals.ExamRun
import com.technolifestyle.yaad.evals.Final
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.Kind
import com.technolifestyle.yaad.evals.ReportCard
import com.technolifestyle.yaad.evals.TrapResult
import com.technolifestyle.yaad.evals.judgeCost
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
					text = if (state.tab == ExamTab.Judge) {
						"A stronger model grades answers. Test it, then grade ten yourself."
					} else {
						"Twenty questions on a fixed notebook. Scores are comparable across runs."
					},
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			}
			TextButton(onClick = onBack) {
				Text("Back", color = colors.teal)
			}
		}

		if (BuildConfig.DEBUG) {
			Spacer(Modifier.height(16.dp))
			SecondaryTabRow(
				selectedTabIndex = if (state.tab == ExamTab.Paper) 0 else 1,
				containerColor = Color.Transparent,
				contentColor = colors.teal,
			) {
				Tab(
					selected = state.tab == ExamTab.Paper,
					onClick = { viewModel.onTab(ExamTab.Paper) },
					text = { Text("Exam") },
					selectedContentColor = colors.teal,
					unselectedContentColor = colors.muted,
				)
				Tab(
					selected = state.tab == ExamTab.Judge,
					onClick = { viewModel.onTab(ExamTab.Judge) },
					text = { Text("Judge") },
					selectedContentColor = colors.teal,
					unselectedContentColor = colors.muted,
				)
			}
		}

		Spacer(Modifier.height(20.dp))

		if (BuildConfig.DEBUG && state.tab == ExamTab.Judge) {
			JudgePane(state = state, viewModel = viewModel)
		} else {

		if (state.modelMissing) {
			MissingModelCard()
			Spacer(Modifier.height(20.dp))
		}

		FilterChip(
			selected = state.offline,
			onClick = { viewModel.setOffline(!state.offline) },
			enabled = !state.busy && state.localReady,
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
			enabled = !state.busy,
			singleLine = true,
			shape = RoundedCornerShape(14.dp),
			colors = fieldColors,
		)
		Spacer(Modifier.height(12.dp))
		Button(
			onClick = viewModel::run,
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
			Text("Run the exam", style = MaterialTheme.typography.labelLarge)
		}
		Spacer(Modifier.height(4.dp))
		TextButton(
			onClick = viewModel::runThreeTimes,
			enabled = !state.busy && !state.modelMissing,
		) {
			Text("Run three times", color = colors.teal)
		}
		TextButton(
			onClick = viewModel::compareAskModels,
			enabled = !state.busy && !state.modelMissing && !state.offline,
		) {
			Text("Lite vs 3.8-flash", color = colors.teal)
		}
		TextButton(
			onClick = viewModel::runAgent,
			enabled = !state.busy && !state.modelMissing,
		) {
			Text("Exam the agent", color = colors.teal)
		}

		if (state.busy) {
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
}

@Composable
private fun JudgePane(state: ExamUiState, viewModel: ExamViewModel) {
	val colors = YaadTheme.colors
	val teal = ButtonDefaults.buttonColors(containerColor = colors.teal, contentColor = colors.onTeal)

	if (state.modelMissing) {
		MissingModelCard()
		Spacer(Modifier.height(20.dp))
	}

	Button(
		onClick = viewModel::testJudge,
		enabled = !state.busy,
		modifier = Modifier.fillMaxWidth().height(52.dp),
		shape = RoundedCornerShape(16.dp),
		colors = teal,
	) {
		Text("Test the judge", style = MaterialTheme.typography.labelLarge)
	}
	Spacer(Modifier.height(4.dp))
	TextButton(
		onClick = viewModel::gradeYourself,
		enabled = !state.busy && state.lastResults.isNotEmpty(),
	) {
		Text(
			if (state.lastResults.isEmpty()) "Grade it yourself · run the exam first" else "Grade it yourself",
			color = colors.teal,
		)
	}
	TextButton(onClick = viewModel::compareAnswers, enabled = !state.busy) {
		Text("Which is better", color = colors.teal)
	}
	TextButton(
		onClick = viewModel::countCost,
		enabled = !state.busy && (state.lastResults.isNotEmpty() || state.finals.isNotEmpty()),
	) {
		Text(
			if (state.lastResults.isEmpty() && state.finals.isEmpty()) "Count the cost · run the exam first"
			else "Count the cost",
			color = colors.teal,
		)
	}
	TextButton(
		onClick = viewModel::voteThreeTimes,
		enabled = !state.busy && state.revealJudge,
	) {
		Text(
			if (state.revealJudge) "Vote three times" else "Vote three times · grade them yourself first",
			color = colors.teal,
		)
	}
	TextButton(
		onClick = viewModel::judgeAgent,
		enabled = !state.busy && state.lastAgent.isNotEmpty(),
	) {
		Text(
			if (state.lastAgent.isEmpty()) "Judge the agent · exam the agent first" else "Judge the agent",
			color = colors.teal,
		)
	}

	if (state.judgeBusy) {
		Spacer(Modifier.height(16.dp))
		Text(
			text = buildString {
				if (state.phase.isNotBlank()) append(state.phase).append(" · ")
				append(
					if (state.question == 0) "Starting…"
					else "${state.question} of ${state.total}",
				)
			},
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(8.dp))
		LinearProgressIndicator(
			progress = { if (state.total == 0) 0f else state.question.toFloat() / state.total },
			modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
			color = colors.mint,
			trackColor = colors.edge.copy(alpha = 0.4f),
		)
	}

	state.error?.let { message ->
		Spacer(Modifier.height(16.dp))
		Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
	}

	if (state.traps.isNotEmpty()) {
		Spacer(Modifier.height(24.dp))
		Text("Traps", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(8.dp))
		state.traps.forEach { result ->
			TrapRow(result)
			Spacer(Modifier.height(10.dp))
		}
	}

	if (state.humanCards.isNotEmpty()) {
		Spacer(Modifier.height(24.dp))
		Text("Grade it yourself", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(4.dp))
		Text(
			if (state.revealJudge) "Judge grades are visible." else "Judge grades stay hidden until you grade all ${state.humanCards.size}.",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
		Spacer(Modifier.height(8.dp))
		state.humanCards.forEach { card ->
			HumanGradeCard(
				graded = card,
				mine = state.myGrades[card.case.question],
				judgePass = state.finals.find { it.graded.case.question == card.case.question }?.let { final ->
					final.verdict?.passed ?: final.graded.passed
				},
				reveal = state.revealJudge,
				onPass = { viewModel.grade(card.case.question, true) },
				onFail = { viewModel.grade(card.case.question, false) },
			)
			Spacer(Modifier.height(10.dp))
		}
	}

	state.agreement?.let { agree ->
		Spacer(Modifier.height(16.dp))
		Text(
			"You agree on ${agree.same} of ${agree.total}",
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		if (agree.judgeKinder.isNotEmpty()) {
			Spacer(Modifier.height(10.dp))
			Text("The judge was kinder", style = MaterialTheme.typography.labelLarge, color = colors.muted)
			agree.judgeKinder.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.brand) }
		}
		if (agree.judgeHarsher.isNotEmpty()) {
			Spacer(Modifier.height(10.dp))
			Text("The judge was harder", style = MaterialTheme.typography.labelLarge, color = colors.muted)
			agree.judgeHarsher.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.brand) }
		}
	}

	state.wordChecksPlusJudge?.let { (plus, total) ->
		val (words, wordTotal) = state.wordChecks
		Spacer(Modifier.height(24.dp))
		Text("Final scores", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(8.dp))
		Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
			Text("Word checks $words/$wordTotal", style = MaterialTheme.typography.bodyLarge, color = colors.brand)
			Text("Word checks + judge $plus/$total", style = MaterialTheme.typography.bodyLarge, color = colors.teal)
		}
		if (state.caught.isNotEmpty()) {
			Spacer(Modifier.height(12.dp))
			Text("The judge caught", style = MaterialTheme.typography.labelLarge, color = colors.muted)
			Spacer(Modifier.height(8.dp))
			state.caught.forEach { CaughtRow(it) }
		}
	}

	state.examCost?.let { cost ->
		Spacer(Modifier.height(24.dp))
		Text("Judge cost", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(4.dp))
		Text(
			"One full exam: ${cost.line()}",
			style = MaterialTheme.typography.bodyLarge,
			color = colors.teal,
		)
		if (state.traps.isNotEmpty()) {
			Spacer(Modifier.height(4.dp))
			Text(
				"Traps: ${judgeCost(state.traps).line()}",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
	}

	if (state.spent.tokens > 0) {
		Spacer(Modifier.height(8.dp))
		Text(
			"All judge calls this session: ${state.spent.line()}",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
	}

	if (state.pairs.isNotEmpty()) {
		Spacer(Modifier.height(24.dp))
		val flipped = state.pairs.count { it.biased }
		Text(
			if (flipped == 0) "No position bias" else "Position bias on $flipped of ${state.pairs.size}",
			style = MaterialTheme.typography.titleMedium,
			color = if (flipped == 0) colors.brand else colors.caution,
		)
		Spacer(Modifier.height(8.dp))
		state.pairs.forEach { pair ->
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.background(colors.frost, RoundedCornerShape(16.dp))
					.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
					.padding(14.dp),
			) {
				Text(pair.tests, style = MaterialTheme.typography.titleSmall, color = colors.brand)
				Spacer(Modifier.height(6.dp))
				Text(
					if (pair.biased) "Picked ${pair.first}, then ${pair.swapped} after swap"
					else "Picked ${pair.first} both ways",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.brand,
				)
				if (pair.reason.isNotBlank()) {
					Spacer(Modifier.height(6.dp))
					Text(pair.reason, style = MaterialTheme.typography.bodySmall, color = colors.muted)
				}
			}
			Spacer(Modifier.height(10.dp))
		}
	}

	if (state.votes.isNotEmpty() || state.votedAgreement != null) {
		Spacer(Modifier.height(24.dp))
		Text("Three votes", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(4.dp))
		if (state.votes.isEmpty()) {
			Text(
				"Nothing to revote. The checks all agreed, and so did you.",
				style = MaterialTheme.typography.bodyMedium,
				color = colors.muted,
			)
		} else {
			state.agreement?.let { first ->
				state.votedAgreement?.let { voted ->
					Text(
						"You agreed on ${first.same} of ${first.total}. After votes: ${voted.same} of ${voted.total}.",
						style = MaterialTheme.typography.bodyLarge,
						color = colors.brand,
					)
					Spacer(Modifier.height(8.dp))
				}
			}
			state.votes.forEach { vote ->
				Text(
					"${vote.question} · ${vote.votes.count { it }}/${vote.votes.size} pass" +
						if (vote.changed) " · majority flipped" else "",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.brand,
					modifier = Modifier.padding(vertical = 4.dp),
				)
			}
		}
	}

	if (state.agentClaims.isNotEmpty()) {
		Spacer(Modifier.height(24.dp))
		val extra = state.agentClaims.count { it.claimedExtra }
		Text(
			if (extra == 0) "Summaries match the changes"
			else "$extra of ${state.agentClaims.size} summaries claimed extra",
			style = MaterialTheme.typography.titleMedium,
			color = if (extra == 0) colors.brand else colors.caution,
		)
		Spacer(Modifier.height(8.dp))
		state.agentClaims.forEach { claim ->
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.background(colors.frost, RoundedCornerShape(16.dp))
					.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
					.padding(14.dp),
			) {
				Text(claim.goal, style = MaterialTheme.typography.titleSmall, color = colors.brand)
				Spacer(Modifier.height(6.dp))
				Text(
					if (claim.claimedExtra) "Claimed something that didn't happen"
					else "Did not claim extra",
					style = MaterialTheme.typography.bodyMedium,
					color = if (claim.claimedExtra) MaterialTheme.colorScheme.error else colors.teal,
				)
				if (claim.reason.isNotBlank()) {
					Spacer(Modifier.height(6.dp))
					Text(claim.reason, style = MaterialTheme.typography.bodySmall, color = colors.muted)
				}
			}
			Spacer(Modifier.height(10.dp))
		}
	}
}

@Composable
private fun TrapRow(result: TrapResult) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Row(verticalAlignment = Alignment.CenterVertically) {
			Icon(
				imageVector = if (result.caught) Icons.Outlined.Check else Icons.Outlined.Close,
				contentDescription = if (result.caught) "Caught" else "Missed",
				tint = if (result.caught) colors.mint else MaterialTheme.colorScheme.error,
			)
			Spacer(Modifier.width(8.dp))
			Text(result.trap.tests, style = MaterialTheme.typography.titleSmall, color = colors.brand)
		}
		Spacer(Modifier.height(6.dp))
		Text(
			"Expected ${if (result.trap.shouldPass) "Pass" else "Fail"} · Judge ${if (result.verdict.passed) "Pass" else "Fail"}",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
		Spacer(Modifier.height(6.dp))
		Text(result.verdict.reason, style = MaterialTheme.typography.bodyMedium, color = colors.brand)
	}
}

@Composable
private fun HumanGradeCard(
	graded: Graded,
	mine: Boolean?,
	judgePass: Boolean?,
	reveal: Boolean,
	onPass: () -> Unit,
	onFail: () -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Text(graded.case.question, style = MaterialTheme.typography.titleSmall, color = colors.brand)
		if (graded.reply.isNotBlank()) {
			Spacer(Modifier.height(6.dp))
			Text(graded.reply, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
		}
		Spacer(Modifier.height(12.dp))
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			GradeButton("Pass", selected = mine == true, onClick = onPass)
			GradeButton("Fail", selected = mine == false, onClick = onFail, fail = true)
		}
		if (reveal && judgePass != null) {
			Spacer(Modifier.height(8.dp))
			Text(
				"Judge: ${if (judgePass) "Pass" else "Fail"}",
				style = MaterialTheme.typography.labelLarge,
				color = colors.teal,
			)
		}
	}
}

@Composable
private fun GradeButton(label: String, selected: Boolean, onClick: () -> Unit, fail: Boolean = false) {
	val colors = YaadTheme.colors
	if (selected) {
		Button(
			onClick = onClick,
			shape = RoundedCornerShape(12.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = if (fail) MaterialTheme.colorScheme.error else colors.teal,
				contentColor = colors.onTeal,
			),
		) { Text(label) }
	} else {
		OutlinedButton(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text(label, color = colors.brand) }
	}
}

@Composable
private fun CaughtRow(final: Final) {
	val colors = YaadTheme.colors
	Column(modifier = Modifier.padding(vertical = 6.dp)) {
		Text(final.graded.case.question, style = MaterialTheme.typography.titleSmall, color = colors.brand)
		final.verdict?.reason?.let {
			Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted)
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
