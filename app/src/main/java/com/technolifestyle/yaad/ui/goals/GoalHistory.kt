package com.technolifestyle.yaad.ui.goals

import com.technolifestyle.yaad.agent.PlanStep
import com.technolifestyle.yaad.agent.Step
import com.technolifestyle.yaad.agent.encode
import com.technolifestyle.yaad.database.EventKind
import com.technolifestyle.yaad.database.GoalEvent
import com.technolifestyle.yaad.database.GoalMode
import com.technolifestyle.yaad.database.GoalRun
import kotlinx.serialization.json.*

internal fun Step.event(runId: Long, number: Int, plan: List<PlanStep> = emptyList()): GoalEvent = when (this) {
	is Step.TurnStarted -> GoalEvent(runId = runId, number = this.number, kind = EventKind.TURN,
		text = if (reviewing) "Reviewing the result" else "Step ${this.number}", payload = "v1")
	is Step.ModelReply -> GoalEvent(runId = runId, number = number, kind = EventKind.MODEL,
		text = "", tokens = turn.tokens, payload = turn.encode())
	is Step.Notice -> GoalEvent(runId = runId, number = number, kind = EventKind.NOTICE, text = text)
	is Step.Calling -> GoalEvent(
		runId = runId, number = number, kind = if (write) EventKind.WRITE_CALL else EventKind.CALL,
		text = friendlyCall(tool, args),
	)
	is Step.Result -> GoalEvent(
		runId = runId, number = number, kind = if (ok) EventKind.SUCCESS else EventKind.FAILURE,
		text = if (ok) friendlyResult(tool, text) else failReason(text), change = if (ok) change else null,
		payload = buildJsonObject {
			put("tool", tool)
			put("text", text)
			putJsonArray("plan") {
				for (item in plan) addJsonObject {
					put("label", item.label)
					put("tool", item.tool)
					put("done", item.completed)
				}
			}
		}.toString(),
	)
	is Step.Review -> GoalEvent(
		runId = runId, number = number, kind = if (error == null) EventKind.REVIEW else EventKind.REVIEW_ERROR,
		text = error ?: issue, tokens = tokens,
	)
	is Step.Answer -> GoalEvent(runId = runId, number = steps, kind = EventKind.ANSWER,
		text = text.ifBlank { "No summary." }, tokens = tokens)
	is Step.Stopped -> GoalEvent(runId = runId, number = number, kind = EventKind.STOPPED, text = why,
		tokens = tokens, payload = if (retryable) "retry" else null)
}

internal fun GoalEvent.row(): TimelineRow? = when (kind) {
	EventKind.CALL, EventKind.WRITE_CALL -> TimelineRow(text, calling = true)
	EventKind.SUCCESS, EventKind.RESUME -> TimelineRow(text)
	EventKind.FAILURE, EventKind.STOPPED, EventKind.REVIEW_ERROR, EventKind.NOTICE -> TimelineRow(text, failed = true)
	else -> null
}

internal fun restoreGoal(run: GoalRun, events: List<GoalEvent>): GoalsUiState {
	val last = events.lastOrNull()
	val step = last?.number ?: 1
	val finished = last?.kind == EventKind.ANSWER
	val interrupted = !finished && last?.kind != EventKind.STOPPED
	val changes = events.mapNotNull { it.change }
	val canResume = run.mode != GoalMode.COMPARE && (interrupted || last.payload == "retry") &&
		events.firstOrNull { it.kind == EventKind.TURN }?.payload == "v1"
	val plan = events.lastOrNull { it.kind == EventKind.SUCCESS || it.kind == EventKind.FAILURE }?.payload?.let { raw ->
		Json.parseToJsonElement(raw).jsonObject.getValue("plan").jsonArray.map { entry ->
			val item = entry.jsonObject
			PlanStep(item.getValue("label").jsonPrimitive.content, item.getValue("tool").jsonPrimitive.contentOrNull,
				item.getValue("done").jsonPrimitive.boolean)
		}
	}.orEmpty()
	return GoalsUiState(
		run = run,
		canResume = canResume,
		plan = plan,
		interrupted = interrupted,
		steps = step,
		tokens = if (finished) last.tokens else events.filter {
			it.kind == EventKind.MODEL || it.kind == EventKind.REVIEW || it.kind == EventKind.REVIEW_ERROR
		}.sumOf { it.tokens },
		timeline = events.mapNotNull { it.row() },
		summary = last?.takeIf { finished }?.text,
		stoppedWhy = when {
			interrupted -> "This goal stopped at step $step"
			!finished -> last.text
			else -> null
		},
		changes = changes,
		review = events.lastOrNull { it.kind == EventKind.REVIEW },
		uncertain = events.lastOrNull {
			it.kind !in setOf(EventKind.STOPPED, EventKind.NOTICE, EventKind.RESUME)
		}?.kind == EventKind.WRITE_CALL,
	)
}
