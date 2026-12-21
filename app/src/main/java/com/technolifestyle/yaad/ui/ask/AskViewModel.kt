package com.technolifestyle.yaad.ui.ask

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.askNotes
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.indexSoon
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AskTurn(
	val question: String,
	val answer: NotesAnswer,
	val sourcesSent: Int,
)

sealed interface AskUiState {
	val history: List<AskTurn>
	val draft: String

	data class Idle(
		override val history: List<AskTurn> = emptyList(),
		override val draft: String = "",
	) : AskUiState

	data class Working(
		override val history: List<AskTurn>,
		override val draft: String,
		val stage: String,
		val sourcesSent: Int = 0,
	) : AskUiState

	data class Failed(
		override val history: List<AskTurn>,
		override val draft: String,
		val message: String,
	) : AskUiState
}

class AskViewModel(application: Application) : AndroidViewModel(application) {
	private val _ui = MutableStateFlow<AskUiState>(AskUiState.Idle())
	val ui: StateFlow<AskUiState> = _ui.asStateFlow()

	private var askJob: Job? = null
	private var lastQuestion: String = ""

	init {
		Yaad.init(application)
		indexSoon(application)
	}

	fun onDraftChange(value: String) {
		val current = _ui.value
		if (current is AskUiState.Working) return
		_ui.value = when (current) {
			is AskUiState.Idle -> current.copy(draft = value)
			is AskUiState.Failed -> AskUiState.Idle(current.history, value)
			is AskUiState.Working -> current
		}
	}

	fun askExample(question: String) {
		onDraftChange(question)
		send()
	}

	fun send() {
		val state = _ui.value
		if (state is AskUiState.Working) return
		val question = state.draft.trim()
		if (question.isEmpty()) return
		if (!hasEmbeddingModel(getApplication())) {
			_ui.value = AskUiState.Failed(
				history = state.history,
				draft = question,
				message = "Embedding model missing. Push the .litertlm file first.",
			)
			return
		}
		lastQuestion = question
		askJob?.cancel()
		askJob = viewModelScope.launch {
			_ui.value = AskUiState.Working(
				history = state.history,
				draft = question,
				stage = "Searching your notes…",
			)
			try {
				Yaad.index.catchUp()
				var sourcesSent = 0
				val answer = askNotes(question) { stage, sent ->
					sourcesSent = sent
					_ui.value = AskUiState.Working(
						history = state.history,
						draft = question,
						stage = stage,
						sourcesSent = sent,
					)
				}
				_ui.value = AskUiState.Idle(
					history = state.history + AskTurn(question, answer, sourcesSent),
					draft = "",
				)
			} catch (e: Exception) {
				_ui.value = AskUiState.Failed(
					history = state.history,
					draft = question,
					message = e.message ?: "Could not reach Gemini. Try again.",
				)
			}
		}
	}

	fun tryAgain() {
		if (lastQuestion.isBlank()) return
		onDraftChange(lastQuestion)
		send()
	}
}
