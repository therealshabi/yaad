package com.technolifestyle.yaad.ui.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun MemoryScreen(
	onBack: () -> Unit,
	viewModel: MemoryViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val facts by viewModel.facts.collectAsStateWithLifecycle()

	LaunchedEffect(Unit) { viewModel.refresh() }

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding(),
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
			Text("Memory", style = MaterialTheme.typography.titleLarge, color = colors.brand, modifier = Modifier.weight(1f))
			TextButton(onClick = viewModel::forgetEverything, enabled = facts.isNotEmpty()) {
				Text("Forget everything")
			}
		}

		if (facts.isEmpty()) {
			Text(
				"Nothing remembered yet.",
				color = colors.muted,
				modifier = Modifier.padding(20.dp),
			)
		} else {
			LazyColumn(
				contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp),
			) {
				items(facts, key = { it }) { fact ->
					Row(
						modifier = Modifier.fillMaxWidth(),
						verticalAlignment = Alignment.CenterVertically,
					) {
						Text(fact, color = colors.brand, modifier = Modifier.weight(1f).padding(end = 8.dp))
						IconButton(onClick = { viewModel.forget(fact) }) {
							Icon(Icons.Outlined.Delete, contentDescription = "Forget", tint = colors.muted)
						}
					}
				}
			}
		}
	}
}
