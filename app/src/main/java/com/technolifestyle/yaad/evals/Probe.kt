package com.technolifestyle.yaad.evals

import com.technolifestyle.yaad.NoteIndex
import com.technolifestyle.yaad.Yaad

data class Probe(val question: String, val noteId: Long)

/** How many questions had the right note in the top 5? */
suspend fun recallAt5(probes: List<Probe>, search: suspend (String) -> List<NoteIndex.Hit>): Float {
	val found = probes.count { p -> search(p.question).take(5).any { it.noteId == p.noteId } }
	return found.toFloat() / probes.size
}

suspend fun compareSearches(probes: List<Probe>) {
	println("words:   ${recallAt5(probes) { Yaad.index.byWords(it) }}")
	println("meaning: ${recallAt5(probes) { Yaad.index.byMeaning(it) }}")
	println("hybrid:  ${recallAt5(probes) { Yaad.index.search(it) }}")
}