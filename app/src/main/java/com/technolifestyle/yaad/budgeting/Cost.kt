package com.technolifestyle.yaad.budgeting

import com.google.firebase.ai.type.UsageMetadata

/** US dollars for one million tokens. Copy today's numbers from the pricing page: they change. */
data class Price(val input: Double, val cachedInput: Double, val output: Double)

val prices = mapOf(
	"gemini-3.5-flash-lite" to Price(input = 0.30, cachedInput = 0.03, output = 2.50),
)

data class CallCost(val feature: String, val model: String, val input: Int, val cached: Int, val output: Int, val usd: Double)

fun costOf(feature: String, model: String, input: Int, cached: Int, output: Int): CallCost {
	val p = prices[model] ?: error("Add a price for $model")
	val usd = ((input - cached) * p.input + cached * p.cachedInput + output * p.output) / 1_000_000
	return CallCost(feature, model, input, cached, output, usd)
}

/** Thinking tokens are billed as output, so count them. */
fun UsageMetadata.cost(feature: String, model: String) =
	costOf(feature, model, promptTokenCount, cachedContentTokenCount, (candidatesTokenCount ?: 0) + thoughtsTokenCount)