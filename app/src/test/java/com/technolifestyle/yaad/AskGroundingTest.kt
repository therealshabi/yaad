package com.technolifestyle.yaad

import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.evals.SUPPORT_PROBLEM
import com.technolifestyle.yaad.evals.applySupportCheck
import com.technolifestyle.yaad.evals.fillInPlaces
import com.technolifestyle.yaad.evals.shouldAnswerFromSources
import com.technolifestyle.yaad.evals.supportEvidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskGroundingTest {
	private val invite = Source(
		number = 1,
		note = Note(
			kind = "invite",
			title = "Riya wedding invite",
			text = """
				You are invited to the wedding of Riya and Kabir.
				Venue: The Grand, banquet hall B, on 28 Dec, 7pm onwards.
			""".trimIndent(),
			date = "2026-12-28",
			amount = null,
			todos = "RSVP to Priya",
			photoPath = null,
		),
		text = """
			You are invited to the wedding of Riya and Kabir.
			Venue: The Grand, banquet hall B, on 28 Dec, 7pm onwards.
		""".trimIndent(),
	)

	@Test
	fun supportEvidenceIncludesTheCitedNoteSoKabirCounts() {
		val evidence = supportEvidence(listOf(Citation(invite, "Venue: The Grand, banquet hall B")))
		assertTrue(evidence.contains("Riya wedding invite"))
		assertTrue("Kabir" in evidence)
		assertTrue("The Grand" in evidence)
	}

	@Test
	fun supportKeepsRiyaVenueWhenTheJudgeIgnoresTheTitle() {
		val parsed = NotesAnswer.Grounded(
			"Riya's wedding is at The Grand, banquet hall B.",
			listOf(Citation(invite, "Venue: The Grand, banquet hall B")),
		)
		val (kept, problems) = applySupportCheck(
			parsed,
			supported = false,
			reason = "The evidence does not mention whose wedding it is.",
			evidence = supportEvidence(parsed.citations),
		)
		assertTrue(kept is NotesAnswer.Grounded)
		assertTrue(problems.isEmpty())
		assertEquals("Riya's wedding is at The Grand, banquet hall B.", (kept as NotesAnswer.Grounded).text)
	}

	@Test
	fun supportKeepsKabirWhenTheNoteNamesHim() {
		val parsed = NotesAnswer.Grounded(
			"Kabir's wedding is at The Grand, banquet hall B.",
			listOf(Citation(invite, "Venue: The Grand, banquet hall B")),
		)
		val (kept, problems) = applySupportCheck(
			parsed,
			supported = false,
			reason = "The notes don't answer this.",
			evidence = supportEvidence(parsed.citations),
		)
		assertTrue(kept is NotesAnswer.Grounded)
		assertTrue(problems.isEmpty())
	}

	@Test
	fun supportStillStopsACapitalGuess() {
		val trip = Source(
			number = 1,
			note = Note(
				kind = "other",
				title = "Trip to India",
				text = "Flying to India for Riya's wedding on Saturday.",
				date = null,
				amount = null,
				todos = "",
				photoPath = null,
			),
			text = "Flying to India for Riya's wedding on Saturday.",
		)
		val parsed = NotesAnswer.Grounded(
			"The capital is Delhi.",
			listOf(Citation(trip, "India")),
		)
		val (stopped, problems) = applySupportCheck(
			parsed,
			supported = false,
			reason = "The notes mention India, not a capital.",
			evidence = supportEvidence(parsed.citations),
		)
		assertTrue(stopped is NotesAnswer.NotInNotes)
		assertTrue(SUPPORT_PROBLEM in problems)
		assertFalse("delhi" in (stopped as NotesAnswer.NotInNotes).why.lowercase())
	}

	@Test
	fun completeQuestionsAreNotFollowUps() {
		assertFalse(looksLikeFollowUp("where is Riya's wedding?"))
		assertFalse(looksLikeFollowUp("Where is Kabir's wedding?"))
		assertFalse(looksLikeFollowUp("What all items have I given for dryclean?"))
		assertFalse(looksLikeFollowUp("What's the total number of bills that I need to pay?"))
	}

	@Test
	fun shortOrPronounQuestionsAreFollowUps() {
		assertTrue(looksLikeFollowUp("Where is it?"))
		assertTrue(looksLikeFollowUp("How much?"))
		assertTrue(looksLikeFollowUp("And the venue?"))
	}

	@Test
	fun delhiGuessOnKabirsWeddingShouldStillUseTheInvite() {
		assertTrue(shouldAnswerFromSources("Is Kabir's wedding in Delhi?", listOf(invite)))
		assertFalse(shouldAnswerFromSources("Where is Kabir's wedding?", listOf(invite)))
		assertFalse(shouldAnswerFromSources("What is the capital of India?", listOf(invite)))
		assertFalse(shouldAnswerFromSources("What is my Netflix password?", listOf(invite)))
	}

	@Test
	fun whereAnswerPicksUpDelhiFromALaterLine() {
		val hall = invite.copy(text = "Venue: The Grand, banquet hall B.")
		val city = invite.copy(number = 2, text = "Delhi, India.")
		val parsed = NotesAnswer.Grounded(
			"Riya's wedding is at The Grand, banquet hall B.",
			listOf(Citation(hall, "The Grand, banquet hall B")),
		)
		val filled = fillInPlaces(parsed, listOf(hall, city), "Where is Riya's wedding?")
		assertTrue(filled is NotesAnswer.Grounded)
		val text = (filled as NotesAnswer.Grounded).text
		assertTrue("Grand" in text)
		assertTrue("Delhi" in text)
		assertTrue("India" in text)
		assertEquals(1, text.split("The Grand").size - 1)
	}

	@Test
	fun allChunksOfAMatchedNoteIncludeALaterCityLine() {
		val pieces = (1..10).map { i ->
			when (i) {
				2 -> "Venue: The Grand, banquet hall B."
				10 -> "Delhi, India."
				else -> "line $i"
			}
		}
		val sent = chunksForNote(pieces, "Venue: The Grand, banquet hall B.")
		assertEquals(10, sent.size)
		assertTrue(sent.any { "The Grand" in it })
		assertTrue(sent.any { "Delhi" in it })
	}

	@Test
	fun drycleanMatchesADryCleanNote() {
		val overlap = wordOverlap(
			queryTerms("What all items have I given for dryclean?"),
			"Dry cleaning: two shirts, one coat, and black trousers.",
		)
		assertTrue(overlap.count >= 1)
		assertTrue(overlap.longest >= 6)
		assertTrue(ragUseful(cosine = 0.50f, words = overlap.count, longest = overlap.longest))
	}
}
