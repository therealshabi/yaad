package com.technolifestyle.yaad.agent

import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.cosine
import com.technolifestyle.yaad.database.NoteDao

/** Answers to questions you've already asked, matched by meaning. Zero tokens on a hit. */
class AnswerCache(
	private val embed: suspend (String) -> FloatArray,
	private val threshold: Float = 0.92f,
	private val max: Int = 50,
) {
	private class Entry(val vector: FloatArray, val notesVersion: Long, val answer: NotesAnswer)
	
	private val entries = ArrayDeque<Entry>()
	var hits = 0; private set
	
	suspend fun get(question: String, notesVersion: Long): NotesAnswer? {
		val v = embed(question)
		val best = entries.filter { it.notesVersion == notesVersion }.maxByOrNull { cosine(v, it.vector) }
		return best?.takeIf { cosine(v, it.vector) >= threshold }?.answer?.also { hits++ }
	}
	
	suspend fun put(question: String, notesVersion: Long, answer: NotesAnswer) {
		if (answer !is NotesAnswer.Grounded) return // don't keep "not in your notes": a new note may answer it
		entries.addLast(Entry(embed(question), notesVersion, answer))
		if (entries.size > max) entries.removeFirst()
	}
}

/** Changes whenever a note is added, so old answers stop matching. */
suspend fun notesVersion(notes: NoteDao): Long =
	notes.list().let { all -> all.size * 1_000_003L + (all.maxOfOrNull { it.createdAt } ?: 0L) }