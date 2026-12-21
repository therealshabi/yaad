package com.technolifestyle.yaad.appfunctions

import androidx.appfunctions.AppFunctionSerializable

/** One matching piece of a saved note. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class NoteSnippet(
	/** Title of the note this snippet came from. */
	val title: String,
	/** Date written on the note, or empty if the note has none. */
	val date: String,
	/** Matching text from the note. */
	val text: String,
)

/** Search results from the user's saved notes. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class NoteSearchResult(
	/** Matching note snippets, at most 5. Empty when nothing is close. */
	val results: List<NoteSnippet>,
	/** Present when no notes matched the query. */
	val message: String?,
)
