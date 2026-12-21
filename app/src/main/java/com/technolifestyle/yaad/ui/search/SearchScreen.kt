package com.technolifestyle.yaad.ui.search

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SearchScreen(
	onBack: () -> Unit,
	onOpenNote: (Note) -> Unit,
	onOpenTest: () -> Unit,
	initialQuery: String = "",
	viewModel: SearchViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val state by viewModel.ui.collectAsStateWithLifecycle()
	LaunchedEffect(initialQuery) {
		if (initialQuery.isNotBlank()) viewModel.onQueryChange(initialQuery)
	}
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
			.padding(horizontal = 20.dp, vertical = 16.dp),
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
		) {
			Text(
				text = "Search",
				style = MaterialTheme.typography.headlineLarge,
				color = colors.brand,
			)
			TextButton(onClick = onOpenTest) {
				Text("Test my search", color = colors.teal)
			}
		}
		Spacer(Modifier.height(4.dp))
		Text(
			text = "Find notes by words, meaning, or both.",
			style = MaterialTheme.typography.bodyMedium,
			color = colors.muted,
		)

		Spacer(Modifier.height(16.dp))

		OutlinedTextField(
			value = state.query,
			onValueChange = viewModel::onQueryChange,
			label = { Text("Search") },
			modifier = Modifier.fillMaxWidth(),
			singleLine = true,
			shape = RoundedCornerShape(14.dp),
			colors = fieldColors,
		)

		Spacer(Modifier.height(12.dp))

		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			SearchMode.entries.forEach { mode ->
				FilterChip(
					selected = state.mode == mode,
					onClick = { viewModel.onModeChange(mode) },
					label = { Text(mode.name) },
					colors = FilterChipDefaults.filterChipColors(
						selectedContainerColor = colors.teal.copy(alpha = 0.25f),
						selectedLabelColor = colors.brand,
						containerColor = colors.frost,
						labelColor = colors.muted,
					),
					border = FilterChipDefaults.filterChipBorder(
						enabled = true,
						selected = state.mode == mode,
						borderColor = colors.edge,
						selectedBorderColor = colors.teal,
					),
				)
			}
		}

		Spacer(Modifier.height(8.dp))
		Text(
			text = "Filter first (before scoring)",
			style = MaterialTheme.typography.labelMedium,
			color = colors.muted,
		)
		Spacer(Modifier.height(6.dp))
		Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
			FilterChip(
				selected = state.thisWeek,
				onClick = { viewModel.onThisWeekChange(!state.thisWeek) },
				label = { Text("This week") },
				colors = FilterChipDefaults.filterChipColors(
					selectedContainerColor = colors.mint.copy(alpha = 0.22f),
					selectedLabelColor = colors.brand,
					containerColor = colors.frost,
					labelColor = colors.muted,
				),
				border = FilterChipDefaults.filterChipBorder(
					enabled = true,
					selected = state.thisWeek,
					borderColor = colors.edge,
					selectedBorderColor = colors.mint,
				),
			)
			FilterChip(
				selected = state.billsOnly,
				onClick = { viewModel.onBillsOnlyChange(!state.billsOnly) },
				label = { Text("Bills only") },
				colors = FilterChipDefaults.filterChipColors(
					selectedContainerColor = colors.mint.copy(alpha = 0.22f),
					selectedLabelColor = colors.brand,
					containerColor = colors.frost,
					labelColor = colors.muted,
				),
				border = FilterChipDefaults.filterChipBorder(
					enabled = true,
					selected = state.billsOnly,
					borderColor = colors.edge,
					selectedBorderColor = colors.mint,
				),
			)
		}

		if (state.indexing) {
			Spacer(Modifier.height(10.dp))
			Text(
				text = "Indexing your notes…",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}

		state.error?.let {
			Spacer(Modifier.height(10.dp))
			Text(it, style = MaterialTheme.typography.bodySmall, color = colors.caution)
		}

		Spacer(Modifier.height(16.dp))

		when {
			state.query.isBlank() -> {
				Text(
					text = "Type to search your notes.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
				Spacer(Modifier.weight(1f))
			}

			state.searching -> {
				Text(
					text = "Searching…",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
				Spacer(Modifier.weight(1f))
			}

			state.hasSearched && state.results.isEmpty() -> {
				Text(
					text = "Nothing close to that. Try other words.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
				Spacer(Modifier.weight(1f))
			}

			else -> LazyColumn(
				modifier = Modifier.weight(1f),
				verticalArrangement = Arrangement.spacedBy(10.dp),
			) {
				items(state.results, key = { it.note.id }) { row ->
					SearchResultRow(row = row, onClick = { onOpenNote(row.note) })
				}
			}
		}

		Spacer(Modifier.height(16.dp))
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
private fun SearchResultRow(
	row: SearchResult,
	onClick: () -> Unit,
) {
	val colors = YaadTheme.colors
	val dateLabel = row.note.date?.let { raw ->
		runCatching {
			LocalDate.parse(raw).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
		}.getOrDefault(raw)
	}

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.clickable(onClick = onClick)
			.padding(14.dp),
	) {
		Text(
			text = row.note.title,
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
		if (dateLabel != null) {
			Spacer(Modifier.height(2.dp))
			Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = colors.muted)
		}
		Spacer(Modifier.height(8.dp))
		Text(
			text = row.hit.text,
			style = MaterialTheme.typography.bodyMedium,
			color = colors.brand,
			maxLines = 3,
			overflow = TextOverflow.Ellipsis,
		)
		Spacer(Modifier.height(8.dp))
		Text(
			text = "meaning %.2f · %d words".format(row.hit.cosine, row.hit.words),
			style = MaterialTheme.typography.labelMedium,
			color = colors.mint,
		)
	}
}
