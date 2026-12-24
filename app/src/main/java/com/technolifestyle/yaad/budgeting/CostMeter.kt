package com.technolifestyle.yaad.budgeting

import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerateContentResponse
import java.time.LocalDate

class OverBudget : Exception("You've used today's AI budget. It resets tomorrow.")

class CostMeter(
	val dailyLimitUsd: Double = 0.02, // about ₹1.70 a day for one user
	private val today: () -> String = { LocalDate.now().toString() },
) {
	private val calls = mutableListOf<Pair<String, CallCost>>()
	
	fun record(cost: CallCost) = synchronized(calls) { calls += today() to cost }
	
	fun spentToday(): Double =
		synchronized(calls) { calls.filter { it.first == today() }.sumOf { it.second.usd } }
	
	fun check() {
		if (spentToday() >= dailyLimitUsd) throw OverBudget()
	}
	
	/** Which feature costs the most. Usually not the one you expect. */
	fun byFeature(): Map<String, Double> = synchronized(calls) {
		calls.groupBy({ it.second.feature }, { it.second.usd }).mapValues { it.value.sum() }
	}

	fun callsToday(): List<CallCost> = synchronized(calls) {
		calls.filter { it.first == today() }.map { it.second }
	}

	/** Newest first. */
	fun lastCalls(n: Int = 20): List<CallCost> = synchronized(calls) {
		calls.map { it.second }.takeLast(n).reversed()
	}
	
	/** How much of the input came from the cache. */
	fun cacheRate(): Double = synchronized(calls) {
		val input = calls.sumOf { it.second.input }
		if (input == 0) 0.0 else calls.sumOf { it.second.cached }.toDouble() / input
	}
}

suspend fun GenerativeModel.metered(
	feature: String, model: String, meter: CostMeter, prompt: String
): GenerateContentResponse {
	meter.check() // stop before the call, not after
	val reply = generateContent(prompt)
	reply.usageMetadata?.let { meter.record(it.cost(feature, model)) }
	return reply
}