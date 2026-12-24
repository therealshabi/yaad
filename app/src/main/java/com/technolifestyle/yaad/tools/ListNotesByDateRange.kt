package com.technolifestyle.yaad.tools

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.evals.redactOrders
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

class ListNotesByDateRange(
	private val lookup: suspend (String, String) -> List<Note>,
) : YaadTool {
	override val name = "listNotesByDateRange"
	override val changesThings = false
	override val declaration = FunctionDeclaration(
		name,
		"List every note dated within an inclusive range, in chronological order. " +
			"Use for weekly or monthly plans, bills and deadlines. Excludes undated notes.",
		mapOf(
			"startDate" to Schema.string("First day, YYYY-MM-DD"),
			"endDate" to Schema.string("Last day, YYYY-MM-DD"),
		),
	)

	override fun describe(args: Map<String, JsonElement>) =
		"List notes from ${args.textOrNull("startDate")} to ${args.textOrNull("endDate")}"

	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val start = parseDate(args.text("startDate"))
		val end = parseDate(args.text("endDate"))
		if (end < start) throw ToolError("endDate must be on or after startDate.")
		val notes = lookup(start.toString(), end.toString())
		return buildJsonObject {
			putJsonArray("results") {
				for ((_, kind, title, text, date, amount, todos) in notes) addJsonObject {
					put("date", date)
					put("kind", kind)
					put("title", title)
					put("text", redactOrders(title, text, date, amount))
					amount?.let { put("amount", it) }
					if (todos.isNotBlank()) put("todos", todos)
				}
			}
		}
	}

	private fun parseDate(value: String): LocalDate = try {
		LocalDate.parse(value)
	} catch (_: DateTimeParseException) {
		throw ToolError("Use a valid calendar date in YYYY-MM-DD format.")
	}
}
