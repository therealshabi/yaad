package com.technolifestyle.yaad.ui.snap

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.DUPLICATE_NOTE_LIMIT
import com.technolifestyle.yaad.EngineCompareResult
import com.technolifestyle.yaad.PhotoResult
import com.technolifestyle.yaad.SizeResult
import com.technolifestyle.yaad.autoTag
import com.technolifestyle.yaad.compareEngines
import com.technolifestyle.yaad.compareSizes
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.indexSoon
import com.technolifestyle.yaad.mapSentences
import com.technolifestyle.yaad.openEmbedder
import com.technolifestyle.yaad.openNotesDb
import com.technolifestyle.yaad.readPhoto
import com.technolifestyle.yaad.readPhotos
import com.technolifestyle.yaad.scoreMap
import com.technolifestyle.yaad.similarNotes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface UiState {
	data object Home : UiState
	data object Snap : UiState
	data object Reading : UiState
	data object Comparing : UiState
	data object ComparingEngines : UiState
	data object MeaningLab : UiState
	data object SimilarityMap : UiState
	data class Search(
		val query: String = "",
		val fromAsk: Boolean = false,
	) : UiState
	data object SearchTest : UiState
	data object Exam : UiState
	data object Attack : UiState
	data object Costs : UiState
	data object Ask : UiState
	data object Assistant : UiState
	data class Tasks(val fromAssistant: Boolean = false) : UiState
	data object Goals : UiState
	data object Talk : UiState
	data class Memory(val fromGoals: Boolean = false) : UiState
	data class Review(
		val note: Note,
		val unsure: List<String>,
		val similar: List<Pair<Note, Float>> = emptyList(),
		val similarLoading: Boolean = false,
		val tagging: Boolean = false,
		val modelMissing: Boolean = false,
		val duplicateOffer: Pair<Note, Float>? = null,
		val highlightQuote: String? = null,
	) : UiState

	data class SizeReport(val results: List<SizeResult>) : UiState
	data class EngineReport(val results: List<EngineCompareResult>) : UiState
	data object Unreadable : UiState
	data class Error(val reason: String) : UiState
}

private val Note.isNew: Boolean get() = id == 0L

class SnapViewModel(application: Application) : AndroidViewModel(application) {
	private val dao = openNotesDb(application).notes()

	val notes: StateFlow<List<Note>> = dao.all()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	private val _uiState = MutableStateFlow<UiState>(UiState.Home)
	val uiState: StateFlow<UiState> = _uiState.asStateFlow()

	private val _mapScores = MutableStateFlow<List<List<Float>>?>(null)
	val mapScores: StateFlow<List<List<Float>>?> = _mapScores.asStateFlow()

	private val _mapLoading = MutableStateFlow(false)
	val mapLoading: StateFlow<Boolean> = _mapLoading.asStateFlow()

	private val _mapError = MutableStateFlow<String?>(null)
	val mapError: StateFlow<String?> = _mapError.asStateFlow()

	private var afterReview: UiState = UiState.Snap

	fun openSnap() {
		_uiState.value = UiState.Snap
	}

	fun openMeaningLab() {
		_uiState.value = UiState.MeaningLab
	}

	fun openSimilarityMap() {
		_uiState.value = UiState.SimilarityMap
		loadSimilarityMap()
	}

	fun openSearch(query: String = "", fromAsk: Boolean = false) {
		_uiState.value = UiState.Search(query = query, fromAsk = fromAsk)
	}

	fun openSearchTest() {
		_uiState.value = UiState.SearchTest
	}

	fun openExam() {
		_uiState.value = UiState.Exam
	}

	fun openAttack() {
		_uiState.value = UiState.Attack
	}

	fun openCosts() {
		_uiState.value = UiState.Costs
	}

	fun openAsk() {
		_uiState.value = UiState.Ask
	}

	fun openAssistant() {
		_uiState.value = UiState.Assistant
	}

	fun openTasks(fromAssistant: Boolean = false) {
		_uiState.value = UiState.Tasks(fromAssistant = fromAssistant)
	}

	fun openGoals() {
		_uiState.value = UiState.Goals
	}

	fun openTalk() {
		_uiState.value = UiState.Talk
	}

	fun openMemory(fromGoals: Boolean = false) {
		_uiState.value = UiState.Memory(fromGoals = fromGoals)
	}

	fun goHome() {
		_uiState.value = UiState.Home
	}

	/** @return true if back was consumed (do not finish activity). */
	fun onBack(): Boolean = when (val state = _uiState.value) {
		UiState.Home -> false
		UiState.Snap, UiState.MeaningLab, UiState.SimilarityMap, UiState.Ask, UiState.Assistant,
		UiState.Goals, UiState.Talk, UiState.Exam, UiState.Attack, UiState.Costs -> {
			_uiState.value = UiState.Home
			true
		}

		is UiState.Tasks -> {
			_uiState.value = if (state.fromAssistant) UiState.Assistant else UiState.Home
			true
		}

		is UiState.Memory -> {
			_uiState.value = if (state.fromGoals) UiState.Goals else UiState.Home
			true
		}

		is UiState.Search -> {
			_uiState.value = if (state.fromAsk) UiState.Ask else UiState.Home
			true
		}

		UiState.SearchTest -> {
			_uiState.value = UiState.Search()
			true
		}

		is UiState.Review,
		is UiState.SizeReport,
		is UiState.EngineReport,
		UiState.Unreadable,
		is UiState.Error,
		UiState.Reading,
		UiState.Comparing,
		UiState.ComparingEngines,
		-> {
			if (state is UiState.Review && state.note.isNew) {
				state.note.photoPath?.let { path -> File(path).delete() }
			}
			_uiState.value = afterReview
			true
		}
	}

	fun onPhotoSelected(uri: Uri) {
		if (_uiState.value is UiState.Home) {
			_uiState.value = UiState.Snap
		}
		viewModelScope.launch {
			_uiState.value = UiState.Reading
			try {
				when (val result = readPhoto(getApplication(), uri)) {
					is PhotoResult.Read -> showReview(result.note, result.unsure)
					PhotoResult.Unreadable -> _uiState.value = UiState.Unreadable
				}
			} catch (e: Exception) {
				_uiState.value = UiState.Error(e.message ?: "Could not read this photo.")
			}
		}
	}

	fun onBillSidesSelected(uris: List<Uri>) {
		if (uris.isEmpty()) return
		if (_uiState.value is UiState.Home) {
			_uiState.value = UiState.Snap
		}
		viewModelScope.launch {
			_uiState.value = UiState.Reading
			try {
				when (val result = readPhotos(getApplication(), uris.take(2))) {
					is PhotoResult.Read -> showReview(result.note, result.unsure)
					PhotoResult.Unreadable -> _uiState.value = UiState.Unreadable
				}
			} catch (e: Exception) {
				_uiState.value = UiState.Error(e.message ?: "Could not read these photos.")
			}
		}
	}

	fun onCompareSizes(uri: Uri) {
		viewModelScope.launch {
			_uiState.value = UiState.Comparing
			try {
				_uiState.value = UiState.SizeReport(compareSizes(getApplication(), uri))
			} catch (e: Exception) {
				_uiState.value = UiState.Error(e.message ?: "Could not compare sizes.")
			}
		}
	}

	fun onCompareEngines(uris: List<Uri>) {
		if (uris.isEmpty()) return
		viewModelScope.launch {
			_uiState.value = UiState.ComparingEngines
			try {
				_uiState.value = UiState.EngineReport(compareEngines(getApplication(), uris))
			} catch (e: Exception) {
				_uiState.value = UiState.Error(e.message ?: "Could not compare engines.")
			}
		}
	}

	fun openNote(note: Note, returnTo: UiState = UiState.Snap, highlightQuote: String? = null) {
		afterReview = returnTo
		showReview(note, unsure = emptyList(), highlightQuote = highlightQuote)
	}

	fun openSearchNote(note: Note) = openNote(note, returnTo = _uiState.value)

	fun openAskNote(noteId: Long, quote: String) {
		viewModelScope.launch {
			val note = dao.byId(noteId) ?: return@launch
			openNote(note, returnTo = UiState.Ask, highlightQuote = quote)
		}
	}

	fun updateReview(transform: (Note) -> Note) {
		val current = _uiState.value as? UiState.Review ?: return
		_uiState.value = current.copy(note = transform(current.note), duplicateOffer = null)
	}

	fun save() {
		val current = _uiState.value as? UiState.Review ?: return
		viewModelScope.launch {
			val note = ensureTagged(current.note)
			if (note.isNew) {
				val best = current.similar.firstOrNull()
				if (best != null && best.second >= DUPLICATE_NOTE_LIMIT) {
					_uiState.value = current.copy(note = note, duplicateOffer = best)
					return@launch
				}
				dao.insert(note)
				indexSoon(getApplication())
			} else {
				dao.update(note)
				indexSoon(getApplication())
			}
			_uiState.value = afterReview
		}
	}

	fun saveAnyway() {
		val current = _uiState.value as? UiState.Review ?: return
		viewModelScope.launch {
			val note = ensureTagged(current.note)
			if (note.isNew) {
				dao.insert(note)
			} else {
				dao.update(note)
			}
			indexSoon(getApplication())
			_uiState.value = afterReview
		}
	}

	fun openDuplicate() {
		val current = _uiState.value as? UiState.Review ?: return
		val existing = current.duplicateOffer?.first ?: return
		if (current.note.isNew) {
			current.note.photoPath?.let { path -> File(path).delete() }
		}
		showReview(existing, unsure = emptyList())
	}

	fun dismissDuplicateOffer() {
		_uiState.update { state ->
			(state as? UiState.Review)?.copy(duplicateOffer = null) ?: state
		}
	}

	fun discard() {
		val review = _uiState.value as? UiState.Review
		if (review?.note?.isNew == true) {
			review.note.photoPath?.let { path -> File(path).delete() }
		}
		_uiState.value = afterReview
	}

	fun retake() {
		_uiState.value = UiState.Snap
		afterReview = UiState.Snap
	}

	fun dismissError() {
		_uiState.value = UiState.Snap
	}

	private fun showReview(note: Note, unsure: List<String>, highlightQuote: String? = null) {
		val hasModel = hasEmbeddingModel(getApplication())
		_uiState.value = UiState.Review(
			note = note,
			unsure = unsure,
			similarLoading = hasModel,
			tagging = hasModel && note.tag.isBlank(),
			modelMissing = !hasModel,
			duplicateOffer = null,
			highlightQuote = highlightQuote,
		)
		refreshTagAndSimilar(note)
	}

	private fun refreshTagAndSimilar(note: Note) {
		val embedder = openEmbedder(getApplication())
		if (embedder == null) {
			_uiState.update { state ->
				(state as? UiState.Review)?.copy(
					similar = emptyList(),
					similarLoading = false,
					tagging = false,
					modelMissing = true,
				) ?: state
			}
			return
		}
		viewModelScope.launch {
			_uiState.update { state ->
				(state as? UiState.Review)?.copy(
					similarLoading = true,
					tagging = state.note.tag.isBlank(),
					modelMissing = false,
				) ?: state
			}
			try {
				var working = note
				if (working.tag.isBlank()) {
					working = working.copy(tag = autoTag(working, embedder))
					_uiState.update { state ->
						(state as? UiState.Review)?.copy(
							note = working,
							tagging = false,
						) ?: state
					}
				} else {
					_uiState.update { state ->
						(state as? UiState.Review)?.copy(tagging = false) ?: state
					}
				}
				val all = dao.list()
				val similar = similarNotes(working, all, embedder)
				_uiState.update { state ->
					(state as? UiState.Review)?.copy(
						similar = similar,
						similarLoading = false,
					) ?: state
				}
			} catch (_: Exception) {
				_uiState.update { state ->
					(state as? UiState.Review)?.copy(
						similar = emptyList(),
						similarLoading = false,
						tagging = false,
					) ?: state
				}
			}
		}
	}

	private suspend fun ensureTagged(note: Note): Note {
		if (note.tag.isNotBlank()) return note
		val embedder = openEmbedder(getApplication()) ?: return note
		return try {
			note.copy(tag = autoTag(note, embedder))
		} catch (_: Exception) {
			note
		}
	}

	private fun loadSimilarityMap() {
		val embedder = openEmbedder(getApplication())
		if (embedder == null) {
			_mapScores.value = null
			_mapLoading.value = false
			_mapError.value = "missing-model"
			return
		}
		viewModelScope.launch {
			_mapLoading.value = true
			_mapError.value = null
			try {
				_mapScores.value = scoreMap(embedder, mapSentences)
			} catch (e: Exception) {
				_mapScores.value = null
				_mapError.value = e.message ?: "Could not build the map."
			} finally {
				_mapLoading.value = false
			}
		}
	}
}
