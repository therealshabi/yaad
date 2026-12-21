package com.technolifestyle.yaad.agent

import android.content.Context
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.database.TaskDao
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.CreateTask
import com.technolifestyle.yaad.tools.ListNotesByDateRange
import com.technolifestyle.yaad.tools.SearchNotes
import com.technolifestyle.yaad.tools.SetReminder
import com.technolifestyle.yaad.tools.ToolError
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.tools.YaadTool
import com.technolifestyle.yaad.tools.textOrNull
import com.technolifestyle.yaad.tools.toolModel
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.*
import kotlin.coroutines.cancellation.CancellationException

sealed interface Step {
	data class Calling(val tool: String, val args: String) : Step
	data class Result(val tool: String, val ok: Boolean, val text: String) : Step
	data class Answer(
		val text: String,
		val changes: List<String>,
		val steps: Int,
		val tokens: Int
	) : Step

	data class Stopped(val why: String, val changes: List<String>) : Step
}

class Agent(
	private val brain: Brain,
	private val runner: ToolRunner,
	private val maxSteps: Int = 8,
	private val maxTokens: Int = 40_000,
) {
	fun run(goal: String): Flow<Step> = flow {
		val changes = mutableListOf<String>()     // what really happened, kept by code
		val seen = HashMap<String, Int>()         // the same call again and again = stuck
		var tokens = 0
		var message = content { text(goal) }

		for (step in 1..maxSteps) {
			val turn = try {
				brain.send(message)
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				emit(Step.Stopped("Couldn't reach the model: ${e.message}", changes))
				return@flow
			}

			tokens += turn.tokens

			if (turn.calls.isEmpty()) {
				emit(Step.Answer(turn.text.orEmpty(), changes, step, tokens))
				return@flow
			}

			if (tokens > maxTokens) {
				emit(Step.Stopped("Token limit reached ($tokens)", changes))
				return@flow
			}

			val results = turn.calls.map { call ->
				val key = "${call.name} ${call.args}"
				val times = (seen[key] ?: 0) + 1
				seen[key] = times
				if (times > 2) {
					emit(
						Step.Stopped(
							"Stuck: called ${call.name} $times times with the same input",
							changes
						)
					)
					return@flow
				}

				emit(Step.Calling(call.name, JsonObject(call.args).toString()))

				val result = runner.run(call)
				val ok = "error" !in result
				val tool = runner.tools.find { it.name == call.name }
				val already = result["status"] == JsonPrimitive("already exists")
				if (ok && !already && tool?.changesThings == true) {
					changes += tool.describe(call.args)
					seen.clear() // something changed, so looking again is fine
					seen[key] = times
				}

				emit(Step.Result(call.name, ok, result.toString()))
				FunctionResponsePart(call.name, result, call.id)
			}

			message = content { results.forEach { part(it) } }
		}

		emit(Step.Stopped("Stopped after $maxSteps steps", changes))
	}
}

// The final summary is delivered as text, so its checklist row has no tool.
data class PlanStep(val label: String, val tool: String?, val completed: Boolean = false)

class MakePlan(private val toolNames: List<String>, private val onPlan: (List<PlanStep>) -> Unit) :
	YaadTool {
	override val name = "makePlan"
	override val changesThings = false
	override val declaration = FunctionDeclaration(
		name,
		"List the tool names you plan to call, in order. Do not include descriptions or a final response. " +
			"The app supplies checklist labels and the summary step.",
		mapOf(
			"steps" to Schema.array(
				Schema.enumeration(toolNames),
				"1 to 4 tool names in execution order. Repeat a name for separate calls.",
			),
		),
	)

	override fun describe(args: Map<String, JsonElement>) = "Show the plan"

	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val entries = (args["steps"] as? JsonArray).orEmpty()
		if (entries.size !in 1..4) throw ToolError("Give 1 to 4 tool names in steps.")
		val steps = entries.map { element ->
			// Also accept the previous {label, action} format, including JSON encoded as a string.
			val raw = (element as? JsonPrimitive)?.contentOrNull?.trim()
			val item = element as? JsonObject ?: raw?.takeIf { it.startsWith('{') }?.let {
				runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull()
			}
			val action = item?.textOrNull("action") ?: raw
			if (action == null || action !in toolNames) {
				throw ToolError("Use only these tool names in steps: ${toolNames.joinToString()}.")
			}
			PlanStep(item?.textOrNull("label") ?: labelFor(action), action)
		}
		onPlan(steps + PlanStep("Present summary", tool = null))
		return buildJsonObject { put("status", "shown") }
	}
}

class ListTasks(private val tasks: TaskDao) : YaadTool {
	override val name = "listTasks"
	override val changesThings = false
	override val declaration = FunctionDeclaration(
		name,
		"List the user's open tasks. Use it before adding tasks, and after, to check your work.",
		emptyMap(),
	)

	override fun describe(args: Map<String, JsonElement>) = "List tasks"
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val open = tasks.open()
		return buildJsonObject {
			putJsonArray("tasks") {
				open.forEach { t -> addJsonObject { put("title", t.title); put("due", t.due) } }
			}
		}
	}
}

fun newAgent(context: Context, tasks: TaskDao, memory: Memory, gate: ApprovalGate, onPlan: (List<PlanStep>) -> Unit): Agent {
	val actions = listOf(
		ListNotesByDateRange(Yaad.notes::inDateRange),
		SearchNotes { Yaad.index.catchUp() }, ListTasks(tasks),
		CreateTask(tasks), SetReminder(context), Remember(memory),
	)
	val tools = listOf(MakePlan(actions.map { it.name }, onPlan)) + actions

	val chat = toolModel(tools, agentRules(memory)).startChat()
	return Agent(GeminiBrain(chat), ToolRunner(tools, gate::ask))
}

internal fun planningRules(today: LocalDate): String {
	val monday = today.with(DayOfWeek.MONDAY)
	return """
	    This week (Monday to Sunday): $monday through ${monday.plusDays(6)}.
	    This month: ${today.withDayOfMonth(1)} through ${today.withDayOfMonth(today.lengthOfMonth())}.
	    For weekly, monthly or other date-based planning, call listNotesByDateRange for the entire
	    requested period after makePlan. Use the inclusive local dates above for "my week" or "this month".
	    Include every relevant dated commitment in chronological order, including bills, appointments,
	    deadlines, events and preparation. Keep the stated times and amounts. Distinguish past dates.
	    Do not substitute searchNotes for the range or fill gaps with unrelated or undated items.
	    For a specific topic or detail, use searchNotes. Planning alone does not authorize creating tasks
	    or reminders. Only propose changes when requested.
	""".trimIndent()
}

fun agentRules(memory: Memory) = """
    Work towards the user's goal in small steps:
    1. If it needs more than one step, call makePlan first.
    2. Look things up before you act. Act on facts from the notes, not guesses.
    3. If a tool returns an error, read it and fix the input, or tell the user. Don't repeat the same call.
    4. After you add tasks, call listTasks and check they are right.
    5. When the work is done, respond directly with Markdown text, without calling another tool.
       Summarize what you did, what you skipped and why.

    ${planningRules(LocalDate.now())}

    What you remember about the user:
    ${memory.facts().joinToString("; ").ifEmpty { "nothing yet" }}
""".trimIndent()
	private fun labelFor(action: String) = when (action) {
		"listNotesByDateRange" -> "Find notes in the date range"
		"searchNotes" -> "Search notes"
		"listTasks" -> "Check open tasks"
		"createTask" -> "Add a task"
		"setReminder" -> "Set a reminder"
		"previewReminder" -> "Preview a reminder"
		"remember" -> "Save a memory"
		else -> action
	}
