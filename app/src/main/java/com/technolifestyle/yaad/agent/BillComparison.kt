package com.technolifestyle.yaad.agent

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.tools.*
import java.time.LocalDateTime
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.*

// The benchmark never constructs a real reminder tool. No WorkManager, memory or task writes.
private class PreviewReminder : YaadTool {
	val proposals = mutableListOf<BillReminder>()
	override val name = "previewReminder"
	override val changesThings = false
	override val declaration = FunctionDeclaration(
		name, "Record a proposed bill reminder for comparison only. Nothing is scheduled.",
		mapOf("message" to Schema.string("Pay <exact bill title>"), "when" to Schema.string("Local YYYY-MM-DDTHH:MM")),
	)
	override fun describe(args: Map<String, JsonElement>) = "Preview a reminder"
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val at = runCatching { LocalDateTime.parse(args.text("when")) }.getOrNull()
			?: throw ToolError("Use a valid local date and time.")
		proposals += BillReminder(args.text("message"), at)
		return buildJsonObject { put("status", "preview only") }
	}
}

internal fun billDifferences(expected: List<BillReminder>, proposed: List<BillReminder>): List<String> {
	val missing = expected.toMutableList()
	val extra = proposed.filterNot { missing.remove(it) }
	return missing.map { "Missing: ${it.description}" } + extra.map { "Extra: ${it.description}" }
}

internal fun compareBills(
	now: LocalDateTime,
	notes: List<Note>,
	onPlan: (List<PlanStep>) -> Unit,
	brain: (List<YaadTool>, String) -> Brain = { tools, rules -> GeminiBrain(toolModel(tools, rules).startChat()) },
): Flow<Step> = flow {
	// Both paths start from the same snapshot. Only the fields needed for this test leave the phone.
	val snapshot = notes.map { it.copy(text = "", todos = "", amount = null) }
	val start = TimeSource.Monotonic.markNow()
	val expected = billPlan(snapshot, now)
	val kotlinTime = start.elapsedNow()
	val agentStart = TimeSource.Monotonic.markNow()
	val preview = PreviewReminder()
	val lookup = ListNotesByDateRange { from, to -> snapshot.filter { it.date != null && it.date in from..to } }
	val tools = listOf(MakePlan(listOf(lookup.name, preview.name), onPlan), lookup, preview)
	val today = now.toLocalDate()
	val end = today.withDayOfMonth(today.lengthOfMonth())
	val fallback = now.plusMinutes(5).withSecond(0).withNano(0)
	val rules = """
		Simulate only. First makePlan, then listNotesByDateRange from $today through $end.
		For every distinct kind=bill title and date, call previewReminder once. Message must be
		"Pay " followed by the exact title. Use 09:00 on its due date, or $fallback if today's
		09:00 has passed. Ignore all other notes. Finish with text, never claim anything was scheduled.
	""".trimIndent()
	val agent = Agent(brain(tools, rules), ToolRunner(tools) { false })
	var failures = 0
	agent.run(BILL_GOAL).collect { step ->
		when (step) {
			is Step.Answer -> {
				val elapsed = agentStart.elapsedNow()
				val differences = billDifferences(expected, preview.proposals)
				val report = buildString {
					appendLine("**Dry run · nothing scheduled**")
					appendLine("Kotlin: $kotlinTime · 0 tokens · ${expected.size} expected")
					appendLine("Agent: $elapsed · ${step.tokens} tokens · ${preview.proposals.size} proposed")
					appendLine("${differences.size} missing or extra reminders · $failures failed calls")
					appendLine()
					appendLine("**Kotlin reference**")
					expected.forEach { appendLine("- ${it.description}") }
					differences.forEach { appendLine("- $it") }
					appendLine()
					append("Same note snapshot. Excludes loading notes, scheduling, approvals and the second review.")
				}
				emit(step.copy(text = report))
			}
			is Step.Stopped -> emit(step.copy(why = "Comparison incomplete. ${step.why}"))
			else -> {
				if (step is Step.Result && !step.ok) failures++
				emit(step)
			}
		}
	}
}
