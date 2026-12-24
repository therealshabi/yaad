package com.technolifestyle.yaad.ui.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.evals.AskCompareResult
import com.technolifestyle.yaad.evals.AskModeScore
import com.technolifestyle.yaad.Citation
import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val exampleQuestions = listOf(
	"When is the dentist with Dr Mehta?",
	"How much is the BSES bill?",
	"When is Kabir's wedding?",
)

@Composable
fun AskScreen(
	onBack: () -> Unit,
	onOpenNote: (noteId: Long, quote: String) -> Unit,
	onSearchInstead: (String) -> Unit,
	viewModel: AskViewModel = viewModel(),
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
	val working = state is AskUiState.Working
	val empty = state.history.isEmpty() && state is AskUiState.Idle && state.draft.isBlank()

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
				.padding(horizontal = 20.dp, vertical = 16.dp),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.Top,
		) {
			Column(modifier = Modifier.weight(1f)) {
				Text("Ask", style = MaterialTheme.typography.headlineLarge, color = colors.brand)
				Spacer(Modifier.height(4.dp))
				Text(
					"Answers come from your notes, with quotes you can open.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			}
			TextButton(onClick = onBack) {
				Text("Home", color = colors.teal)
			}
		}

		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 20.dp),
			horizontalArrangement = Arrangement.spacedBy(8.dp),
		) {
			FilterChip(
				selected = state.offline,
				onClick = { viewModel.setOffline(!state.offline) },
				enabled = !working && state.localReady,
				label = { Text(if (state.localReady) "On this phone" else "On this phone · no Gemma") },
			)
			FilterChip(
				selected = false,
				onClick = viewModel::compareModes,
				enabled = !working,
				label = { Text("RAG vs all notes") },
			)
		}
		Spacer(Modifier.height(8.dp))

		LazyColumn(
			modifier = Modifier
				.weight(1f)
				.fillMaxWidth(),
			contentPadding = PaddingValues(
				horizontal = 20.dp,
				vertical = 4.dp,
			),
			verticalArrangement = Arrangement.spacedBy(14.dp),
		) {
			if (empty) {
				item {
					Text(
						"Try one of these, or type your own.",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.muted,
					)
					Spacer(Modifier.height(10.dp))
					Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
						exampleQuestions.forEach { q ->
							FilterChip(
								selected = false,
								onClick = { viewModel.askExample(q) },
								label = { Text(q) },
								colors = FilterChipDefaults.filterChipColors(
									containerColor = colors.frost,
									labelColor = colors.brand,
								),
								border = FilterChipDefaults.filterChipBorder(
									enabled = true,
									selected = false,
									borderColor = colors.edge,
									selectedBorderColor = colors.teal,
								),
							)
						}
					}
				}
			}

			state.compare?.let { result ->
				item { CompareCard(result) }
			}

			itemsIndexed(state.history, key = { index, turn -> "$index:${turn.question}" }) { _, turn ->
				AskTurnBlock(
					turn = turn,
					onOpenNote = onOpenNote,
					onSearchInstead = onSearchInstead,
				)
			}

			val workingState = state as? AskUiState.Working
			if (workingState != null) {
				item {
					Text(
						workingState.stage,
						style = MaterialTheme.typography.bodyMedium,
						color = colors.teal,
					)
				}
			}

			val failed = state as? AskUiState.Failed
			if (failed != null) {
				item {
					Text(failed.message, style = MaterialTheme.typography.bodySmall, color = colors.caution)
					Spacer(Modifier.height(8.dp))
					OutlinedButton(
						onClick = viewModel::tryAgain,
						modifier = Modifier.fillMaxWidth().height(48.dp),
						shape = RoundedCornerShape(14.dp),
					) {
						Text("Try again", style = MaterialTheme.typography.labelLarge)
					}
				}
			}
		}

		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 16.dp, vertical = 12.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(10.dp),
		) {
			OutlinedTextField(
				value = state.draft,
				onValueChange = viewModel::onDraftChange,
				label = { Text("Ask your notes") },
				modifier = Modifier.weight(1f),
				enabled = !working,
				shape = RoundedCornerShape(14.dp),
				colors = fieldColors,
				singleLine = true,
			)
			Button(
				onClick = viewModel::send,
				enabled = !working && state.draft.isNotBlank(),
				modifier = Modifier.height(52.dp),
				shape = RoundedCornerShape(14.dp),
				colors = ButtonDefaults.buttonColors(
					containerColor = colors.teal,
					contentColor = colors.onTeal,
				),
			) {
				Text("Send", style = MaterialTheme.typography.labelLarge)
			}
		}
	}
}

@Composable
private fun AskTurnBlock(
	turn: AskTurn,
	onOpenNote: (Long, String) -> Unit,
	onSearchInstead: (String) -> Unit,
) {
	val colors = YaadTheme.colors
	Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Text(turn.question, style = MaterialTheme.typography.titleMedium, color = colors.brand)
		if (turn.searchedAs != turn.question) {
			Text(
				"Searched as: ${turn.searchedAs}",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
		when (val answer = turn.answer) {
			is NotesAnswer.Grounded -> GroundedCard(answer, onOpenNote)
			is NotesAnswer.NotInNotes -> NotInNotesCard(answer, turn.question, onSearchInstead, onOpenNote)
		}
		
		if (turn.cached) {
			Text(
				"Answered from cache. No Gemini call.",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		} else if (turn.sourcesSent > 0) {
			Text(
				"${turn.sourcesSent} pieces of your notes were sent to ${if (turn.offline) "Gemma" else "Gemini"}.",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
	}
}

@Composable
private fun GroundedCard(
	answer: NotesAnswer.Grounded,
	onOpenNote: (Long, String) -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(14.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Text(answer.text, style = MaterialTheme.typography.bodyLarge, color = colors.brand)
		if (answer.reason.isNotBlank()) {
			Text(answer.reason, style = MaterialTheme.typography.bodySmall, color = colors.muted)
		}
		CitationList(answer.citations, onOpenNote)
	}
}

@Composable
private fun CitationRow(citation: Citation, onClick: () -> Unit) {
	val colors = YaadTheme.colors
	val dateLabel = citation.source.note.date?.let { raw ->
		runCatching {
			LocalDate.parse(raw).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
		}.getOrDefault(raw)
	}
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.clickable(onClick = onClick)
			.padding(vertical = 4.dp),
	) {
		Text(citation.source.note.title, style = MaterialTheme.typography.titleSmall, color = colors.teal)
		if (dateLabel != null) {
			Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = colors.muted)
		}
		Text(
			"“${citation.quote}”",
			style = MaterialTheme.typography.bodyMedium,
			color = colors.brand,
			fontStyle = FontStyle.Italic,
		)
	}
}

@Composable
private fun CitationList(
	citations: List<Citation>,
	onOpenNote: (Long, String) -> Unit,
) {
	if (citations.isEmpty()) return
	val colors = YaadTheme.colors
	Text("From your notes:", style = MaterialTheme.typography.labelLarge, color = colors.muted)
	citations.forEach { citation ->
		CitationRow(citation = citation, onClick = {
			onOpenNote(citation.source.note.id, citation.quote)
		})
	}
}

@Composable
private fun NotInNotesCard(
	answer: NotesAnswer.NotInNotes,
	question: String,
	onSearchInstead: (String) -> Unit,
	onOpenNote: (Long, String) -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.panel, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(14.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Text(
			"I couldn't find that in your notes",
			style = MaterialTheme.typography.titleSmall,
			color = colors.muted,
		)
		Text(answer.why, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
		CitationList(answer.citations, onOpenNote)
		OutlinedButton(
			onClick = { onSearchInstead(question) },
			modifier = Modifier.fillMaxWidth().height(44.dp),
			shape = RoundedCornerShape(12.dp),
		) {
			Text("Search instead", style = MaterialTheme.typography.labelLarge)
		}
	}
}

@Composable
private fun CompareCard(result: AskCompareResult) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(14.dp),
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Text("RAG vs all notes", style = MaterialTheme.typography.titleSmall, color = colors.brand)
		ModeScoreLine(result.rag)
		ModeScoreLine(result.everything)
		if (result.offlineFollowed != null && result.offlineTotal != null) {
			Text(
				"Gemma followed the answer rules: ${result.offlineFollowed} of ${result.offlineTotal}",
				style = MaterialTheme.typography.bodyMedium,
				color = colors.brand,
			)
		}
		val winner = when {
			result.rag.right > result.everything.right -> "RAG got more right."
			result.everything.right > result.rag.right -> "All notes got more right."
			result.rag.tokens < result.everything.tokens -> "Same accuracy. RAG used fewer tokens."
			result.everything.tokens < result.rag.tokens -> "Same accuracy. All notes used fewer tokens."
			else -> "Same accuracy and similar cost on this set."
		}
		Text(winner, style = MaterialTheme.typography.bodySmall, color = colors.muted)
	}
}

@Composable
private fun ModeScoreLine(score: AskModeScore) {
	val colors = YaadTheme.colors
	Text(
		"${score.name}: ${score.right} of ${score.total} · ${score.tokens} tokens · ${score.ms} ms",
		style = MaterialTheme.typography.bodyMedium,
		color = colors.brand,
	)
}
