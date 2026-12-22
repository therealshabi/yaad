package com.technolifestyle.yaad.evals

import com.technolifestyle.yaad.Citation
import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.RagMatch
import java.util.Locale

data class MatchedNote(val title: String, val cosine: Float? = null, val words: Int = 0) {
	fun withCosine(): String {
		val score = cosine?.let { String.format(Locale.US, "%.2f", it) } ?: "—"
		val wordBit = if (words > 0) " · $words words" else ""
		return "$score  $title$wordBit"
	}
}

fun String.withCosine(cosine: Float?): String {
	val score = cosine?.let { String.format(Locale.US, " %.2f", it) }.orEmpty()
	return this + score
}

fun RagMatch.toMatchedNote() = MatchedNote(title = title, cosine = cosine, words = words)

data class Graded(
	val case: Case,
	val passed: Boolean,
	val why: String,
	val reply: String,
	val ms: Long,
	val answered: Boolean = false,
	val citations: List<Citation> = emptyList(),
	val matchedNotes: List<MatchedNote> = emptyList(),
	val offline: Boolean = false,
	val tokens: Int? = null,
)

private fun String.normal() = lowercase().replace(",", "").replace(Regex("\\s+"), " ")

fun grade(case: Case, answer: NotesAnswer): Pair<Boolean, String> = when (answer) {
	is NotesAnswer.NotInNotes ->
		if (case.kind == Kind.NOT_IN_NOTES) true to "Said it's not in the notes"
		else false to "Said it's not in the notes, but it is"
	
	is NotesAnswer.Grounded -> {
		val text = answer.text.normal()
		val missing = case.mustSay.filter { word -> word.split("|").none { it.normal() in text } }
		val cited = case.cite == null || answer.citations.any { it.source.note.title == case.cite }
		when {
			case.kind == Kind.NOT_IN_NOTES -> false to "Answered, but the notes don't say"
			missing.isNotEmpty() -> false to "Missing: ${missing.joinToString()}"
			!cited -> false to "Didn't quote ${case.cite}"
			else -> true to "Pass"
		}
	}
}