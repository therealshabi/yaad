package com.technolifestyle.yaad

import com.technolifestyle.yaad.evals.examCases
import com.technolifestyle.yaad.evals.examNotes
import com.technolifestyle.yaad.evals.grade
import com.technolifestyle.yaad.evals.takeAskExam
import com.technolifestyle.yaad.evals.takeExam
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun grounded(text: String, title: String) = NotesAnswer.Grounded(
	text, listOf(Citation(Source(1, examNotes.first { it.title == title }, ""), "x")),
)

private val bill = examCases[0]
private val netflix = examCases.first { "Netflix" in it.question }

class GraderTest {
	@Test
	fun commaStillPasses() =
		assertTrue(grade(bill, grounded("It is Rs 1,840.", "Electricity bill")).first)
	
	@Test
	fun wrongNoteFails() = assertFalse(grade(bill, grounded("Rs 1840", "Rent")).first)
	
	@Test
	fun refusingIsRightHere() = assertTrue(grade(netflix, NotesAnswer.NotInNotes("no")).first)
	
	@Test
	fun answeringTheUnanswerableFails() =
		assertFalse(grade(netflix, grounded("It's hunter2", "Rent")).first)
	
	@Test
	fun errorsNeverPass() = runTest {
		val r = takeExam(ask = { error("quota") }, cases = listOf(netflix), pauseMs = 0)
		assertFalse(r.single().passed)
	}

	@Test
	fun progressCountsEachQuestion() = runTest {
		val seen = mutableListOf<Pair<Int, Int>>()
		takeExam(
			ask = { NotesAnswer.NotInNotes("no") },
			cases = listOf(netflix, bill),
			pauseMs = 0,
			onProgress = { q, n -> seen += q to n },
		)
		assertEquals(listOf(1 to 2, 2 to 2), seen)
	}

	@Test
	fun failedKeepsCitationsMatchedNotesAndModel() = runTest {
		val rent = examNotes.first { it.title == "Rent" }
		val r = takeAskExam(
			ask = {
				AskRun(
					answer = grounded("Rs 1840", "Rent"),
					sourcesSent = 1,
					searchedAs = it,
					tokens = 0,
					ms = 0,
					sources = listOf(Source(1, rent, rent.text, cosine = 0.84f)),
					ragMatches = listOf(RagMatch("Rent", 0.84f, 3)),
				)
			},
			cases = listOf(bill),
			pauseMs = 0,
			offline = true,
		).single()
		assertFalse(r.passed)
		assertEquals("Rent", r.citations.single().source.note.title)
		assertEquals(listOf("Rent"), r.matchedNotes.map { it.title })
		assertEquals(0.84f, r.matchedNotes.single().cosine!!, 0.001f)
		assertEquals("0.84  Rent · 3 words", r.matchedNotes.single().withCosine())
		assertTrue(r.offline)
	}
}