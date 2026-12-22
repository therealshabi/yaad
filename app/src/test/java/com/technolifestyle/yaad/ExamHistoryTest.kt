package com.technolifestyle.yaad

import com.technolifestyle.yaad.evals.ExamHistory
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.examCases
import com.technolifestyle.yaad.evals.regressions
import com.technolifestyle.yaad.evals.reportCard
import org.junit.Assert.assertEquals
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
}

private fun pass(case: com.technolifestyle.yaad.evals.Case) =
	Graded(case, true, "Pass", "ok", 10)

private fun fail(case: com.technolifestyle.yaad.evals.Case) =
	Graded(case, false, "Missing: 1840", "no", 10)
