package com.technolifestyle.yaad.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDateTime
import java.time.ZoneId

class AddToCalendar(private val context: Context) : YaadTool {
	override val name = "addToCalendar"
	override val changesThings = true
	override val declaration = FunctionDeclaration(
		name,
		"Open the calendar app with an event filled in. The user still taps Save there. " +
			"This does not write the event itself, and it does not send a notification.",
		mapOf(
			"title" to Schema.string("Event title, under 12 words"),
			"start" to Schema.string(
				"Local start as YYYY-MM-DDTHH:MM, for example 2026-12-25T18:00"
			),
			"end" to Schema.string(
				"Local end as YYYY-MM-DDTHH:MM. Leave out for one hour after start"
			),
			"description" to Schema.string("Optional notes for the event"),
		),
		optionalParameters = listOf("end", "description"),
	)

	override fun describe(args: Map<String, JsonElement>) =
		"Add to calendar: ${args.textOrNull("title")}, at ${
			args.textOrNull("start")?.replace('T', ' ')
		}"

	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val title = args.text("title")
		val start = parseWhen(args.text("start"), "start")
		val end = args.textOrNull("end")?.let { parseWhen(it, "end") } ?: start.plusHours(1)
		if (!end.isAfter(start)) throw ToolError("end must be after start")

		val zone = ZoneId.systemDefault()
		val intent = Intent(Intent.ACTION_INSERT).apply {
			data = CalendarContract.Events.CONTENT_URI
			putExtra(CalendarContract.Events.TITLE, title)
			putExtra(
				CalendarContract.EXTRA_EVENT_BEGIN_TIME,
				start.atZone(zone).toInstant().toEpochMilli(),
			)
			putExtra(
				CalendarContract.EXTRA_EVENT_END_TIME,
				end.atZone(zone).toInstant().toEpochMilli(),
			)
			args.textOrNull("description")?.let {
				putExtra(CalendarContract.Events.DESCRIPTION, it)
			}
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		}

		try {
			context.startActivity(intent)
		} catch (_: ActivityNotFoundException) {
			throw ToolError("No calendar app is available.")
		}

		return buildJsonObject {
			put("status", "opened")
			put("message", "Calendar opened. The event is saved only if the user taps Save.")
		}
	}

	private fun parseWhen(value: String, field: String): LocalDateTime =
		runCatching { LocalDateTime.parse(value) }.getOrNull()
			?: throw ToolError("$field must look like 2026-12-25T18:00")
}
