package com.technolifestyle.yaad

import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.agent.*
import com.technolifestyle.yaad.database.GoalMode
import com.technolifestyle.yaad.database.GoalRun
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.ui.goals.event
import com.technolifestyle.yaad.ui.goals.restoreGoal
import java.time.LocalDateTime
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class GoalExecutionTest {
	private val now = LocalDateTime.parse("2026-12-21T14:00")
	private fun bill(date: String?) = Note(
		kind = "bill", title = "Electricity", text = "Private body", date = date,
		amount = 2450.0, todos = "Pay", photoPath = null,
	)

	@Test
	fun interruptedRunRestoresTheTurnAndOnlyConfirmedChanges() {
		val run = GoalRun(1, "Pay bills", GoalMode.AGENT)
		val events = listOf(
			Step.Result("createTask", true, "{}", "Add task: A").event(1, 2),
			Step.Result("setReminder", false, "Declined").event(1, 3),
			Step.TurnStarted(4).event(1, 3),
			Step.Calling("setReminder", "{}", write = true).event(1, 4),
		)
		val restored = restoreGoal(run, events)
		assertEquals("This goal stopped at step 4", restored.stoppedWhy)
		assertFalse(restored.running)
		assertTrue(restored.interrupted && restored.uncertain)
		assertEquals(listOf("Add task: A"), restored.changes)
		assertTrue(restored.timeline[1].failed)
		assertFalse(restoreGoal(run, events + Step.Stopped("Stop", emptyList()).event(1, 4)).interrupted)
		assertFalse(restoreGoal(run, listOf(Step.Answer("Done", emptyList(), 1, 100).event(1, 1))).interrupted)
	}

	@Test
	fun datedBillsOnlyWithinRemainingMonth() {
		val notes = listOf(
			bill(null), bill("invalid"), bill("2026-12-20"), bill("2027-01-01"),
			bill("2026-12-31"), bill("2026-12-31"), bill("2026-12-21"), bill("2026-12-22").copy(kind = "invite"),
		)
		assertEquals(listOf("2026-12-21T14:05", "2026-12-31T09:00"), billPlan(notes, now).map { it.at.toString() })
	}

	@Test
	fun stoppingAndRestartingRequiresNewApproval() = runTest {
		val gate = ApprovalGate()
		val writes = mutableListOf<BillReminder>()
		val workflow = billWorkflow(now, { listOf(bill("2026-12-22")) }, { it in writes }, gate) { writes += it }
		val interrupted = async { workflow.toList() }
		val stale = gate.pending.filterNotNull().first()
		interrupted.cancelAndJoin()
		assertNull(gate.pending.value)
		stale.answer.complete(true)
		val retry = async { workflow.toList() }
		val fresh = gate.pending.filterNotNull().first()
		assertNotSame(stale, fresh)
		assertTrue(writes.isEmpty())
		fresh.answer.complete(false)
		assertTrue((retry.await().last() as Step.Answer).changes.isEmpty())
		val allowed = async { workflow.toList() }
		gate.pending.filterNotNull().first().answer.complete(true)
		val result = allowed.await().last() as Step.Answer
		assertEquals(1, result.changes.size)
		assertEquals(0, result.tokens)
		assertTrue((workflow.toList().last() as Step.Answer).changes.isEmpty())
		assertEquals(1, writes.size)
	}

	@Test
	fun comparisonUsesOnlyReadOnlyToolsAndCountsDuplicateAndMissingProposals() = runTest {
		val notes = listOf(bill("2026-12-22"), bill("2026-12-26"))
		val proposal = FunctionCallPart("previewReminder", billPlan(notes, now).first().args())
		val turns = listOf(Turn(null, listOf(proposal, proposal), 100), Turn("Done", emptyList(), 50)).iterator()
		val result = compareBills(now, notes, {}) { tools, _ ->
			assertTrue(tools.none { it.changesThings || it.name == "setReminder" })
			Brain { turns.next() }
		}.toList().last() as Step.Answer
		assertEquals(150, result.tokens)
		assertTrue(result.text.contains("2 missing or extra"))
		assertTrue(result.changes.isEmpty())
	}

	@Test
	fun reviewFailureDoesNotLoseAnswerAndBudgetPreventsExtraCalls() = runTest {
		var calls = 0
		val reviewer = GoalReviewer { _, _, _ -> calls++; error("Offline") }
		val runner = ToolRunner(emptyList()) { false }
		val brain = Brain { Turn("Done", emptyList(), 50) }
		val results = Agent(brain, runner, reviewer = reviewer).run("goal").toList()
		assertTrue(results.filterIsInstance<Step.Review>().single().error!!.contains("Offline"))
		assertEquals("Done", (results.last() as Step.Answer).text)
		Agent(brain, runner, maxSteps = 1, reviewer = reviewer).run("goal").toList()
		Agent(brain, runner, maxTokens = 50, reviewer = reviewer).run("goal").toList()
		assertEquals(1, calls)
	}
}
