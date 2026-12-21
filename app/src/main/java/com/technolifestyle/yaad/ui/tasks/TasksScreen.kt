package com.technolifestyle.yaad.ui.tasks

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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.database.Reminder
import com.technolifestyle.yaad.database.Task
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val overdueRed = Color(0xFFB3261E)

@Composable
fun TasksScreen(
	onBack: () -> Unit,
	viewModel: TasksViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val tasks by viewModel.tasks.collectAsStateWithLifecycle()
	val reminders by viewModel.reminders.collectAsStateWithLifecycle()
	val today = LocalDate.now()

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
				Icon(
					Icons.AutoMirrored.Filled.ArrowBack,
					contentDescription = "Back",
					tint = colors.brand,
				)
			}
			Text("Tasks", style = MaterialTheme.typography.titleLarge, color = colors.brand)
		}
		Text(
			"Tasks and reminders. Overdue dates are in red.",
			style = MaterialTheme.typography.bodyMedium,
			color = colors.muted,
			modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
		)

		LazyColumn(
			modifier = Modifier.fillMaxSize(),
			contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
			verticalArrangement = Arrangement.spacedBy(4.dp),
		) {
			item {
				Text(
					"Tasks",
					style = MaterialTheme.typography.titleMedium,
					color = colors.brand,
					modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
				)
			}
			if (tasks.isEmpty()) {
				item {
					Text(
						"No tasks yet. Ask the assistant to add one.",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.muted,
						modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
					)
				}
			} else {
				items(tasks, key = { "task-${it.id}" }) { task ->
					TaskRow(
						task = task,
						overdue = isOverdue(task, today),
						onDoneChange = { viewModel.setDone(task, it) },
					)
				}
			}

			item {
				Text(
					"Reminders",
					style = MaterialTheme.typography.titleMedium,
					color = colors.brand,
					modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
				)
			}
			if (reminders.isEmpty()) {
				item {
					Text(
						"No reminders yet. Ask the assistant to set one.",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.muted,
						modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
					)
				}
			} else {
				items(reminders, key = { "reminder-${it.id}" }) { reminder ->
					ReminderRow(
						reminder = reminder,
						onCancel = { viewModel.cancelReminder(reminder) },
					)
				}
			}
		}
	}
}

@Composable
private fun TaskRow(
	task: Task,
	overdue: Boolean,
	onDoneChange: (Boolean) -> Unit,
) {
	val colors = YaadTheme.colors
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp, vertical = 4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Checkbox(
			checked = task.done,
			onCheckedChange = onDoneChange,
			colors = CheckboxDefaults.colors(
				checkedColor = colors.teal,
				uncheckedColor = colors.edge,
				checkmarkColor = colors.onTeal,
			),
		)
		Column(modifier = Modifier.weight(1f)) {
			Text(
				task.title,
				style = MaterialTheme.typography.bodyLarge,
				color = if (overdue) overdueRed else colors.brand,
				textDecoration = if (task.done) TextDecoration.LineThrough else null,
			)
			task.due?.let { due ->
				Text(
					formatDue(due),
					style = MaterialTheme.typography.bodySmall,
					color = if (overdue) overdueRed else colors.muted,
				)
			}
		}
	}
}

@Composable
private fun ReminderRow(
	reminder: Reminder,
	onCancel: () -> Unit,
) {
	val colors = YaadTheme.colors
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp, vertical = 4.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
			Text(
				reminder.message,
				style = MaterialTheme.typography.bodyLarge,
				color = colors.brand,
			)
			Text(
				formatWhen(reminder.at),
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
		TextButton(onClick = onCancel) {
			Text("Cancel", color = colors.teal)
		}
	}
}

private fun isOverdue(task: Task, today: LocalDate): Boolean {
	if (task.done) return false
	val due = task.due?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
	return due.isBefore(today)
}

private fun formatDue(due: String): String {
	val date = runCatching { LocalDate.parse(due) }.getOrNull() ?: return due
	return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

private fun formatWhen(at: String): String {
	val time = runCatching { LocalDateTime.parse(at) }.getOrNull() ?: return at
	return time.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
}
