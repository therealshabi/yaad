package com.technolifestyle.yaad

import androidx.compose.ui.text.font.FontWeight
import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.agent.Agent
import com.technolifestyle.yaad.agent.MakePlan
import com.technolifestyle.yaad.agent.PlanStep
import com.technolifestyle.yaad.agent.Step
import com.technolifestyle.yaad.agent.Turn
import com.technolifestyle.yaad.agent.planningRules
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.tools.ListNotesByDateRange
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.ui.goals.after
import com.technolifestyle.yaad.ui.goals.friendlyResult
import com.technolifestyle.yaad.ui.goals.summaryMarkdown
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalPlanningTest {
	private fun range(start: String, end: String) = FunctionCallPart(
		"listNotesByDateRange",
		mapOf("startDate" to JsonPrimitive(start), "endDate" to JsonPrimitive(end)),
	)

	@Test
	fun dateBoundariesUseLocalCalendar() {
		val rules = planningRules(LocalDate.of(2027, 1, 3))
		assertTrue(rules.contains("2026-12-28 through 2027-01-03"))
		assertTrue(rules.contains("2027-01-01 through 2027-01-31"))
		assertTrue(planningRules(LocalDate.of(2028, 2, 10)).contains("2028-02-01 through 2028-02-29"))
	}

	@Test
	fun weekPlanReturnsAllRowsWithoutApprovalAndCompletesInOrder() = runTest {
		val lookup = ListNotesByDateRange { start, end ->
			assertEquals("2026-12-21", start)
			assertEquals("2026-12-27", end)
			(21..27).map { day ->
				Note(kind = "bill", title = "Bill $day", text = "Pay by 5 PM", date = "2026-12-$day",
					amount = 2450.0, todos = "Save receipt", photoPath = null)
			}
		}
		var plan = emptyList<PlanStep>()
		val makePlan = MakePlan(listOf(lookup.name)) { plan = it }
		val steps = buildJsonArray {
			addJsonObject { put("label", "Check the week"); put("action", lookup.name) }
		}
		val turns = listOf(
			Turn(null, listOf(FunctionCallPart("makePlan", mapOf("steps" to steps))), 10),
			Turn(null, listOf(range("2026-12-21", "2026-12-27")), 10),
			Turn("Your week", emptyList(), 10),
		).iterator()
		val runner = ToolRunner(listOf(makePlan, lookup)) { throw AssertionError("Unexpected approval") }
		val agent = Agent({ turns.next() }, runner)
		val calls = mutableListOf<String>()
		agent.run("Plan my week from my notes").collect { step ->
			if (step is Step.Calling) calls += step.tool
			plan = plan.after(step)
			if (step is Step.Result && step.tool == lookup.name) {
				assertEquals(listOf(lookup.name, null), plan.map { it.tool })
				assertEquals(listOf(true, false), plan.map { it.completed })
				assertEquals("Found 7 notes", friendlyResult(step.tool, step.text))
				val rows = Json.parseToJsonElement(step.text).jsonObject.getValue("results").jsonArray
				assertEquals("Save receipt", rows.last().jsonObject["todos"]?.jsonPrimitive?.content)
				assertEquals(2450.0, rows.first().jsonObject["amount"]?.jsonPrimitive?.double)
			}
		}
		assertEquals(listOf("makePlan", lookup.name), calls)
		assertEquals(listOf(true, true), plan.map { it.completed })
	}

	@Test
	fun billPlanAcceptsToolNamesAndTracksEachReminderSeparately() = runTest {
		var plan = emptyList<PlanStep>()
		val tool = MakePlan(listOf("listNotesByDateRange", "setReminder")) { plan = it }
		val steps = buildJsonArray {
			add("listNotesByDateRange")
			add("setReminder")
			add("setReminder")
		}
		tool.run(mapOf("steps" to steps))
		assertEquals(listOf("listNotesByDateRange", "setReminder", "setReminder", null), plan.map { it.tool })
		assertEquals("Set a reminder", plan[1].label)
		plan = plan.after(Step.Result("setReminder", true, "{}"))
		assertEquals(listOf(false, true, false, false), plan.map { it.completed })
	}

	@Test
	fun encodedPlanItemsWorkButUnknownToolsCannotReplaceThePlan() = runTest {
		var plan = emptyList<PlanStep>()
		val tool = MakePlan(listOf("setReminder")) { plan = it }
		val runner = ToolRunner(listOf(tool)) { throw AssertionError("Planning must not request approval") }
		suspend fun submit(value: String) = runner.run(
			FunctionCallPart("makePlan", mapOf("steps" to buildJsonArray { add(value) }))
		)
		assertTrue("error" !in submit("""{"action":"setReminder","label":"Remind me about electricity"}"""))
		assertEquals("Remind me about electricity", plan.first().label)
		val original = plan
		assertTrue("error" in submit("answer"))
		assertTrue("error" in submit("Pay the electricity bill"))
		assertEquals(original, plan)
	}

	@Test
	fun onlyNonEmptyFinalTextCompletesTheSummary() {
		val plan = listOf(PlanStep("Present summary", tool = null))
		assertEquals(plan, plan.after(Step.Result("answer", true, "{}")))
		assertEquals(plan, plan.after(Step.Answer(" ", emptyList(), 2, 100)))
		assertTrue(plan.after(Step.Answer("Here is your week.", emptyList(), 3, 200)).single().completed)
	}

	@Test
	fun invalidDatesDoNotQueryAndSameDayIsAllowed() = runTest {
		val lookup = ListNotesByDateRange { start, end ->
			assertEquals("2026-12-22", start)
			assertEquals(start, end)
			emptyList()
		}
		val runner = ToolRunner(listOf(lookup)) { false }
		assertTrue("error" in runner.run(range("2026-02-29", "2026-03-01")))
		assertTrue("error" in runner.run(range("2026-12-23", "2026-12-22")))
		assertEquals(JsonArray(emptyList()), runner.run(range("2026-12-22", "2026-12-22"))["results"])
	}

	@Test
	fun repeatedActionsFailuresAndStopsDoNotOverstateProgress() {
		val steps = listOf(PlanStep("First", "createTask"), PlanStep("Second", "createTask"), PlanStep("Report", tool = null))
		val partial = steps.after(Step.Result("createTask", true, "{}"))
			.after(Step.Result("createTask", false, "Denied"))
			.after(Step.Stopped("Stopped", emptyList()))
		assertEquals(listOf(true, false, false), partial.map { it.completed })
	}

	@Test
	fun summaryRendersHeadingsBoldAndLists() {
		val result = summaryMarkdown("### Wednesday\n\n* **Dentist** at 4 PM\n* Bring reports")
		assertEquals("Wednesday\n• Dentist at 4 PM\n• Bring reports", result.text)
		assertEquals(2, result.spanStyles.count { it.item.fontWeight == FontWeight.Bold })
	}
}
