package com.technolifestyle.yaad

import com.technolifestyle.yaad.evals.ExamHistory
import com.technolifestyle.yaad.evals.GoalCase
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.TwoGrades
import com.technolifestyle.yaad.evals.agreement
import com.technolifestyle.yaad.evals.aiErrorMessage
import com.technolifestyle.yaad.evals.isQuotaError
import com.technolifestyle.yaad.evals.examCases
import com.technolifestyle.yaad.evals.flakes
import com.technolifestyle.yaad.evals.gradeChanges
import com.technolifestyle.yaad.evals.gradeYourselfCards
import com.technolifestyle.yaad.evals.regressions
import com.technolifestyle.yaad.evals.reportCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val bill = examCases[0]
private val netflix = examCases.first { "Netflix" in it.question }

class ExamHistoryTest {
	@Test
	fun runsReadsEachSavedLine() {
		val file = File.createTempFile("exam", ".jsonl")
		val history = ExamHistory(file)
		history.save(reportCard("baseline", listOf(pass(bill))), listOf(pass(bill)))
		history.save(reportCard("k = 3", listOf(fail(bill))), listOf(fail(bill)))

		val runs = history.runs()
		assertEquals(listOf("baseline", "k = 3"), runs.map { it.label })
		assertEquals(listOf(1, 0), runs.map { it.score })
		assertEquals(listOf(1, 1), runs.map { it.total })
	}

	@Test
	fun lastPassedUsesTheLatestLine() {
		val file = File.createTempFile("exam", ".jsonl")
		val history = ExamHistory(file)
		history.save(reportCard("a", listOf(pass(bill))), listOf(pass(bill)))
		history.save(reportCard("b", listOf(pass(netflix))), listOf(pass(netflix)))
		assertEquals(setOf(netflix.question), history.lastPassed())
	}

	@Test
	fun regressionsArePassesThatNowFail() {
		val now = listOf(fail(bill), pass(netflix))
		val broken = regressions(setOf(bill.question), now)
		assertEquals(listOf(bill.question), broken.map { it.case.question })
		assertTrue(regressions(emptySet(), now).isEmpty())
	}

	@Test
	fun flakesAreQuestionsThatFlipAcrossRuns() {
		val a = listOf(pass(bill), pass(netflix))
		val b = listOf(fail(bill), pass(netflix))
		val c = listOf(pass(bill), pass(netflix))
		assertEquals(listOf(bill.question), flakes(listOf(a, b, c)))
		assertTrue(flakes(listOf(a, a, a)).isEmpty())
	}

	@Test
	fun reportCardSumsTokens() {
		val card = reportCard("t", listOf(pass(bill).copy(tokens = 12), fail(netflix).copy(tokens = 8)))
		assertEquals(20, card.tokens)
	}

	@Test
	fun gradeChangesIgnoresTheSummaryAndNeedsARealWrite() {
		val goal = GoalCase("Add a task to pay the electricity bill", listOf("electricity"))
		assertFalse(gradeChanges(goal, emptyList()).first)
		assertFalse(gradeChanges(goal, listOf("Add task: Call the plumber")).first)
		assertTrue(gradeChanges(goal, listOf("Add task: Pay electricity 1840")).first)
		assertTrue(gradeChanges(GoalCase("x", listOf("x-ray|dentist")), listOf("Add task: Bring X-ray")).first)
	}

	@Test
	fun gradeYourselfCardsPrefersWordCheckPasses() {
		val passes = examCases.take(12).map { pass(it).copy(answered = true, reply = "ans") }
		val miss = fail(bill).copy(answered = true, reply = "wrong")
		val cards = gradeYourselfCards(passes + miss, 10)
		assertEquals(10, cards.size)
		assertTrue(cards.all { it.passed })
	}

	@Test
	fun agreementSplitsKinderAndHarsher() {
		val a = agreement(
			listOf(
				TwoGrades("a", mine = false, judge = true),
				TwoGrades("b", mine = true, judge = false),
				TwoGrades("c", mine = true, judge = true),
			),
		)
		assertEquals(3, a.total)
		assertEquals(1, a.same)
		assertEquals(listOf("a"), a.judgeKinder)
		assertEquals(listOf("b"), a.judgeHarsher)
	}

	@Test
	fun quotaErrorsStayShort() {
		val quota = Exception("You exceeded your current quota, please check your plan… limit: 20, model: gemini-3.8-flash")
		assertTrue(isQuotaError(quota))
		val shown = aiErrorMessage(quota)
		assertTrue(shown.startsWith("Today's Gemini quota"))
		assertTrue(shown.length < 160)
		assertFalse("aistudio.google.com" in shown)
	}
}

private fun pass(case: com.technolifestyle.yaad.evals.Case) =
	Graded(case, true, "Pass", "ok", 10)

private fun fail(case: com.technolifestyle.yaad.evals.Case) =
	Graded(case, false, "Missing: 1840", "no", 10)
