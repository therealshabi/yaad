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
import com.technolifestyle.yaad.openNotesDb
import com.technolifestyle.yaad.readPhoto
import com.technolifestyle.yaad.readPhotos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface UiState {
	data object Idle : UiState
	data object Reading : UiState
	data object Comparing : UiState
	data object ComparingEngines : UiState
	data class Review(val note: Note, val unsure: List<String>) : UiState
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

	private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
	val uiState: StateFlow<UiState> = _uiState.asStateFlow()

	fun onPhotoSelected(uri: Uri) {
		viewModelScope.launch {
			_uiState.value = UiState.Reading
			try {
				when (val result = readPhoto(getApplication(), uri)) {
					is PhotoResult.Read ->
						_uiState.value = UiState.Review(result.note, result.unsure)

					PhotoResult.Unreadable ->
						_uiState.value = UiState.Unreadable
				}
			} catch (e: Exception) {
				_uiState.value = UiState.Error(e.message ?: "Could not read this photo.")
			}
		}
	}

	/** Front + back of a bill (or any two sides) → one Gemini note. */
	fun onBillSidesSelected(uris: List<Uri>) {
		if (uris.isEmpty()) return
		viewModelScope.launch {
			_uiState.value = UiState.Reading
			try {
				when (val result = readPhotos(getApplication(), uris.take(2))) {
					is PhotoResult.Read ->
						_uiState.value = UiState.Review(result.note, result.unsure)

					PhotoResult.Unreadable ->
						_uiState.value = UiState.Unreadable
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
		_uiState.value = UiState.Review(note = note, unsure = emptyList())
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
			_uiState.value = UiState.Idle
		}
	}

	fun discard() {
		val review = _uiState.value as? UiState.Review
		if (review?.note?.isNew == true) {
			review.note.photoPath?.let { path -> File(path).delete() }
		}
		_uiState.value = UiState.Idle
	}

	fun retake() {
		_uiState.value = UiState.Idle
	}

	fun dismissError() {
		_uiState.value = UiState.Idle
	}
}
