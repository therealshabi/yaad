package com.technolifestyle.yaad

import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.TextPart
import com.technolifestyle.yaad.agent.*
import com.technolifestyle.yaad.database.*
import com.technolifestyle.yaad.tools.*
import com.technolifestyle.yaad.ui.goals.after
import com.technolifestyle.yaad.ui.goals.event
import com.technolifestyle.yaad.ui.goals.restoreGoal
import java.time.LocalDateTime
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class GoalResumeTest {
	private val run = GoalRun(1, "Remind me about my bills", GoalMode.AGENT)
	private val writes = mutableListOf<String>()
	private val write = object : YaadTool {
		override val name = "setReminder"
		override val changesThings = true
		override val declaration = FunctionDeclaration(name, "Reminder", emptyMap())
		override fun describe(args: Map<String, JsonElement>) = args.text("message")
		override suspend fun run(args: Map<String, JsonElement>): JsonObject {
			writes += describe(args)
			return buildJsonObject { put("status", "set") }
		}
	}

	private fun call(message: String) = FunctionCallPart(write.name, mapOf("message" to JsonPrimitive(message)))

	private class Log {
		val events = mutableListOf<GoalEvent>()
		var plan = emptyList<PlanStep>()
		fun record(step: Step) {
			plan = plan.after(step)
			events += step.event(1, events.lastOrNull()?.number ?: 1, plan)
		}
	}

	@Test
	fun resumeCompletesOnlyThePendingCallWithNewApproval() = runTest {
		val log = Log()
		val plan = MakePlan(listOf(write.name)) { log.plan = it }
		val makePlan = FunctionCallPart("makePlan", mapOf("steps" to buildJsonArray { add(write.name); add(write.name) }))
		val replies = listOf(
			Turn(null, listOf(makePlan), 10),
			Turn("Two bills", listOf(call("Power"), call("Internet")), 30),
		).iterator()
		val firstGate = ApprovalGate()
		val tools = listOf(plan, write)
		val original = Agent({ replies.next() }, ToolRunner(tools, firstGate::ask))
		val job = launch { original.run(run.goal).collect(log::record) }
		firstGate.pending.filterNotNull().first().answer.complete(true)
		val stale = firstGate.pending.filterNotNull().first { it.text == "Internet" }
		job.cancelAndJoin()
		stale.answer.complete(true)
		val restored = restoreGoal(run, log.events)
		assertTrue(restored.canResume)
		assertEquals(listOf(true, false, false), restored.plan.map { it.completed })
		assertEquals(40, restored.tokens)
		val gate = ApprovalGate()
		val resumed = Agent(
			brain = { message ->
				val prompt = (message.parts.single() as TextPart).text
				assertTrue(prompt.contains("Power") && prompt.contains("Internet") && prompt.contains("Two bills"))
				Turn("Done", emptyList(), 20)
			},
			runner = ToolRunner(tools, gate::ask),
			exists = { write.describe(it.args) in writes },
		)
		val saved = decodeCheckpoint(log.events)
		val retry = launch { resumed.run(run.goal, saved).collect(log::record) }
		val fresh = gate.pending.filterNotNull().first()
		assertEquals("Internet", fresh.text)
		assertEquals(listOf("Power"), writes)
		fresh.answer.complete(true)
		retry.join()
		assertEquals(listOf("Power", "Internet"), writes)
		assertEquals(2, log.events.count { it.kind == EventKind.WRITE_CALL })
		val finished = restoreGoal(run, log.events)
		assertEquals(60, finished.tokens)
		assertEquals(3, finished.steps)
		assertEquals(writes, finished.changes)
		assertFalse(finished.canResume)
	}

	@Test
	fun writeAlreadyCommittedBeforeCrashIsNotExecutedAgain() = runTest {
		val log = Log()
		log.record(Step.TurnStarted(1))
		log.record(Step.ModelReply(Turn(null, listOf(call("Power")), 15)))
		log.record(Step.Calling(write.name, "{}", write = true))
		val resumed = Agent(
			{ Turn("Already set", emptyList(), 5) },
			ToolRunner(listOf(write)) { throw AssertionError("Unexpected approval") },
			exists = { true },
		)
		val steps = resumed.run(run.goal, decodeCheckpoint(log.events)).toList()
		assertTrue(steps.filterIsInstance<Step.Result>().single().text.contains("already exists"))
		assertTrue(writes.isEmpty())
		assertTrue((steps.last() as Step.Answer).changes.isEmpty())
	}

	@Test
	fun completedReviewDoesNotSpendAnotherTurnOrDuplicateFeedback() = runTest {
		val log = Log()
		log.record(Step.TurnStarted(1))
		log.record(Step.ModelReply(Turn("The draft", emptyList(), 70)))
		log.record(Step.TurnStarted(2, reviewing = true))
		log.record(Step.Review("Check the date", 20))
		val agent = Agent(
			{ error("Unexpected chat") }, ToolRunner(emptyList()) { false },
			reviewer = GoalReviewer { _, _, _ -> error("Unexpected second review") },
		)
		assertEquals(Step.Answer("The draft", emptyList(), 2, 90),
			agent.run(run.goal, decodeCheckpoint(log.events)).single())
	}

	@Test
	fun resumeCannotResetTurnTokenOrRepetitionLimits() = runTest {
		val log = Log()
		repeat(2) { index ->
			log.record(Step.TurnStarted(index + 1))
			log.record(Step.ModelReply(Turn(null, listOf(call("Power")), 20)))
			log.record(Step.Result(write.name, false, """{"error":"Denied"}"""))
		}
		val checkpoint = decodeCheckpoint(log.events)
		val runner = ToolRunner(listOf(write)) { throw AssertionError("Must not approve") }
		val brain = Brain { Turn(null, listOf(call("Power")), 10) }
		for (agent in listOf(Agent(brain, runner, maxSteps = 2), Agent(brain, runner, maxTokens = 40), Agent(brain, runner))) {
			val steps = agent.run(run.goal, checkpoint).toList()
			assertTrue(steps.last() is Step.Stopped)
			assertTrue(steps.none { it is Step.Calling })
		}
	}

	@Test
	fun billWorkflowKeepsOriginalDatesAndSkipsRefusedAndCompletedItems() = runTest {
		val now = LocalDateTime.parse("2026-12-21T14:00")
		val plan = listOf("Power", "Gas", "Internet").map { BillReminder(it, now.plusDays(1)) }
		val log = Log()
		log.record(Step.TurnStarted(1))
		log.record(Step.Result("findBills", true, JsonArray(plan.map { it.args() }).toString()))
		log.record(Step.TurnStarted(2))
		log.record(Step.Result("setReminder", true, "{}", "Power"))
		log.record(Step.TurnStarted(3))
		log.record(Step.Result("setReminder", false, "Declined"))
		log.record(Step.TurnStarted(4))
		log.record(Step.Calling("setReminder", plan.last().args().toString(), write = true))
		val gate = ApprovalGate()
		val flow = billWorkflow(now.plusHours(1), { error("Should not reload notes") }, { it == plan.first() },
			gate, decodeCheckpoint(log.events)) { writes += it.message }
		val job = launch { flow.collect(log::record) }
		val request = gate.pending.filterNotNull().first()
		assertTrue(request.text.contains(plan.last().description))
		request.answer.complete(true)
		job.join()
		assertEquals(listOf("Internet"), writes)
		assertEquals(4, log.events.last().number)
	}
}
