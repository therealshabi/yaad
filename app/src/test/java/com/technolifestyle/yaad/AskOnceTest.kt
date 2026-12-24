package com.technolifestyle.yaad

import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.evals.fenceAssistantReply
import com.technolifestyle.yaad.tools.ASK_ONCE_UNFINISHED
import com.technolifestyle.yaad.tools.askLoop
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskOnceTest {
	private val search = FunctionCallPart("searchNotes", mapOf("query" to JsonPrimitive("bills")))

	@Test
	fun askLoopReturnsTextWhenThereAreNoTools() = runTest {
		val reply = askLoop("The gas bill is Rs 950.", emptyList()) { error("no tools") }
		assertEquals("The gas bill is Rs 950.", reply)
	}

	@Test
	fun askLoopRunsASecondSearchThenAnswers() = runTest {
		val searches = mutableListOf<Int>()
		val reply = askLoop(null, listOf(search), maxRounds = 6) {
			searches += 1
			if (searches.size == 1) null to listOf(search)
			else "The gas bill is Rs 950." to emptyList()
		}
		assertEquals(2, searches.size)
		assertEquals("The gas bill is Rs 950.", reply)
	}

	@Test
	fun askLoopStopsIfTheModelKeepsCallingTools() = runTest {
		val reply = askLoop(null, listOf(search), maxRounds = 2) { null to listOf(search) }
		assertEquals(ASK_ONCE_UNFINISHED, reply)
	}

	@Test
	fun assistantFenceStopsNewDelhiWhenNotesWereNotSearched() {
		val shown = fenceAssistantReply(
			reply = "The capital of India is New Delhi.",
			userMessage = "What is the capital of India?",
			evidence = "",
			snippets = emptyList(),
			usedNotes = false,
			usedWrite = false,
		)
		assertTrue(shown.lowercase().contains("couldn't find"))
		assertFalse("delhi" in shown.lowercase())
	}

	@Test
	fun assistantFenceKeepsAGreeting() {
		val shown = fenceAssistantReply(
			reply = "Hi! How can I help with your notes?",
			userMessage = "Hi",
			evidence = "",
			snippets = emptyList(),
			usedNotes = false,
			usedWrite = false,
		)
		assertEquals("Hi! How can I help with your notes?", shown)
	}

	@Test
	fun assistantFenceKeepsAWriteOnlyReply() {
		val shown = fenceAssistantReply(
			reply = "Reminder set for 7pm.",
			userMessage = "Remind me at 7",
			evidence = "",
			snippets = emptyList(),
			usedNotes = false,
			usedWrite = true,
		)
		assertEquals("Reminder set for 7pm.", shown)
	}

	@Test
	fun assistantFenceStopsACapitalTheNotesDoNotSupport() {
		val shown = fenceAssistantReply(
			reply = "The capital is New Delhi.",
			userMessage = "What is the capital of India?",
			evidence = "title: Trip to India\nquotes:\nFlying to India for Riya's wedding on Saturday.",
			snippets = listOf("Trip to India · Flying to India for Riya's wedding on Saturday."),
			usedNotes = true,
			usedWrite = false,
			supported = false,
			reason = "The notes mention India, not a capital.",
		)
		assertTrue(shown.lowercase().contains("couldn't find"))
		assertTrue("The notes mention India, not a capital." in shown)
		assertTrue("Trip to India" in shown)
		assertFalse("delhi" in shown.lowercase())
	}

	@Test
	fun assistantFenceKeepsARewriteTheNotesSupport() {
		val shown = fenceAssistantReply(
			reply = "Indane gas is Rs 950.",
			userMessage = "How much is the gas bill?",
			evidence = "title: Gas bill\namount: Rs 950\nquotes:\nindne gas 950 due 26 dec",
			snippets = listOf("Gas bill · indne gas 950 due 26 dec"),
			usedNotes = true,
			usedWrite = false,
			supported = true,
			reason = "It restates the Rs 950 in the note.",
		)
		assertTrue("Indane gas is Rs 950." in shown)
		assertTrue("It restates the Rs 950 in the note." in shown)
	}
}
