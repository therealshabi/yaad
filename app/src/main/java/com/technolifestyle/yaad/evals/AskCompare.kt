package com.technolifestyle.yaad.evals

import com.technolifestyle.yaad.AskScope
import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.runAsk
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

data class AskProbe(
	val question: String,
	val answerable: Boolean,
	val mustContain: List<String> = emptyList(),
)

/** Same 10 questions used in the Day 18 eval. */
val askEvalQuestions = listOf(
	AskProbe("What should I bring to the appointment with Dr Mehta?", true, listOf("insurance", "x-ray")),
	AskProbe("Who booked the Uclean receipt?", true, listOf("uclean044")),
	AskProbe("What time should I reach the airport for the Goa flight?", true, listOf("5:30")),
	AskProbe("Which medicine should I buy for Mom, and how many strips?", true, listOf("amlodipine", "two")),
	AskProbe("Where do the Diwali gifts go, and by when?", true, listOf("sharma", "saturday")),
	AskProbe("What is Dr Mehta's phone number?", false),
	AskProbe("What UPI ID should I use for the school fees?", false),
	AskProbe("How much did Ramesh charge for the last visit?", false),
	AskProbe("Which adapter brand should I buy for the Wi-Fi router?", false),
	AskProbe("What is Priya's email for the wedding RSVP?", false),
)

fun scoreAsk(probe: AskProbe, answer: NotesAnswer): Boolean = when {
	!probe.answerable -> answer is NotesAnswer.NotInNotes
	answer !is NotesAnswer.Grounded -> false
	else -> probe.mustContain.all { needle ->
		answer.text.contains(needle, ignoreCase = true) ||
			answer.citations.any { it.quote.contains(needle, ignoreCase = true) }
	}
}

data class AskModeScore(
	val name: String,
	val right: Int,
	val total: Int,
	val tokens: Int,
	val ms: Long,
	val misses: List<String> = emptyList(),
)

data class AskCompareResult(
	val rag: AskModeScore,
	val everything: AskModeScore,
	val offlineFollowed: Int? = null,
	val offlineTotal: Int? = null,
)

suspend fun compareRagVsAll(
	offlineToo: Boolean = false,
	onProgress: (String) -> Unit = {},
): AskCompareResult {
	Yaad.index.catchUp()
	val rag = scoreMode("RAG", AskScope.Rag, offline = false, onProgress)
	delay(4_500.milliseconds)
	val everything = scoreMode("All notes", AskScope.AllNotes, offline = false, onProgress)
	var followed: Int? = null
	if (offlineToo) {
		onProgress("Asking Gemma on this phone…")
		var ok = 0
		askEvalQuestions.forEachIndexed { i, probe ->
			onProgress("Gemma ${i + 1} of ${askEvalQuestions.size}")
			val run = runAsk(probe.question, scope = AskScope.Rag, offline = true)
			if (run.followedRules == true) ok++
		}
		
		followed = ok
	}
	return AskCompareResult(
		rag = rag,
		everything = everything,
		offlineFollowed = followed,
		offlineTotal = if (offlineToo) askEvalQuestions.size else null,
	)
}

private suspend fun scoreMode(
	name: String,
	scope: AskScope,
	offline: Boolean,
	onProgress: (String) -> Unit,
): AskModeScore {
	var right = 0
	var tokens = 0
	var ms = 0L
	val misses = mutableListOf<String>()
	askEvalQuestions.forEachIndexed { i, probe ->
		onProgress("$name ${i + 1} of ${askEvalQuestions.size}")
		if (i > 0 && !offline) delay(4_500)
		val run = runAsk(probe.question, scope = scope, offline = offline)
		tokens += run.tokens ?: 0
		ms += run.ms
		if (scoreAsk(probe, run.answer)) right++ else misses += probe.question
	}
	return AskModeScore(name, right, askEvalQuestions.size, tokens, ms, misses)
}
