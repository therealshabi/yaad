package com.technolifestyle.yaad

import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.tools.ASK_ONCE_UNFINISHED
import com.technolifestyle.yaad.tools.askLoop
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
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
}
