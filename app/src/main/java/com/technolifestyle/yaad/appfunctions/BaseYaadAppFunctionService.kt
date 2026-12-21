package com.technolifestyle.yaad.appfunctions

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.AppFunctionDeclaration
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.gather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@RequiresApi(Build.VERSION_CODES.BAKLAVA)
@AppFunctionServiceEntryPoint(
	serviceName = "YaadAppFunctionService",
	appFunctionXmlFileName = "yaad_app_function_service",
)
abstract class BaseYaadAppFunctionService : AppFunctionService() {
	/**
	 * Search the user's saved Yaad notes by meaning.
	 * Use this for questions about bills, invites, dates, plans,
	 * or anything the user may have saved. Returns up to 5
	 * matching pieces, each with title, date, and text.
	 * Does not change notes.
	 *
	 * @param query What to look for, for example
	 * "electricity bill due date".
	 * @return Matching note snippets. If nothing is close,
	 * the result says that no notes matched.
	 */
	@AppFunctionDeclaration(isDescribedByKDoc = true)
	suspend fun searchNotes(query: String): NoteSearchResult = withContext(Dispatchers.IO) {
		val trimmed = query.trim()
		if (trimmed.isEmpty()) {
			throw AppFunctionInvalidArgumentException("query must not be blank.")
		}

		Yaad.index.catchUp()
		val sources = gather(trimmed)
		NoteSearchResult(
			results = sources.map { source ->
				NoteSnippet(
					title = source.note.title,
					date = source.note.date.orEmpty(),
					text = source.text,
				)
			},
			message = if (sources.isEmpty()) "No matching notes." else null,
		)
	}
}
