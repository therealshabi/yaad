package com.technolifestyle.yaad.ui.snap

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.EngineCompareResult
import com.technolifestyle.yaad.PhotoResult
import com.technolifestyle.yaad.SizeResult
import com.technolifestyle.yaad.compareEngines
import com.technolifestyle.yaad.compareSizes
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.openEmbedder
import com.technolifestyle.yaad.openNotesDb
import com.technolifestyle.yaad.readPhoto
import com.technolifestyle.yaad.readPhotos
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
	data class Review(
		val note: Note,
		val unsure: List<String>,
		val similar: List<Pair<Note, Float>> = emptyList(),
		val similarLoading: Boolean = false,
		val modelMissing: Boolean = false,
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

	fun openSnap() {
		_uiState.value = UiState.Snap
	}

	fun openMeaningLab() {
		_uiState.value = UiState.MeaningLab
	}

	fun goHome() {
		_uiState.value = UiState.Home
	}

	/** @return true if back was consumed (do not finish activity). */
	fun onBack(): Boolean = when (val state = _uiState.value) {
		UiState.Home -> false
		UiState.Snap, UiState.MeaningLab -> {
			_uiState.value = UiState.Home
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
			_uiState.value = UiState.Snap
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

	fun openNote(note: Note) {
		showReview(note, unsure = emptyList())
	}

	fun updateReview(transform: (Note) -> Note) {
		val current = _uiState.value as? UiState.Review ?: return
		_uiState.value = current.copy(note = transform(current.note))
	}

	fun save() {
		val current = _uiState.value as? UiState.Review ?: return
		viewModelScope.launch {
			if (current.note.isNew) {
				dao.insert(current.note)
			} else {
				dao.update(current.note)
			}
			_uiState.value = UiState.Snap
		}
	}

	fun discard() {
		val review = _uiState.value as? UiState.Review
		if (review?.note?.isNew == true) {
			review.note.photoPath?.let { path -> File(path).delete() }
		}
		_uiState.value = UiState.Snap
	}

	fun retake() {
		_uiState.value = UiState.Snap
	}

	fun dismissError() {
		_uiState.value = UiState.Snap
	}

	private fun showReview(note: Note, unsure: List<String>) {
		_uiState.value = UiState.Review(
			note = note,
			unsure = unsure,
			similarLoading = hasEmbeddingModel(getApplication()),
			modelMissing = !hasEmbeddingModel(getApplication()),
		)
		refreshSimilar(note)
	}

	private fun refreshSimilar(note: Note) {
		val embedder = openEmbedder(getApplication())
		if (embedder == null) {
			_uiState.update { state ->
				(state as? UiState.Review)?.copy(
					similar = emptyList(),
					similarLoading = false,
					modelMissing = true,
				) ?: state
			}
			return
		}
		viewModelScope.launch {
			_uiState.update { state ->
				(state as? UiState.Review)?.copy(
					similarLoading = true,
					modelMissing = false,
				) ?: state
			}
			try {
				val all = dao.list()
				val similar = similarNotes(note, all, embedder)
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
					) ?: state
				}
			}
		}
	}
}
