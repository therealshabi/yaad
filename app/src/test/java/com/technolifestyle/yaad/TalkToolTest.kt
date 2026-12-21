package com.technolifestyle.yaad

import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.ToolError
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.tools.YaadTool
import com.technolifestyle.yaad.tools.textOrNull
import com.technolifestyle.yaad.ui.talk.TalkTool
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkToolTest {
	private val events = mutableListOf<String>()
	private val gate = ApprovalGate()
	private val call = FunctionCallPart("createTask", buildJsonObject { put("title", "Call the plumber") })
	private var writes = 0

	private fun runner(status: String = "created"): ToolRunner {
		val task = object : YaadTool {
			override val name = "createTask"
			override val changesThings = true
			override val declaration = FunctionDeclaration(name, "Add task", emptyMap())
			override fun describe(args: Map<String, JsonElement>) = "Add task: ${args.textOrNull("title")}"
			override suspend fun run(args: Map<String, JsonElement>): JsonObject {
				writes++
				if (status == "fail") throw ToolError("Invalid date")
				return buildJsonObject { put("status", status) }
			}
		}
		return ToolRunner(listOf(TalkTool(task) { events.add(it) }), gate::ask)
	}

	@Test
	fun onlyExecutedChangesAreLoggedAndDuplicatesAreDistinct() = runTest {
		for (status in listOf("created", "already exists", "fail")) {
			val pending = async(start = CoroutineStart.UNDISPATCHED) { runner(status).run(call) }
			val approval = checkNotNull(gate.pending.value)
			assertEquals("Add task: Call the plumber", approval.text)
			assertEquals(events.size, writes)
			approval.answer.complete(true)
			val result = pending.await()
			if (status == "fail") assertEquals("Invalid date", result.textOrNull("error"))
			else assertEquals(status, result.textOrNull("status"))
		}
		assertEquals(
			listOf("Added a task: Call the plumber", "Task already exists: Call the plumber", "Failed: Add task: Call the plumber"),
			events,
		)
	}

	@Test
	fun decliningOrEndingTheSessionCannotRunPendingTools() = runTest {
		val denied = async(start = CoroutineStart.UNDISPATCHED) { runner().run(call) }
		checkNotNull(gate.pending.value).answer.complete(false)
		assertTrue("error" in denied.await())
		val interrupted = async(start = CoroutineStart.UNDISPATCHED) { runner().run(call) }
		val oldRequest = checkNotNull(gate.pending.value)
		interrupted.cancelAndJoin()
		oldRequest.answer.complete(true)
		assertNull(gate.pending.value)
		assertEquals(0, writes)
		assertTrue(events.isEmpty())
	}
}
