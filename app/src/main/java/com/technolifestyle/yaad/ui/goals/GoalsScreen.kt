package com.technolifestyle.yaad.ui.goals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.agent.BILL_GOAL
import com.technolifestyle.yaad.database.GoalEvent
import com.technolifestyle.yaad.database.GoalMode
import com.technolifestyle.yaad.database.ReviewCounts
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.text.NumberFormat

private val exampleGoals = listOf(
	"Plan my week from my notes",
	BILL_GOAL,
)

@Composable
fun GoalsScreen(
	onBack: () -> Unit,
	onOpenMemory: () -> Unit,
	viewModel: GoalsViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val state = viewModel.ui.collectAsStateWithLifecycle().value
	val pending by viewModel.gate.pending.collectAsStateWithLifecycle()
	val counts by viewModel.reviewCounts.collectAsStateWithLifecycle(initialValue = null)
	val listState = rememberLazyListState()
	var showBills by rememberSaveable { mutableStateOf(false) }
	BackHandler(enabled = pending != null) { }

	LaunchedEffect(state.timeline.size, state.summary, state.stoppedWhy, pending != null, state.running) {
		if (state.interrupted || state.stoppedWhy != null) {
			listState.scrollToItem(0)
			return@LaunchedEffect
		}
		val last = listState.layoutInfo.totalItemsCount - 1
		if (last >= 0) listState.animateScrollToItem(last)
	}

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.imePadding(),
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 4.dp, vertical = 4.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			IconButton(onClick = onBack) {
				Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.brand)
			}
			Text("Goals", style = MaterialTheme.typography.titleLarge, color = colors.brand, modifier = Modifier.weight(1f))
			TextButton(onClick = onOpenMemory) { Text("Memory") }
			TextButton(onClick = viewModel::stop, enabled = state.running) {
				Icon(Icons.Outlined.Stop, contentDescription = null, tint = if (state.running) colors.brand else colors.muted)
				Text("Stop", color = if (state.running) colors.brand else colors.muted)
			}
		}

		if ((state.running || state.loading) && pending == null) {
			Row(
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(10.dp),
			) {
				CircularProgressIndicator(
					modifier = Modifier.size(20.dp),
					color = colors.teal,
					strokeWidth = 2.dp,
				)
				val status = when {
					state.loading -> "Loading goal history…"
					state.reviewing -> "Checking the answer…"
					state.run?.mode == GoalMode.COMPARE -> "Comparing plans · no reminders will be set"
					state.run?.mode == GoalMode.BILLS -> "Checking bills on this phone…"
					else -> "Working on your goal…"
				}
				Text(status, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
			}
		}

		LazyColumn(
			modifier = Modifier
				.weight(1f)
				.fillMaxWidth(),
			state = listState,
			contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
			verticalArrangement = Arrangement.spacedBy(10.dp),
		) {
			if (state.stoppedWhy != null && state.run != null) {
				item {
					Column(
						modifier = Modifier.fillMaxWidth().background(colors.cautionWash, RoundedCornerShape(16.dp)).padding(16.dp),
						verticalArrangement = Arrangement.spacedBy(8.dp),
					) {
						Text(state.stoppedWhy, style = MaterialTheme.typography.titleMedium, color = colors.caution)
						Text(state.run.goal, color = colors.brand)
						state.changes.orEmpty().forEach { Text("✓ $it", color = colors.brand) }
						if (state.uncertain) {
							Text("The last action wasn't confirmed. Check it before approving it again.", color = colors.caution)
						}
						if (state.canResume) {
							Text("Resume keeps completed steps. Pending changes need fresh approval.", color = colors.muted)
						} else if (state.interrupted && state.run.mode != GoalMode.COMPARE) {
							Text("This run has no saved checkpoint. Check previous changes before starting over.", color = colors.muted)
						}
						Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
							if (state.canResume) {
								Button(
									onClick = viewModel::resumeGoal,
									colors = ButtonDefaults.buttonColors(containerColor = colors.teal, contentColor = colors.onTeal),
								) { Text("Resume") }
							}
							OutlinedButton(onClick = viewModel::startAgain) { Text("Start over") }
						}
					}
				}
			}

			if (!state.running && !state.loading) {
				item {
					OutlinedTextField(
						value = state.draft,
						onValueChange = viewModel::onDraftChange,
						label = { Text("What do you want done?") },
						modifier = Modifier.fillMaxWidth(),
						enabled = pending == null,
						shape = RoundedCornerShape(14.dp),
						colors = OutlinedTextFieldDefaults.colors(
							focusedBorderColor = colors.teal,
							unfocusedBorderColor = colors.edge,
							focusedLabelColor = colors.teal,
							unfocusedLabelColor = colors.muted,
							cursorColor = colors.teal,
							focusedTextColor = colors.brand,
							unfocusedTextColor = colors.brand,
							focusedContainerColor = colors.frost,
							unfocusedContainerColor = colors.frost,
						),
					)
					Spacer(Modifier.height(10.dp))
					Button(
						onClick = { viewModel.start() },
						enabled = state.draft.isNotBlank() && pending == null,
						modifier = Modifier.fillMaxWidth(),
						colors = ButtonDefaults.buttonColors(containerColor = colors.teal, contentColor = colors.onTeal),
					) {
						Icon(Icons.Outlined.PlayArrow, contentDescription = null)
						Text("Start")
					}
					Spacer(Modifier.height(12.dp))
					exampleGoals.forEach { goal ->
						FilterChip(
							selected = state.draft == goal,
							onClick = { viewModel.onDraftChange(goal) },
							label = { Text(goal) },
							colors = FilterChipDefaults.filterChipColors(
								containerColor = colors.frost,
								labelColor = colors.brand,
							),
						)
						Spacer(Modifier.height(8.dp))
					}
					OutlinedButton(onClick = { showBills = !showBills }, modifier = Modifier.fillMaxWidth()) {
						Text(if (showBills) "Hide bill options" else "Bill reminders · Kotlin vs agent")
					}
					if (showBills) {
						Spacer(Modifier.height(8.dp))
						Text(
							"From today through month-end, at 9 AM on each due date. If 9 AM has passed today, use five minutes from now.",
							color = colors.brand, style = MaterialTheme.typography.bodyMedium,
						)
						TextButton(onClick = { viewModel.start(GoalMode.BILLS) }) {
							Text("Set reminders with Kotlin")
						}
						Text(
							"Compare sends note titles, dates and kinds to Gemini. No reminders are set.",
							color = colors.muted, style = MaterialTheme.typography.bodySmall,
						)
						TextButton(onClick = { viewModel.start(GoalMode.COMPARE) }) { Text("Compare plans · dry run") }
					}
				}
			}

			if (state.plan.isNotEmpty()) {
				item {
					Text("Plan", style = MaterialTheme.typography.titleMedium, color = colors.brand)
					Spacer(Modifier.height(6.dp))
					state.plan.forEach { step ->
						Row(
							modifier = Modifier.padding(vertical = 4.dp),
							verticalAlignment = Alignment.CenterVertically,
							horizontalArrangement = Arrangement.spacedBy(8.dp),
						) {
							Icon(
								imageVector = if (step.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
								contentDescription = if (step.completed) "Completed" else "Not completed",
								tint = if (step.completed) colors.teal else colors.muted,
							)
							Text(step.label, color = colors.brand)
						}
					}
				}
			}

			items(state.timeline) { row ->
				TimelineItem(row)
			}

			state.error?.let { error ->
				item { TimelineItem(TimelineRow(error, failed = true)) }
			}

			if (!state.running && state.summary != null) {
				item {
					val body = remember(state.summary) { summaryMarkdown(state.summary) }
					ResultCard(if (state.run?.mode == GoalMode.COMPARE) "Bill comparison" else "Summary", body)
				}
				item {
					val changed = state.changes.orEmpty()
					ResultCard(
						"What really changed",
						AnnotatedString(if (changed.isEmpty()) "Nothing was changed" else changed.joinToString("\n")),
					)
				}
				state.review?.let { review ->
					item { ReviewCard(review, counts, viewModel::rateReview) }
				}
				if (state.steps != null && state.tokens != null) {
					item {
						Text(
							"${state.steps} steps · ${NumberFormat.getIntegerInstance().format(state.tokens)} tokens",
							style = MaterialTheme.typography.bodySmall,
							color = colors.muted,
						)
					}
				}
			}
		}

		pending?.let { request ->
			ApprovalCard(request, { request.answer.complete(true) }, { request.answer.complete(false) })
		}
	}
}

@Composable
private fun ReviewCard(review: GoalEvent, counts: ReviewCounts?, rate: (Boolean) -> Unit) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier.fillMaxWidth().background(colors.frost, RoundedCornerShape(16.dp)).padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Text("Second opinion · ${review.tokens} tokens", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Text(review.text.ifBlank { "No issue flagged." }, color = if (review.text.isBlank()) colors.brand else colors.caution)
		if (review.text.isNotBlank()) {
			Text("Was this a real issue?", color = colors.brand)
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				FilterChip(selected = review.confirmed == true, onClick = { rate(true) }, label = { Text("Yes") })
				FilterChip(selected = review.confirmed == false, onClick = { rate(false) }, label = { Text("No") })
			}
		}
		if (counts != null) {
			Text(
				"${counts.confirmed} confirmed in ${counts.reviewed} reviews · ${counts.flagged} flagged · ${counts.flagged - counts.rated} unrated",
				style = MaterialTheme.typography.bodySmall, color = colors.muted,
			)
		}
	}
}

@Composable
private fun TimelineItem(row: TimelineRow) {
	val colors = YaadTheme.colors
	val tint = if (row.failed) colors.caution else colors.teal
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.background(if (row.failed) colors.cautionWash else colors.frost, RoundedCornerShape(14.dp))
			.padding(12.dp),
		horizontalArrangement = Arrangement.spacedBy(10.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Icon(
			imageVector = when {
				row.failed -> Icons.Outlined.ErrorOutline
				row.calling -> Icons.Outlined.PlayArrow
				else -> Icons.Outlined.CheckCircle
			},
			contentDescription = null,
			tint = tint,
		)
		Text(row.text, color = if (row.failed) colors.caution else colors.brand)
	}
}

@Composable
private fun ResultCard(title: String, body: AnnotatedString) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.padding(16.dp),
	) {
		Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.brand)
		Spacer(Modifier.height(8.dp))
		Text(body, color = colors.brand)
	}
}

@Composable
internal fun ApprovalCard(
	request: ApprovalGate.Request,
	onAllow: () -> Unit,
	onDeny: () -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 4.dp)
			.background(colors.cautionWash, RoundedCornerShape(16.dp))
			.padding(16.dp),
	) {
		Text(request.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.brand)
		Spacer(Modifier.height(12.dp))
		Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			OutlinedButton(onClick = onDeny, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
				Text("Don't allow")
			}
			Button(
				onClick = onAllow,
				modifier = Modifier.weight(1f).height(48.dp),
				shape = RoundedCornerShape(14.dp),
				colors = ButtonDefaults.buttonColors(containerColor = colors.teal, contentColor = colors.onTeal),
			) {
				Text("Allow")
			}
		}
	}
}
