package com.technolifestyle.yaad.ui.goals

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.AppController
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.agent.BILL_GOAL
import com.technolifestyle.yaad.agent.GoalCheckpoint
import com.technolifestyle.yaad.agent.Memory
import com.technolifestyle.yaad.agent.PlanStep
import com.technolifestyle.yaad.agent.Step
import com.technolifestyle.yaad.agent.billWorkflow
import com.technolifestyle.yaad.agent.compareBills
import com.technolifestyle.yaad.agent.decodeCheckpoint
import com.technolifestyle.yaad.agent.newAgent
import com.technolifestyle.yaad.agent.reminderExists
import com.technolifestyle.yaad.database.EventKind
import com.technolifestyle.yaad.database.GoalEvent
import com.technolifestyle.yaad.database.GoalMode
import com.technolifestyle.yaad.database.GoalRun
import com.technolifestyle.yaad.openTasksDb
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.scheduleReminder
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

data class TimelineRow(
	val text: String,
	val failed: Boolean = false,
	val calling: Boolean = false,
)

data class GoalsUiState(
	val draft: String = "",
	val loading: Boolean = false,
	val run: GoalRun? = null,
	val interrupted: Boolean = false,
	val canResume: Boolean = false,
	val uncertain: Boolean = false,
	val reviewing: Boolean = false,
	val review: GoalEvent? = null,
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
	private val tasksDb = openTasksDb(application)
	private val journal = (application as AppController).goalsDb.journal()
	val reviewCounts = journal.reviewCounts()

	private val _ui = MutableStateFlow(GoalsUiState(loading = true))
	val ui: StateFlow<GoalsUiState> = _ui.asStateFlow()

	private var runJob: Job? = null
	private var stopRequested = false
	private var recoveryShown = false
	private val restored = viewModelScope.async {
		try {
			val last = journal.latest()
			_ui.value = if (last == null) GoalsUiState() else restoreGoal(last, journal.events(last.id))
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			_ui.value = GoalsUiState(error = "Could not load goal history: ${e.message}")
		}
	}

	suspend fun shouldOpenRecovery(): Boolean {
		restored.await()
		if (recoveryShown || !_ui.value.interrupted) return false
		recoveryShown = true
		return true
	}

	fun onDraftChange(value: String) {
		_ui.update { it.copy(draft = value) }
	}

	fun start(mode: GoalMode = GoalMode.AGENT, goal: String = _ui.value.draft) {
		val text = if (mode == GoalMode.AGENT) goal.trim() else BILL_GOAL
		if (text.isNotEmpty()) launchRun(GoalRun(goal = text, mode = mode))
	}

	fun resumeGoal() {
		val state = _ui.value
		if (state.canResume && state.run != null) launchRun(state.run)
	}

	private fun launchRun(run: GoalRun) {
		val current = _ui.value
		if (current.loading || current.running || gate.pending.value != null) return
		stopRequested = false
		val resuming = run.id != 0L
		_ui.value = if (resuming) current.copy(
			running = true, interrupted = false, canResume = false, stoppedWhy = null, error = null,
		) else GoalsUiState(run = run, running = true)
		runJob = viewModelScope.launch {
			var id = run.id
			try {
				val checkpoint = if (resuming) {
					val saved = decodeCheckpoint(journal.events(id))
					val resume = GoalEvent(runId = id, number = saved.turns, kind = EventKind.RESUME, text = "Resumed goal")
					journal.append(resume)
					_ui.update { it.copy(timeline = it.timeline + listOfNotNull(resume.row())) }
					saved
				} else {
					id = withContext(NonCancellable) { journal.start(run) }
					_ui.update { it.copy(run = run.copy(id = id)) }
					null
				}
				execute(run, checkpoint).collect { step -> record(id, step) }
			} catch (e: CancellationException) {
				if (!stopRequested) throw e
				if (_ui.value.running) finishStopped(id, "Stopped by you")
			} catch (e: Exception) {
				finishStopped(id, e.message ?: "Could not run this goal.")
			}
		}
	}

	private suspend fun execute(run: GoalRun, checkpoint: GoalCheckpoint?): Flow<Step> {
		val now = LocalDateTime.now()
		val today = now.toLocalDate()
		suspend fun notes() = Yaad.notes.inDateRange(today.toString(), today.withDayOfMonth(today.lengthOfMonth()).toString())
		val onPlan: (List<PlanStep>) -> Unit = { steps -> _ui.update { it.copy(plan = steps) } }
		return when (run.mode) {
			GoalMode.AGENT -> newAgent(getApplication(), tasksDb.tasks(), memory, gate, onPlan).run(run.goal, checkpoint)
			GoalMode.COMPARE -> compareBills(now, notes(), onPlan)
			GoalMode.BILLS -> billWorkflow(now, ::notes, { reminder ->
				tasksDb.reminders().all().first().any {
					it.message == reminder.message && it.at.substringBefore('T') == reminder.at.toLocalDate().toString()
				} || (checkpoint != null && reminderExists(getApplication(), reminder))
			}, gate, checkpoint) { reminder ->
				check(NotificationManagerCompat.from(getApplication()).areNotificationsEnabled()) {
					"Notifications are off. Enable them in Settings and start again."
				}
				scheduleReminder(getApplication(), reminder.message, reminder.at)
			}
		}
	}

	fun stop() {
		if (!_ui.value.running) return
		stopRequested = true
		runJob?.cancel()
	}

	fun startAgain() {
		val run = _ui.value.run ?: return
		start(run.mode, run.goal)
	}

	fun allow() {
		gate.pending.value?.answer?.complete(true)
	}

	fun deny() {
		gate.pending.value?.answer?.complete(false)
	}

	fun rateReview(real: Boolean) {
		val review = _ui.value.review ?: return
		viewModelScope.launch {
			try {
				journal.rate(review.id, real)
				_ui.update { if (it.review?.id == review.id) it.copy(review = review.copy(confirmed = real)) else it }
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				_ui.update { it.copy(error = "Could not save review feedback: ${e.message}") }
			}
		}
	}

	// Save before continuing the flow: a call must be durable before a tool can execute.
	private suspend fun record(id: Long, step: Step) = withContext(NonCancellable) {
		val plan = _ui.value.plan.after(step)
		val raw = step.event(id, _ui.value.steps ?: 1, plan)
		val event = if (_ui.value.run?.mode == GoalMode.COMPARE) raw.copy(payload = null) else raw
		val eventId = journal.record(event)
		_ui.update { current ->
			val state = current.copy(
				steps = event.number,
				timeline = current.timeline + listOfNotNull(event.row()),
				plan = plan,
			)
			when (step) {
				is Step.TurnStarted -> state.copy(reviewing = step.reviewing)
				is Step.ModelReply -> state.copy(tokens = (state.tokens ?: 0) + step.turn.tokens)
				is Step.Notice -> state
				is Step.Calling -> state.copy(uncertain = step.write)
				is Step.Result -> state.copy(uncertain = false, changes = state.changes.orEmpty() + listOfNotNull(event.change))
				is Step.Review -> state.copy(
					reviewing = false, review = if (step.error == null) event.copy(id = eventId) else null,
					tokens = (state.tokens ?: 0) + step.tokens,
				)
				is Step.Answer -> state.copy(running = false, summary = event.text, changes = step.changes, tokens = step.tokens)
				is Step.Stopped -> state.copy(
					running = false, reviewing = false, stoppedWhy = step.why, changes = step.changes,
					tokens = step.tokens, canResume = event.payload != null && current.steps != null,
				)
			}
		}
	}

	private suspend fun finishStopped(id: Long, reason: String) {
		try {
			if (id > 0) {
				val state = _ui.value
				record(id, Step.Stopped(reason, state.changes.orEmpty(), state.tokens ?: 0, retryable = stopRequested))
			} else {
				_ui.update { it.copy(running = false, error = "Could not start goal: $reason") }
			}
		} catch (e: Exception) {
			_ui.update {
				it.copy(
					running = false, stoppedWhy = reason,
					error = "History could not be saved. Check the last action before retrying. ${e.message}",
				)
			}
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
		"findBills" -> "Finding bills due this month"
		"previewReminder" -> "Previewing ${obj.text("message")} at ${obj.text("when")}"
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
		"findBills" -> "${json.parseToJsonElement(text).jsonArray.size} upcoming bill reminders"
		"previewReminder" -> "Preview recorded · nothing scheduled"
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
		"setReminder" -> if (obj.text("status") == "already exists") "Already scheduled" else "Reminder set"
		"remember" -> if (obj.text("status") == "already exists") "Already remembered" else "Memory saved"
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
