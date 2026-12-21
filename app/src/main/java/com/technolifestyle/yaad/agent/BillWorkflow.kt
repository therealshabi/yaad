package com.technolifestyle.yaad.agent

import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.tools.ApprovalGate
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.*

const val BILL_GOAL = "Make sure I don't miss any bill this month"

data class BillReminder(val message: String, val at: LocalDateTime) {
	val description get() = "$message at ${at.toString().replace('T', ' ')}"
	fun args() = buildJsonObject {
		put("message", message)
		put("when", at.toString())
	}
}

// Room stores the main note date as ISO text. Ignore malformed dates rather than guessing.
internal fun billPlan(notes: List<Note>, now: LocalDateTime): List<BillReminder> {
	val today = now.toLocalDate()
	val last = today.withDayOfMonth(today.lengthOfMonth())
	return notes.mapNotNull { note ->
		if (note.kind != "bill") return@mapNotNull null
		val due = note.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
		if (due !in today..last) return@mapNotNull null
		val morning = due.atTime(9, 0)
		val at = if (morning > now) morning else now.plusMinutes(5).withSecond(0).withNano(0)
		BillReminder("Pay ${note.title.trim()}", at)
	}.distinct().sortedBy { it.at }
}

internal fun billWorkflow(
	now: LocalDateTime,
	load: suspend () -> List<Note>,
	alreadyScheduled: suspend (BillReminder) -> Boolean,
	gate: ApprovalGate,
	checkpoint: GoalCheckpoint? = null,
	schedule: suspend (BillReminder) -> Unit,
): Flow<Step> = flow {
	val previous = checkpoint?.results.orEmpty()
	val changes = checkpoint?.changes.orEmpty().toMutableList()
	val plan = if (previous.isEmpty()) {
		if (checkpoint == null) emit(Step.TurnStarted(1))
		if (checkpoint?.inFlight != true) emit(Step.Calling("findBills", "{}"))
		val planned = billPlan(load(), now)
		val snapshot = JsonArray(planned.map { it.args() })
		emit(Step.Result("findBills", true, snapshot.toString()))
		planned
	} else {
		require(previous.first().tool == "findBills")
		Json.parseToJsonElement(previous.first().text).jsonArray.map {
			BillReminder(it.jsonObject.getValue("message").jsonPrimitive.content,
				LocalDateTime.parse(it.jsonObject.getValue("when").jsonPrimitive.content))
		}
	}
	val processed = previous.drop(1)
	var existing = processed.count { it.ok && it.change == null }
	for ((index, reminder) in plan.withIndex()) {
		if (index < processed.size) {
			if (processed[index].ok && !alreadyScheduled(reminder)) {
				emit(Step.Notice("No longer scheduled: ${reminder.description}. Not repeated."))
			}
			continue
		}
		if (checkpoint?.turns != index + 2) emit(Step.TurnStarted(index + 2))
		if (checkpoint?.turns != index + 2 || !checkpoint.inFlight) {
			emit(Step.Calling("setReminder", reminder.args().toString(), write = true))
		}
		val result = try {
			when {
				alreadyScheduled(reminder) -> {
					existing++
					Step.Result("setReminder", true, """{"status":"already exists"}""")
				}
				!gate.ask("Set reminder: ${reminder.description}?") ->
					Step.Result("setReminder", false, "Reminder declined.")
				else -> {
					schedule(reminder)
					val change = "Reminder: ${reminder.description}"
					changes += change
					Step.Result("setReminder", true, """{"status":"set"}""", change)
				}
			}
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Step.Result("setReminder", false, e.message ?: "Could not schedule this reminder.")
		}
		emit(result)
	}
	val summary = if (plan.isEmpty()) "No dated bills due from today through the end of this month."
	else "${changes.size} scheduled · $existing already scheduled · ${plan.size - existing - changes.size} declined or failed"
	emit(Step.Answer(summary, changes, 1 + plan.size, 0))
}
