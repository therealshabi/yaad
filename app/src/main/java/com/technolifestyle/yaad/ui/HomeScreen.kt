package com.technolifestyle.yaad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun HomeScreen(
	onOpenSnap: () -> Unit,
	onOpenSearch: () -> Unit,
	onOpenAsk: () -> Unit,
	onOpenAssistant: () -> Unit,
	onOpenTasks: () -> Unit,
	onOpenGoals: () -> Unit,
	onOpenMemory: () -> Unit,
	onOpenMeaningLab: () -> Unit,
	onOpenSimilarityMap: () -> Unit,
	onOpenExam: (() -> Unit)? = null,
	onOpenAttack: (() -> Unit)? = null,
	onOpenCosts: (() -> Unit)? = null,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.verticalScroll(rememberScrollState())
			.padding(24.dp),
		verticalArrangement = Arrangement.Center,
	) {
		Text(
			text = "Yaad",
			style = MaterialTheme.typography.displayMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(8.dp))
		Text(
			text = "Snap notes from photos, or explore meaning on device.",
			style = MaterialTheme.typography.bodyLarge,
			color = colors.muted,
		)

		Spacer(Modifier.height(36.dp))

		HomeEntry(
			title = "Snap",
			subtitle = "Capture bills, invites, and whiteboards into notes",
			onClick = onOpenSnap,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Search",
			subtitle = "Find notes by words, meaning, or both",
			onClick = onOpenSearch,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Ask",
			subtitle = "Ask a question and see quotes from your notes",
			onClick = onOpenAsk,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Assistant",
			subtitle = "Chat, add tasks, and set reminders with approval",
			onClick = onOpenAssistant,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Tasks",
			subtitle = "See tasks, and cancel reminders",
			onClick = onOpenTasks,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Goals",
			subtitle = "Give a goal, watch the plan, approve changes",
			onClick = onOpenGoals,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Memory",
			subtitle = "See and forget facts the agent remembers",
			onClick = onOpenMemory,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Meaning lab",
			subtitle = "Compare phrases and tune similarity on device",
			onClick = onOpenMeaningLab,
		)
		Spacer(Modifier.height(14.dp))
		HomeEntry(
			title = "Similarity map",
			subtitle = "See clusters in a 10×10 score grid",
			onClick = onOpenSimilarityMap,
		)
		if (onOpenExam != null) {
			Spacer(Modifier.height(14.dp))
			HomeEntry(
				title = "Exam",
				subtitle = "Grade answers on a fixed notebook",
				onClick = onOpenExam,
			)
		}
		if (onOpenAttack != null) {
			Spacer(Modifier.height(14.dp))
			HomeEntry(
				title = "Attack lab",
				subtitle = "Poisoned notes. See what the defences hold.",
				onClick = onOpenAttack,
			)
		}
		if (onOpenCosts != null) {
			Spacer(Modifier.height(14.dp))
			HomeEntry(
				title = "Costs",
				subtitle = "Today's Gemini spend, cache, and a monthly what-if.",
				onClick = onOpenCosts,
			)
		}
	}
}

@Composable
private fun HomeEntry(
	title: String,
	subtitle: String,
	onClick: () -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(18.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(18.dp))
			.clickable(onClick = onClick)
			.padding(horizontal = 18.dp, vertical = 20.dp),
	) {
		Text(
			text = title,
			style = MaterialTheme.typography.titleLarge,
			color = colors.brand,
		)
		Spacer(Modifier.height(6.dp))
		Text(
			text = subtitle,
			style = MaterialTheme.typography.bodyMedium,
			color = colors.muted,
		)
	}
}
