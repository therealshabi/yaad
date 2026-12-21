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
