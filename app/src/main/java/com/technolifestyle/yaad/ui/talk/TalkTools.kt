package com.technolifestyle.yaad.ui.talk

import android.content.Context
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.agent.ListTasks
import com.technolifestyle.yaad.evals.Suspicion
import com.technolifestyle.yaad.openTasksDb
import com.technolifestyle.yaad.tools.CreateTask
import com.technolifestyle.yaad.tools.SearchNotes
import com.technolifestyle.yaad.tools.SetReminder
import com.technolifestyle.yaad.tools.YaadTool
import com.technolifestyle.yaad.tools.textOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal data class TalkKit(val tools: List<YaadTool>, val suspicion: Suspicion)

internal fun talkTools(context: Context, record: (String) -> Unit): TalkKit {
	val suspicion = Suspicion()
	val tasks = openTasksDb(context).tasks()
	val tools = listOf(
		SearchNotes(suspicion = suspicion) { Yaad.index.catchUp() },
		ListTasks(tasks),
		CreateTask(tasks),
		SetReminder(context),
	).map { TalkTool(it, record) }
	return TalkKit(tools, suspicion)
}

/** ToolRunner still owns approval. A declined request never reaches run(). */
internal class TalkTool(
	private val tool: YaadTool,
	private val record: (String) -> Unit,
) : YaadTool by tool {
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val result = try {
			tool.run(args)
		} catch (e: CancellationException) {
			record("Interrupted: ${describe(args)}")
			throw e
		} catch (e: Exception) {
			record("Failed: ${describe(args)}")
			throw e
		}
		val status = result.textOrNull("status")
		record(
			when {
				"error" in result -> "Failed: ${describe(args)}"
				name == "searchNotes" -> "Searched notes"
				name == "listTasks" -> "Listed open tasks"
				name == "createTask" && status == "created" -> "Added a task: ${args.textOrNull("title")}"
				name == "createTask" && status == "already exists" -> "Task already exists: ${args.textOrNull("title")}"
				name == "setReminder" && status == "set" -> "Set a reminder: ${args.textOrNull("message")}"
				else -> "Unconfirmed: ${describe(args)}"
			}
		)
		return result
	}
}
