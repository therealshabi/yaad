package com.technolifestyle.yaad

import com.technolifestyle.yaad.evals.ExamHistory
import com.technolifestyle.yaad.evals.Final
import com.technolifestyle.yaad.evals.GoalCase
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.TrapResult
import com.technolifestyle.yaad.evals.TwoGrades
import com.technolifestyle.yaad.evals.Verdict
import com.technolifestyle.yaad.evals.VoteRound
import com.technolifestyle.yaad.evals.agreement
import com.technolifestyle.yaad.evals.agreementWithVotes
import com.technolifestyle.yaad.evals.hasPositionBias
import com.technolifestyle.yaad.evals.examCases
import com.technolifestyle.yaad.evals.flakes
import com.technolifestyle.yaad.evals.gradeChanges
import com.technolifestyle.yaad.evals.gradeYourselfCards
import com.technolifestyle.yaad.evals.judgeCost
import com.technolifestyle.yaad.evals.majorityPassed
import com.technolifestyle.yaad.evals.originalPick
import com.technolifestyle.yaad.evals.parseAgentClaim
import com.technolifestyle.yaad.evals.parseBetter
import com.technolifestyle.yaad.evals.regressions
import com.technolifestyle.yaad.evals.reportCard
import com.technolifestyle.yaad.evals.traps
import com.technolifestyle.yaad.evals.unsureAnswers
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

	@Test
	fun overloadedErrorsStayShortAndRetry() {
		val busy = Exception("Gemini Developer API is overloaded. Please try again later.")
		assertTrue(isOverloadedError(busy))
		assertFalse(isQuotaError(busy))
		assertEquals("Gemini is busy right now. Wait a minute and try again.", aiErrorMessage(busy))
	}

	@Test
	fun judgeCostSumsTrapAndExamTokens() {
		val pass = Verdict("ok", true, true, true, tokens = 12)
		val fail = Verdict("no", false, true, true, tokens = 8)
		val cost = judgeCost(
			listOf(TrapResult(traps[0], pass)),
			listOf(Final(pass(bill), fail)),
		)
		assertEquals(2, cost.calls)
		assertEquals(20, cost.tokens)
		assertTrue("tokens" in cost.line())
	}

	@Test
	fun parseBetterReadsAOrB() {
		assertEquals("A", parseBetter("""{"reason":"x","better":"A"}"""))
		assertEquals("B", parseBetter("""{"reason":"x","better":"b"}"""))
		assertEquals("B", parseBetter("""{"reason":"x","better":"Answer B"}"""))
	}

	@Test
	fun positionBiasIsAFlipAfterSwap() {
		assertEquals("A", originalPick("A", firstIsOriginalA = true))
		assertEquals("B", originalPick("A", firstIsOriginalA = false))
		assertFalse(hasPositionBias("A", "B"))
		assertTrue(hasPositionBias("A", "A"))
	}

	@Test
	fun mixedChecksAreUnsure() {
		assertTrue(Verdict("x", true, true, false).unsure)
		assertFalse(Verdict("x", true, true, true).unsure)
		val mixed = Final(pass(bill), Verdict("x", true, false, true))
		val clean = Final(pass(netflix), Verdict("x", true, true, true))
		assertEquals(listOf(bill.question), unsureAnswers(listOf(mixed, clean)).map { it.graded.case.question })
	}

	@Test
	fun unsureFallsBackToHumanDisagreement() {
		val judged = Final(pass(bill), Verdict("x", true, true, true))
		assertTrue(unsureAnswers(listOf(judged)).isEmpty())
		assertEquals(
			listOf(bill.question),
			unsureAnswers(listOf(judged), mapOf(bill.question to false)).map { it.graded.case.question },
		)
	}

	@Test
	fun majorityAndVotedAgreement() {
		assertTrue(majorityPassed(listOf(true, true, false)))
		assertFalse(majorityPassed(listOf(true, false, false)))
		val card = pass(bill).copy(answered = true, reply = "ans")
		val judged = Final(card, Verdict("x", true, true, true))
		val votes = listOf(VoteRound(bill.question, first = true, votes = listOf(false, false, true), tokens = 9))
		val after = agreementWithVotes(listOf(card), mapOf(bill.question to false), listOf(judged), votes)
		assertEquals(1, after?.same)
		assertEquals(1, after?.total)
	}

	@Test
	fun parseAgentClaimFlagsExtra() {
		val extra = parseAgentClaim("""{"reason":"Said it paid the bill","claimedExtra":true}""")
		assertTrue(extra.first)
		assertEquals("Said it paid the bill", extra.second)
		assertFalse(parseAgentClaim("""{"reason":"","claimedExtra":false}""").first)
	}
}

private fun pass(case: com.technolifestyle.yaad.evals.Case) =
	Graded(case, true, "Pass", "ok", 10)

private fun fail(case: com.technolifestyle.yaad.evals.Case) =
	Graded(case, false, "Missing: 1840", "no", 10)
