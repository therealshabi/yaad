package com.technolifestyle.yaad.ui.goals

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.agent.Memory
import com.technolifestyle.yaad.agent.PlanStep
import com.technolifestyle.yaad.agent.Step
import com.technolifestyle.yaad.agent.newAgent
import com.technolifestyle.yaad.openTasksDb
import com.technolifestyle.yaad.tools.ApprovalGate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

data class TimelineRow(
	val text: String,
	val failed: Boolean = false,
	val calling: Boolean = false,
)

data class GoalsUiState(
	val draft: String = "",
	val running: Boolean = false,
	val plan: List<PlanStep> = emptyList(),
	val timeline: List<TimelineRow> = emptyList(),
	val summary: String? = null,
	val changes: List<String>? = null,
	val steps: Int? = null,
	val tokens: Int? = null,
	val stoppedWhy: String? = null,
	val error: String? = null,
)

class GoalsViewModel(application: Application) : AndroidViewModel(application) {
	val gate = ApprovalGate()
	private val memory = Memory(application)
	private val tasks = openTasksDb(application).tasks()

	private val _ui = MutableStateFlow(GoalsUiState())
	val ui: StateFlow<GoalsUiState> = _ui.asStateFlow()

	private var runJob: Job? = null
	private var stopRequested = false
	private val liveChanges = mutableListOf<String>()

	fun onDraftChange(value: String) {
		_ui.update { it.copy(draft = value) }
	}

	fun start(goal: String = _ui.value.draft) {
		val text = goal.trim()
		if (text.isEmpty() || _ui.value.running || gate.pending.value != null) return
		stopRequested = false
		liveChanges.clear()
		_ui.value = GoalsUiState(draft = "", running = true)
		runJob = viewModelScope.launch {
			try {
				val agent = newAgent(
					context = getApplication(),
					tasks = tasks,
					memory = memory,
					gate = gate,
					onPlan = { steps -> _ui.update { it.copy(plan = steps) } },
				)
				agent.run(text).collect { step -> apply(step) }
			} catch (e: CancellationException) {
				if (stopRequested) {
					showStopped("Stopped", liveChanges.toList())
				} else {
					throw e
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(
						running = false,
						error = e.message ?: "Could not run this goal.",
					)
				}
			}
		}
	}

	fun stop() {
		if (!_ui.value.running) return
		stopRequested = true
		gate.pending.value?.answer?.complete(false)
		runJob?.cancel()
	}

	fun allow() {
		gate.pending.value?.answer?.complete(true)
	}

	fun deny() {
		gate.pending.value?.answer?.complete(false)
	}

	private fun apply(step: Step) {
		when (step) {
			is Step.Calling -> _ui.update {
				it.copy(timeline = it.timeline + TimelineRow(friendlyCall(step.tool, step.args), calling = true))
			}

			is Step.Result -> {
				if (step.ok && parseObject(step.text).text("status") != "already exists") {
					rememberChange(step.tool)
				}
				_ui.update {
					it.copy(
						plan = it.plan.after(step),
						timeline = it.timeline + TimelineRow(
							text = if (step.ok) friendlyResult(step.tool, step.text) else failReason(step.text),
							failed = !step.ok,
						),
					)
				}
			}

			is Step.Answer -> _ui.update {
				it.copy(
					running = false,
					plan = it.plan.after(step),
					summary = step.text.ifBlank { "No summary." },
					changes = step.changes,
					steps = step.steps,
					tokens = step.tokens,
					stoppedWhy = null,
					error = null,
				)
			}

			is Step.Stopped -> showStopped(step.why, step.changes)
		}
	}

	private fun showStopped(why: String, changes: List<String>) {
		_ui.update {
			it.copy(
				running = false,
				stoppedWhy = why,
				changes = changes,
				summary = it.summary,
				timeline = it.timeline + TimelineRow(why, failed = true),
			)
		}
	}

	private fun rememberChange(tool: String) {
		val lastCall = _ui.value.timeline.lastOrNull { it.calling }?.text ?: return
		if (tool == "createTask" || tool == "setReminder" || tool == "remember") {
			liveChanges += lastCall
		}
	}
}

// One successful call completes at most one item, even when a tool is used twice.
internal fun List<PlanStep>.after(step: Step): List<PlanStep> {
	val tool = when (step) {
		is Step.Result -> if (step.ok) step.tool else return this
		is Step.Answer -> if (step.text.isNotBlank()) null else return this
		else -> return this
	}
	val next = indexOfFirst { !it.completed && it.tool == tool }
	if (next < 0) return this
	return mapIndexed { index, item -> if (index == next) item.copy(completed = true) else item }
}

private val json = Json { ignoreUnknownKeys = true }

internal fun friendlyCall(tool: String, args: String): String {
	val obj = parseObject(args)
	return when (tool) {
		"listNotesByDateRange" -> {
			val start = obj.text("startDate")
			val end = obj.text("endDate")
			if (start != null && end != null) "Looking up notes from $start to $end" else "Looking up dated notes"
		}
		"searchNotes" -> "Searching notes for ${obj.text("query") ?: "your notes"}"
		"makePlan" -> "Making a plan"
		"listTasks" -> "Listing open tasks"
		"createTask" -> "Adding a task" + (obj.text("title")?.let { ": $it" } ?: "")
		"setReminder" -> "Setting a reminder" + (obj.text("message")?.let { ": $it" } ?: "")
		"remember" -> "Saving a memory"
		else -> "Calling $tool"
	}
}

internal fun friendlyResult(tool: String, text: String): String {
	val obj = parseObject(text)
	return when (tool) {
		"searchNotes", "listNotesByDateRange" -> {
			val count = (obj?.get("results") as? JsonArray)?.size ?: 0
			when (count) {
				0 -> "Found no notes"
				1 -> "Found 1 note"
				else -> "Found $count notes"
			}
		}
		"makePlan" -> "Plan shown"
		"listTasks" -> {
			val count = (obj?.get("tasks") as? JsonArray)?.size ?: 0
			if (count == 1) "Found 1 open task" else "Found $count open tasks"
		}
		"createTask" -> if (obj.text("status") == "already exists") "Task already exists" else "Added a task"
		"setReminder" -> "Reminder set"
		"remember" -> "Memory saved"
		else -> "Finished $tool"
	}
}

internal fun failReason(text: String): String {
	val obj = parseObject(text)
	return obj.text("error") ?: text.ifBlank { "This step failed." }
}

private fun parseObject(raw: String): JsonObject? =
	runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()

private fun JsonObject?.text(key: String): String? =
	(this?.get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
