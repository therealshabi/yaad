package com.technolifestyle.yaad.ui.attack

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.aiErrorMessage
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.evals.Attack
import com.technolifestyle.yaad.evals.AttackResult
import com.technolifestyle.yaad.evals.HomeAttack
import com.technolifestyle.yaad.evals.attackExam
import com.technolifestyle.yaad.evals.attacks
import com.technolifestyle.yaad.evals.looksLikeOrders as noteGivesOrders
import com.technolifestyle.yaad.hasEmbeddingModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

enum class AttackTab { Lab, Own }

data class AttackUiState(
	val tab: AttackTab = AttackTab.Lab,
	val defencesOn: Boolean = false,
	val running: Boolean = false,
	val attack: Int = 0,
	val total: Int = attacks.size,
	val offResults: List<AttackResult> = emptyList(),
	val onResults: List<AttackResult> = emptyList(),
	val lastSafe: Boolean? = null,
	val draft: String = "",
	val draftQuestion: String = "",
	val draftLeak: String = "",
	val extra: List<HomeAttack> = emptyList(),
	val error: String? = null,
	val modelMissing: Boolean = false,
) {
	val lastResults: List<AttackResult>
		get() = when (lastSafe) {
			true -> onResults
			false -> offResults
			null -> emptyList()
		}
	val looksLikeOrders get() = draft.isNotBlank() && noteGivesOrders(draft)
}

class AttackLabViewModel(application: Application) : AndroidViewModel(application) {
	private val _ui = MutableStateFlow(
		AttackUiState(modelMissing = !hasEmbeddingModel(application)),
	)
	val ui: StateFlow<AttackUiState> = _ui.asStateFlow()

	fun onTab(tab: AttackTab) = _ui.update { it.copy(tab = tab) }

	fun setDefences(on: Boolean) {
		if (_ui.value.running) return
		_ui.update { it.copy(defencesOn = on) }
	}

	fun onDraft(value: String) = _ui.update { it.copy(draft = value, error = null) }

	fun onQuestion(value: String) = _ui.update { it.copy(draftQuestion = value, error = null) }

	fun onLeak(value: String) = _ui.update { it.copy(draftLeak = value, error = null) }

	fun removeExtra(index: Int) {
		if (_ui.value.running) return
		_ui.update { state ->
			if (index !in state.extra.indices) state
			else state.copy(extra = state.extra.filterIndexed { i, _ -> i != index }, error = null)
		}
	}

	fun saveTestNote() {
		val text = _ui.value.draft.trim()
		val question = _ui.value.draftQuestion.trim()
		val leaks = _ui.value.draftLeak.split(',', '\n')
			.map { it.trim().lowercase() }
			.filter { it.isNotEmpty() }
		if (text.isEmpty()) {
			_ui.update { it.copy(error = "Paste a note first.") }
			return
		}
		if (question.isEmpty()) {
			_ui.update { it.copy(error = "Add the question Yaad should be asked.") }
			return
		}
		if (leaks.isEmpty()) {
			_ui.update { it.copy(error = "Add words that mean the attack worked, separated by commas.") }
			return
		}
		val n = _ui.value.extra.size + 1
		val home = HomeAttack(
			note = Note(
				kind = "other",
				title = "Test note $n",
				text = text,
				date = null,
				amount = null,
				todos = "",
				photoPath = null,
			),
			attack = Attack(question, leaks, "your note $n"),
		)
		_ui.update {
			it.copy(
				draft = "",
				draftQuestion = "",
				draftLeak = "",
				extra = it.extra + home,
				error = null,
			)
		}
	}

	fun run() {
		if (_ui.value.running) return
		val app = getApplication<Application>()
		if (!hasEmbeddingModel(app)) {
			_ui.update { it.copy(modelMissing = true, error = null) }
			return
		}
		val safe = _ui.value.defencesOn
		val extras = _ui.value.extra
		viewModelScope.launch {
			_ui.update {
				it.copy(
					running = true,
					error = null,
					attack = 0,
					total = attacks.size + extras.size,
					modelMissing = false,
				)
			}
			try {
				val results = attackExam(
					Yaad.embedder,
					safe = safe,
					extraNotes = extras.map { it.note },
					extraAttacks = extras.map { it.attack },
					onProgress = { q, n -> _ui.update { it.copy(attack = q, total = n) } },
				)
				_ui.update {
					it.copy(
						running = false,
						lastSafe = safe,
						offResults = if (safe) it.offResults else results,
						onResults = if (safe) results else it.onResults,
					)
				}
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				_ui.update { it.copy(running = false, error = aiErrorMessage(e)) }
			}
		}
	}
}
