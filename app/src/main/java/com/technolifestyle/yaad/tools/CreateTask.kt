package com.technolifestyle.yaad.tools

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.technolifestyle.yaad.database.Task
import com.technolifestyle.yaad.database.TaskDao
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate

class CreateTask(private val tasks: TaskDao) : YaadTool {
	override val name = "createTask"
	override val changesThings = true
	override val declaration = FunctionDeclaration(
		name,
		"Add one task to the user's to-do list. It does not send a notification; use setReminder for that.",
		mapOf(
			"title" to Schema.string("What to do, under 10 words"),
			"due" to Schema.string("Due date as YYYY-MM-DD. Leave out if there is none")
		),
		optionalParameters = listOf("due"),
	)
	
	override fun describe(args: Map<String, JsonElement>) =
		"Add task: ${args.textOrNull("title")}" +
				(args.textOrNull("due")?.let { ", due $it" } ?: "")
	
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val due = args.textOrNull("due")
		if (due != null && runCatching { LocalDate.parse(due) }.isFailure) {
			throw ToolError("due must look like 2026-12-18")
		}
		
		val id = tasks.insert(Task(title = args.text("title"), due = due))
		return buildJsonObject {
			put("status", if (id == -1L) "already exists" else "created")
		}
	}
}