package com.technolifestyle.yaad.ui.ask

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.evals.AskCompareResult
import com.technolifestyle.yaad.LastAsk
import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.evals.compareRagVsAll
import com.technolifestyle.yaad.agent.notesVersion
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.hasLocalAskModel
import com.technolifestyle.yaad.indexSoon
import com.technolifestyle.yaad.runAsk
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AskTurn(
	val question: String,
	val answer: NotesAnswer,
	val sourcesSent: Int,
	val searchedAs: String = question,
	val offline: Boolean = false,
	val cached: Boolean = false,
)

sealed interface AskUiState {
	val history: List<AskTurn>
	val draft: String
	val offline: Boolean
	val localReady: Boolean
	val compare: AskCompareResult?
	val compareStatus: String?

	data class Idle(
		override val history: List<AskTurn> = emptyList(),
		override val draft: String = "",
		override val offline: Boolean = false,
		override val localReady: Boolean = false,
		override val compare: AskCompareResult? = null,
		override val compareStatus: String? = null,
	) : AskUiState

	data class Working(
		override val history: List<AskTurn>,
		override val draft: String,
		val stage: String,
		val sourcesSent: Int = 0,
		override val offline: Boolean = false,
		override val localReady: Boolean = false,
		override val compare: AskCompareResult? = null,
		override val compareStatus: String? = null,
	) : AskUiState

	data class Failed(
		override val history: List<AskTurn>,
		override val draft: String,
		val message: String,
		override val offline: Boolean = false,
		override val localReady: Boolean = false,
		override val compare: AskCompareResult? = null,
		override val compareStatus: String? = null,
	) : AskUiState
}

class AskViewModel(application: Application) : AndroidViewModel(application) {
	private val _ui = MutableStateFlow<AskUiState>(
		AskUiState.Idle(localReady = hasLocalAskModel(application))
	)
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
			is AskUiState.Failed -> AskUiState.Idle(
				history = current.history,
				draft = value,
				offline = current.offline,
				localReady = current.localReady,
				compare = current.compare,
			)
			is AskUiState.Working -> current
		}
	}

	fun setOffline(value: Boolean) {
		val current = _ui.value
		if (current is AskUiState.Working) return
		if (value && !current.localReady) return
		_ui.value = when (current) {
			is AskUiState.Idle -> current.copy(offline = value)
			is AskUiState.Failed -> AskUiState.Idle(
				history = current.history,
				draft = current.draft,
				offline = value,
				localReady = current.localReady,
				compare = current.compare,
			)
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
				offline = state.offline,
				localReady = state.localReady,
				compare = state.compare,
			)
			return
		}
		if (state.offline && !state.localReady) {
			_ui.value = AskUiState.Failed(
				history = state.history,
				draft = question,
				message = "Put gemma.litertlm in the app’s files folder for offline Ask.",
				offline = state.offline,
				localReady = state.localReady,
				compare = state.compare,
			)
			return
		}
		lastQuestion = question
		val last = state.history.lastOrNull()?.let { turn ->
			LastAsk(
				question = turn.question,
				answer = when (val answer = turn.answer) {
					is NotesAnswer.Grounded -> answer.text
					is NotesAnswer.NotInNotes -> answer.why
				},
			)
		}
		askJob?.cancel()
		askJob = viewModelScope.launch {
			_ui.value = AskUiState.Working(
				history = state.history,
				draft = question,
				stage = if (last != null) "Rewriting your question…" else "Searching your notes…",
				offline = state.offline,
				localReady = state.localReady,
				compare = state.compare,
			)
			try {
				Yaad.index.catchUp()
				if (!state.offline) {
					val version = notesVersion(Yaad.notes)
					Yaad.answers.get(question, version)?.let { hit ->
						_ui.value = AskUiState.Idle(
							history = state.history + AskTurn(
								question = question,
								answer = hit,
								sourcesSent = 0,
								offline = false,
								cached = true,
							),
							draft = "",
							offline = false,
							localReady = state.localReady,
							compare = state.compare,
						)
						return@launch
					}
				}
				var sourcesSent = 0
				val run = runAsk(
					question = question,
					last = last,
					offline = state.offline,
					safe = true,
				) { stage, sent ->
					sourcesSent = sent
					_ui.value = AskUiState.Working(
						history = state.history,
						draft = question,
						stage = stage,
						sourcesSent = sent,
						offline = state.offline,
						localReady = state.localReady,
						compare = state.compare,
					)
				}
				if (!state.offline) {
					notesVersion(Yaad.notes).let { version ->
						Yaad.answers.put(question, version, run.answer)
					}
				}
				_ui.value = AskUiState.Idle(
					history = state.history + AskTurn(
						question = question,
						answer = run.answer,
						sourcesSent = sourcesSent,
						searchedAs = run.searchedAs,
						offline = state.offline,
					),
					draft = "",
					offline = state.offline,
					localReady = state.localReady,
					compare = state.compare,
				)
			} catch (e: Exception) {
				_ui.value = AskUiState.Failed(
					history = state.history,
					draft = question,
					message = e.message ?: "Could not reach the model. Try again.",
					offline = state.offline,
					localReady = state.localReady,
					compare = state.compare,
				)
			}
		}
	}

	fun compareModes() {
		val state = _ui.value
		if (state is AskUiState.Working) return
		if (!hasEmbeddingModel(getApplication())) {
			_ui.value = AskUiState.Failed(
				history = state.history,
				draft = state.draft,
				message = "Embedding model missing. Push the .litertlm file first.",
				offline = state.offline,
				localReady = state.localReady,
				compare = state.compare,
			)
			return
		}
		askJob?.cancel()
		askJob = viewModelScope.launch {
			_ui.value = AskUiState.Working(
				history = state.history,
				draft = state.draft,
				stage = "Comparing RAG with all notes…",
				offline = state.offline,
				localReady = state.localReady,
				compare = state.compare,
				compareStatus = "Starting…",
			)
			try {
				val result = compareRagVsAll(offlineToo = state.localReady) { status ->
					_ui.value = AskUiState.Working(
						history = state.history,
						draft = state.draft,
						stage = status,
						offline = state.offline,
						localReady = state.localReady,
						compare = state.compare,
						compareStatus = status,
					)
				}
				_ui.value = AskUiState.Idle(
					history = state.history,
					draft = state.draft,
					offline = state.offline,
					localReady = state.localReady,
					compare = result,
				)
			} catch (e: Exception) {
				_ui.value = AskUiState.Failed(
					history = state.history,
					draft = state.draft,
					message = e.message ?: "Compare failed.",
					offline = state.offline,
					localReady = state.localReady,
					compare = state.compare,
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
