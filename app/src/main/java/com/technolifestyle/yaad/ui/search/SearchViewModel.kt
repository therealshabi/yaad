package com.technolifestyle.yaad.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.technolifestyle.yaad.NoteIndex
import com.technolifestyle.yaad.SearchFilter
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.indexSoon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchMode { Words, Meaning, Both }

data class SearchResult(
	val note: Note,
	val hit: NoteIndex.Hit,
)

data class SearchUiState(
	val query: String = "",
	val mode: SearchMode = SearchMode.Both,
	val thisWeek: Boolean = false,
	val billsOnly: Boolean = false,
	val results: List<SearchResult> = emptyList(),
	val searching: Boolean = false,
	val hasSearched: Boolean = false,
	val indexing: Boolean = false,
	val error: String? = null,
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
	private val _ui = MutableStateFlow(SearchUiState())
	val ui: StateFlow<SearchUiState> = _ui.asStateFlow()

	private var searchJob: Job? = null

	init {
		Yaad.init(application)
		indexSoon(application)
		viewModelScope.launch {
			WorkManager.getInstance(application)
				.getWorkInfosForUniqueWorkFlow("index")
				.collect { infos ->
					val busy = infos.any {
						it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
					}
					_ui.update { it.copy(indexing = busy) }
				}
		}
	}

	fun onQueryChange(value: String) {
		_ui.update { it.copy(query = value, error = null) }
		scheduleSearch()
	}

	fun onModeChange(mode: SearchMode) {
		_ui.update { it.copy(mode = mode, error = null) }
		scheduleSearch()
	}

	fun onThisWeekChange(enabled: Boolean) {
		_ui.update { it.copy(thisWeek = enabled, error = null) }
		scheduleSearch()
	}

	fun onBillsOnlyChange(enabled: Boolean) {
		_ui.update { it.copy(billsOnly = enabled, error = null) }
		scheduleSearch()
	}

	private fun scheduleSearch() {
		searchJob?.cancel()
		val query = _ui.value.query.trim()
		if (query.isEmpty()) {
			_ui.update { it.copy(results = emptyList(), searching = false, hasSearched = false) }
			return
		}
		searchJob = viewModelScope.launch {
			delay(300)
			val s = _ui.value
			runSearch(query, s.mode, SearchFilter(thisWeek = s.thisWeek, billsOnly = s.billsOnly))
		}
	}

	private suspend fun runSearch(query: String, mode: SearchMode, filter: SearchFilter) {
		_ui.update { it.copy(searching = true, error = null) }
		try {
			val hits = when (mode) {
				SearchMode.Words -> Yaad.index.byWords(query, k = 20, filter = filter)
				SearchMode.Meaning -> Yaad.index.byMeaning(query, k = 20, filter = filter)
				SearchMode.Both -> Yaad.index.search(query, k = 20, filter = filter)
			}.bestPerNote()
			val results = hits.mapNotNull { hit ->
				Yaad.notes.byId(hit.noteId)?.let { note -> SearchResult(note, hit) }
			}
			_ui.update {
				it.copy(
					results = results,
					searching = false,
					hasSearched = true,
				)
			}
		} catch (e: Exception) {
			_ui.update {
				it.copy(
					searching = false,
					hasSearched = true,
					results = emptyList(),
					error = e.message ?: "Search failed.",
				)
			}
		}
	}
}

/** Keep the first (best) hit for each note. */
private fun List<NoteIndex.Hit>.bestPerNote(): List<NoteIndex.Hit> {
	val seen = LinkedHashSet<Long>()
	return filter { seen.add(it.noteId) }
}
