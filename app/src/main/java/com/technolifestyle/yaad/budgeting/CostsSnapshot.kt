package com.technolifestyle.yaad.budgeting

data class FeatureShare(val feature: String, val usd: Double, val share: Float)

data class CostsSnapshot(
	val spentUsd: Double,
	val limitUsd: Double,
	val features: List<FeatureShare>,
	val cacheRate: Double,
	val cacheHits: Int,
	val avgUsd: Double?,
	val answerCount: Int,
	val calls: List<CallCost>,
)

fun costsSnapshot(meter: CostMeter, cacheHits: Int, last: Int = 20): CostsSnapshot {
	val spent = meter.spentToday()
	val today = meter.callsToday()
	val features = today.groupBy { it.feature }
		.mapValues { (_, rows) -> rows.sumOf { it.usd } }
		.entries
		.sortedByDescending { it.value }
		.map { (feature, usd) ->
			FeatureShare(feature, usd, if (spent <= 0.0) 0f else (usd / spent).toFloat())
		}
	val answers = today.filter { it.feature == "ask_notes" }
	val avg = when {
		answers.isNotEmpty() -> answers.sumOf { it.usd } / answers.size
		today.isNotEmpty() -> spent / today.size
		else -> null
	}
	return CostsSnapshot(
		spentUsd = spent,
		limitUsd = meter.dailyLimitUsd,
		features = features,
		cacheRate = meter.cacheRate(),
		cacheHits = cacheHits,
		avgUsd = avg,
		answerCount = answers.size,
		calls = meter.lastCalls(last),
	)
}

fun monthlyUsd(users: Int, questionsPerDay: Int, avgUsd: Double): Double =
	users * questionsPerDay * 30.0 * avgUsd

fun featureLabel(feature: String): String = when (feature) {
	"ask_notes" -> "Ask"
	"ask_notes_support" -> "Support check"
	"agent" -> "Agent"
	else -> feature.replace('_', ' ')
}
