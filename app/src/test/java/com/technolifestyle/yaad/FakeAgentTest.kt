package com.technolifestyle.yaad

import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.technolifestyle.yaad.agent.Agent
import com.technolifestyle.yaad.agent.GoalReviewer
import com.technolifestyle.yaad.agent.Step
import com.technolifestyle.yaad.agent.Turn
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.tools.YaadTool
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class Fake(
	override val name: String,
	override val changesThings: Boolean,
	val body: () -> JsonObject,
) : YaadTool {
	override val declaration = FunctionDeclaration(name, "x", emptyMap())
	override fun describe(args: Map<String, JsonElement>) = "do $name"
	override suspend fun run(args: Map<String, JsonElement>) = body()
}

private val ok = { buildJsonObject { put("status", "ok") } }
private fun call(n: String, a: Int = 0) = FunctionCallPart(n, mapOf("a" to JsonPrimitive(a)))

private fun agent(turns: List<Turn>, allow: Boolean = true, maxSteps: Int = 8): Agent {
	val it = turns.iterator()
	val tools = listOf(Fake("read", false, ok), Fake("write", true, ok))
	return Agent({ _ -> it.next() }, ToolRunner(tools) { allow }, maxSteps)
}

class FakeAgentTest {
	@Test
	fun reviewerSeesOnlyConfirmedWritesBeforeAnswer() = runTest {
		val turns = listOf(
			Turn(null, listOf(call("write"), call("denied")), 40),
			Turn("Both done", emptyList(), 60),
		).iterator()
		val runner = ToolRunner(listOf(Fake("write", true, ok), Fake("denied", true, ok))) { it == "do write" }
		val reviewer = GoalReviewer { goal, changes, draft ->
			assertEquals("Do both", goal)
			assertEquals(listOf("do write"), changes)
			assertEquals("Both done", draft)
			Step.Review("Only one change was made.", 20)
		}
		val steps = Agent({ turns.next() }, runner, reviewer = reviewer).run("Do both").toList()
		assertTrue(steps[steps.lastIndex - 1] is Step.Review)
		val answer = steps.last() as Step.Answer
		assertEquals(120, answer.tokens)
		assertEquals(3, answer.steps)
	}

	
	@Test
	fun finishesAndReportsRealChanges() = runTest {
		val steps = agent(
			listOf(
				Turn(null, listOf(call("read")), 100),
				Turn(null, listOf(call("write")), 100),
				Turn("Done", emptyList(), 100),
			)
		).run("goal").toList()
		val answer = steps.last() as Step.Answer
		assertEquals(listOf("do write"), answer.changes)
		assertEquals(3, answer.steps)
	}
	
	@Test
	fun refusedChangeIsNotReported() = runTest {
		val steps = agent(
			listOf(
				Turn(null, listOf(call("write")), 100),
				Turn("Done!", emptyList(), 100), // the model claims it, the code knows better
			), allow = false
		).run("goal").toList()
		assertTrue((steps.last() as Step.Answer).changes.isEmpty())
	}
	
	@Test
	fun stopsWhenStuck() = runTest {
		val steps = agent(List(8) { Turn(null, listOf(call("read")), 100) }).run("goal").toList()
		assertTrue((steps.last() as Step.Stopped).why.startsWith("Stuck"))
	}
}