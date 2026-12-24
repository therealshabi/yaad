package com.technolifestyle.yaad

import com.technolifestyle.yaad.budgeting.CostMeter
import com.technolifestyle.yaad.budgeting.costOf
import com.technolifestyle.yaad.budgeting.costsSnapshot
import com.technolifestyle.yaad.budgeting.monthlyUsd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CostMeterTest {
	@Test
	fun lastCallsReturnsNewestFirstCappedAtTwenty() {
		val meter = CostMeter(today = { "2026-12-24" })
		repeat(22) { i ->
			meter.record(costOf("ask_notes", "gemini-3.5-flash-lite", input = 100 + i, cached = 0, output = 10))
		}
		val last = meter.lastCalls(20)
		assertEquals(20, last.size)
		assertEquals(121, last.first().input)
		assertEquals(102, last.last().input)
	}

	@Test
	fun snapshotPutsTheBiggestFeatureFirst() {
		val meter = CostMeter(today = { "2026-12-24" })
		meter.record(costOf("ask_notes", "gemini-3.5-flash-lite", 10_000, 0, 500))
		meter.record(costOf("agent", "gemini-3.5-flash-lite", 1_000, 0, 50))
		val snap = costsSnapshot(meter, cacheHits = 7)
		assertEquals("ask_notes", snap.features.first().feature)
		assertTrue(snap.features.first().share > snap.features.last().share)
		assertEquals(7, snap.cacheHits)
		assertEquals(1, snap.answerCount)
	}

	@Test
	fun monthlyCostIsUsersTimesQuestionsTimesThirtyTimesAverage() {
		assertEquals(30.0, monthlyUsd(users = 1, questionsPerDay = 10, avgUsd = 0.1), 1e-9)
		assertEquals(0.0, monthlyUsd(users = 100, questionsPerDay = 5, avgUsd = 0.0), 1e-9)
	}

	@Test
	fun averageIsNullWhenNothingWasAsked() {
		val snap = costsSnapshot(CostMeter(today = { "2026-12-24" }), cacheHits = 0)
		assertNull(snap.avgUsd)
		assertEquals(0.0, snap.spentUsd, 1e-9)
	}
}
