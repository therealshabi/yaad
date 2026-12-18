package com.technolifestyle.yaad.ui.search

import android.view.ViewGroup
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.ui.theme.LocalYaadColors
import com.technolifestyle.yaad.ui.theme.YaadTheme

/**
 * System long-screenshots (OEM + AOSP) often stall after one page on Compose
 * [androidx.compose.foundation.verticalScroll] / LazyColumn when the screen has tall
 * heterogeneous cards. Notes works because it's a LazyColumn of short rows.
 *
 * Hosting the body in a real [NestedScrollView] gives View scroll-range semantics
 * those screenshot pipelines already understand.
 */
@Composable
fun SearchTestScreen(
	onBack: () -> Unit,
	viewModel: SearchTestViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val colorScheme = MaterialTheme.colorScheme
	val typography = MaterialTheme.typography
	val state by viewModel.ui.collectAsStateWithLifecycle()
	val notes by viewModel.notes.collectAsStateWithLifecycle()

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding(),
	) {
		Row(
			modifier = Modifier
				.zIndex(1f)
				.fillMaxWidth()
				.background(colors.atmosphereTop)
				.padding(horizontal = 20.dp, vertical = 16.dp),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.Top,
		) {
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = "Test my search",
					style = MaterialTheme.typography.headlineLarge,
					color = colors.brand,
				)
				Spacer(Modifier.height(4.dp))
				Text(
					text = "Add questions with the right note, then measure Recall@5.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			}
			TextButton(onClick = onBack, enabled = !state.running) {
				Text("Back", color = colors.teal)
			}
		}

		// Bound + clip so NestedScrollView cannot paint over the header.
		Box(
			modifier = Modifier
				.weight(1f)
				.fillMaxWidth()
				.clipToBounds(),
		) {
			AndroidView(
				factory = { context ->
					NestedScrollView(context).apply {
						isFillViewport = false
						clipChildren = true
						clipToPadding = true
						overScrollMode = android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS
						val composeView = ComposeView(context).apply {
							layoutParams = ViewGroup.LayoutParams(
								ViewGroup.LayoutParams.MATCH_PARENT,
								ViewGroup.LayoutParams.WRAP_CONTENT,
							)
							setViewCompositionStrategy(
								ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
							)
						}
						addView(composeView)
						tag = composeView
					}
				},
				update = { nest ->
					val composeView = nest.tag as ComposeView
					composeView.setContent {
						CompositionLocalProvider(LocalYaadColors provides colors) {
							MaterialTheme(
								colorScheme = colorScheme,
								typography = typography,
							) {
								SearchTestBody(
									state = state,
									notes = notes,
									onRunDay18 = viewModel::runDay18Experiment,
									onRunMemoryBench = viewModel::runMemoryBench,
									onRunDimBench = viewModel::runDimBench,
									onDraftQuestion = viewModel::onDraftQuestion,
									onSelectNote = viewModel::onSelectNote,
									onAddProbe = viewModel::addProbe,
									onRemoveProbe = viewModel::removeProbe,
									onRun = viewModel::run,
								)
							}
						}
					}
				},
				modifier = Modifier.fillMaxSize(),
			)
		}
	}
}

@Composable
private fun SearchTestBody(
	state: SearchTestUiState,
	notes: List<com.technolifestyle.yaad.database.Note>,
	onRunDay18: () -> Unit,
	onRunMemoryBench: () -> Unit,
	onRunDimBench: () -> Unit,
	onDraftQuestion: (String) -> Unit,
	onSelectNote: (Long?) -> Unit,
	onAddProbe: () -> Unit,
	onRemoveProbe: (Int) -> Unit,
	onRun: () -> Unit,
) {
	val colors = YaadTheme.colors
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
	var noteMenuOpen by remember { mutableStateOf(false) }
	val selectedTitle = notes.firstOrNull { it.id == state.selectedNoteId }?.title

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 20.dp)
			.padding(bottom = 28.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Button(
			onClick = onRunDay18,
			enabled = !state.running,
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
				if (state.running) (state.status ?: "Running…") else "Run Day 18 experiment",
				style = MaterialTheme.typography.labelLarge,
			)
		}
		Text(
			text = "Seeds 15 notes + 10 probes, rebuilds index at 600 / 200 / 1500, records Recall@5.",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)

		if (state.chunkRuns.isNotEmpty()) {
			Spacer(Modifier.height(10.dp))
			Text("Chunk size comparison", style = MaterialTheme.typography.titleLarge, color = colors.brand)
			state.chunkRuns.forEach { run ->
				ChunkRunCard(run)
			}
			state.winner?.let { winner ->
				Text(winner, style = MaterialTheme.typography.titleMedium, color = colors.teal)
			}
		}

		Spacer(Modifier.height(10.dp))
		Text("Speed & size", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		OutlinedButton(
			onClick = onRunMemoryBench,
			enabled = !state.running,
			modifier = Modifier
				.fillMaxWidth()
				.height(48.dp),
			shape = RoundedCornerShape(14.dp),
		) {
			Text("Bench memory vs DB (1,000 chunks)", style = MaterialTheme.typography.labelLarge)
		}
		state.memoryBench?.let { bench ->
			Text(
				text = "${bench.chunkCount} chunks — DB decode: ${bench.dbMs} ms · in memory: ${bench.memMs} ms",
				style = MaterialTheme.typography.bodyMedium,
				color = colors.teal,
			)
		}
		OutlinedButton(
			onClick = onRunDimBench,
			enabled = !state.running,
			modifier = Modifier
				.fillMaxWidth()
				.height(48.dp),
			shape = RoundedCornerShape(14.dp),
		) {
			Text("Compare 768-d vs 256-d recall", style = MaterialTheme.typography.labelLarge)
		}
		state.dimBench?.let { bench ->
			Text(
				text = "Meaning Recall@5 — ${bench.fullDims}-d: ${"%.0f".format(bench.fullRecall * 100)}% · " +
					"${bench.shortDims}-d: ${"%.0f".format(bench.shortRecall * 100)}% · " +
					"drop ${"%.0f".format(bench.recallDrop * 100)} pts",
				style = MaterialTheme.typography.bodyMedium,
				color = colors.teal,
			)
			Text(
				text = "256-d keeps the first third of each vector and re-normalises (≈3× smaller index).",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}

		Spacer(Modifier.height(10.dp))
		Text("Manual probes", style = MaterialTheme.typography.titleMedium, color = colors.brand)

		OutlinedTextField(
			value = state.draftQuestion,
			onValueChange = onDraftQuestion,
			label = { Text("Test question") },
			modifier = Modifier.fillMaxWidth(),
			shape = RoundedCornerShape(14.dp),
			colors = fieldColors,
			enabled = !state.running,
			singleLine = true,
		)

		OutlinedButton(
			onClick = { noteMenuOpen = true },
			modifier = Modifier.fillMaxWidth(),
			shape = RoundedCornerShape(14.dp),
			enabled = !state.running && notes.isNotEmpty(),
		) {
			Text(
				selectedTitle ?: if (notes.isEmpty()) "No notes yet" else "Pick the right note",
				style = MaterialTheme.typography.bodyMedium,
			)
		}
		DropdownMenu(expanded = noteMenuOpen, onDismissRequest = { noteMenuOpen = false }) {
			notes.forEach { note ->
				DropdownMenuItem(
					text = { Text(note.title) },
					onClick = {
						onSelectNote(note.id)
						noteMenuOpen = false
					},
				)
			}
		}

		Button(
			onClick = onAddProbe,
			enabled = !state.running,
			modifier = Modifier
				.fillMaxWidth()
				.height(48.dp),
			shape = RoundedCornerShape(14.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.teal,
				contentColor = colors.onTeal,
			),
		) {
			Text("Save question", style = MaterialTheme.typography.labelLarge)
		}
		state.error?.let {
			Text(it, style = MaterialTheme.typography.bodySmall, color = colors.caution)
		}

		if (state.probes.isNotEmpty()) {
			Spacer(Modifier.height(8.dp))
			Text("Questions", style = MaterialTheme.typography.titleLarge, color = colors.brand)
			state.probes.forEachIndexed { index, probe ->
				val noteTitle = notes.firstOrNull { it.id == probe.noteId }?.title
					?: "note #${probe.noteId}"
				Row(
					modifier = Modifier
						.fillMaxWidth()
						.background(colors.frost, RoundedCornerShape(12.dp))
						.border(1.dp, colors.edge, RoundedCornerShape(12.dp))
						.padding(12.dp),
					horizontalArrangement = Arrangement.SpaceBetween,
				) {
					Column(modifier = Modifier.weight(1f)) {
						Text(probe.question, style = MaterialTheme.typography.bodyMedium, color = colors.brand)
						Text("→ $noteTitle", style = MaterialTheme.typography.bodySmall, color = colors.muted)
					}
					TextButton(
						onClick = { onRemoveProbe(index) },
						enabled = !state.running,
					) {
						Text("Remove", color = colors.muted)
					}
				}
			}
		}

		Spacer(Modifier.height(6.dp))
		Button(
			onClick = onRun,
			enabled = !state.running && state.probes.isNotEmpty(),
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
				if (state.running) "Running…" else "Run",
				style = MaterialTheme.typography.labelLarge,
			)
		}

		if (state.words.recall != null) {
			Spacer(Modifier.height(8.dp))
			Text("Results", style = MaterialTheme.typography.titleLarge, color = colors.brand)
			BenchTable(
				words = state.words,
				meaning = state.meaning,
				both = state.both,
			)
			FailedBlock("Words failed", state.failedWords)
			FailedBlock("Meaning failed", state.failedMeaning)
			FailedBlock("Both failed", state.failedBoth)
		}
	}
}

@Composable
private fun ChunkRunCard(run: ChunkRunResult) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(12.dp),
	) {
		Text(
			text = "Chunk ${run.chunkSize}",
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(8.dp))
		BenchTable(words = run.words, meaning = run.meaning, both = run.both)
		if (run.failedBoth.isNotEmpty()) {
			Spacer(Modifier.height(8.dp))
			Text(
				"Hybrid failed: " + run.failedBoth.joinToString(),
				style = MaterialTheme.typography.bodySmall,
				color = colors.caution,
			)
		}
		run.failWhy?.let {
			Spacer(Modifier.height(6.dp))
			Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted)
		}
	}
}

@Composable
private fun BenchTable(
	words: ModeBench,
	meaning: ModeBench,
	both: ModeBench,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(12.dp),
	) {
		Row(Modifier.fillMaxWidth()) {
			Text("Mode", Modifier.weight(1.2f), style = MaterialTheme.typography.labelLarge, color = colors.muted)
			Text("Recall@5", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.muted)
			Text("ms / search", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.muted)
		}
		Spacer(Modifier.height(8.dp))
		BenchRow("Words", words)
		BenchRow("Meaning", meaning)
		BenchRow("Both", both)
	}
}

@Composable
private fun BenchRow(label: String, bench: ModeBench) {
	val colors = YaadTheme.colors
	Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
		Text(label, Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium, color = colors.brand)
		Text(
			bench.recall?.let { "%.0f%%".format(it * 100) } ?: "—",
			Modifier.weight(1f),
			style = MaterialTheme.typography.bodyMedium,
			color = colors.teal,
		)
		Text(
			bench.msPerSearch?.toString() ?: "—",
			Modifier.weight(1f),
			style = MaterialTheme.typography.bodyMedium,
			color = colors.muted,
		)
	}
}

@Composable
private fun FailedBlock(title: String, failed: List<String>) {
	if (failed.isEmpty()) return
	val colors = YaadTheme.colors
	Column {
		Text(title, style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(6.dp))
		failed.forEach { q ->
			Text("• $q", style = MaterialTheme.typography.bodySmall, color = colors.caution)
		}
	}
}
