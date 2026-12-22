package com.technolifestyle.yaad.ui.exam

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.evals.ExamHistory
import com.technolifestyle.yaad.evals.ExamRun
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.ReportCard
import com.technolifestyle.yaad.evals.examCases
import com.technolifestyle.yaad.evals.regressions
import com.technolifestyle.yaad.evals.runExam
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.hasLocalAskModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

data class ExamUiState(
	val label: String = "baseline",
	val running: Boolean = false,
	val question: Int = 0,
	val total: Int = examCases.size,
	val card: ReportCard? = null,
	val failed: List<Graded> = emptyList(),
	val regressions: List<Graded> = emptyList(),
	val history: List<ExamRun> = emptyList(),
	val expanded: Set<String> = emptySet(),
	val error: String? = null,
	val modelMissing: Boolean = false,
	val offline: Boolean = false,
	val localReady: Boolean = false,
)

class ExamViewModel(application: Application) : AndroidViewModel(application) {
	private val history = ExamHistory(File(application.filesDir, "exam-history.jsonl"))

	private val _ui = MutableStateFlow(
		ExamUiState(
			modelMissing = !hasEmbeddingModel(application),
			history = history.runs(),
			localReady = hasLocalAskModel(application),
		),
	)
	val ui: StateFlow<ExamUiState> = _ui.asStateFlow()

	fun onLabel(value: String) = _ui.update { it.copy(label = value) }

	fun setOffline(value: Boolean) {
		if (value && !_ui.value.localReady) return
		_ui.update { it.copy(offline = value) }
	}

	fun toggleFailed(question: String) = _ui.update {
		it.copy(
			expanded = if (question in it.expanded) it.expanded - question else it.expanded + question,
		)
	}

	fun run() {
		if (_ui.value.running) return
		val app = getApplication<Application>()
		if (!hasEmbeddingModel(app)) {
			_ui.update { it.copy(modelMissing = true, error = null) }
			return
		}
		val label = _ui.value.label.trim().ifEmpty { "baseline" }
		val offline = _ui.value.offline
		
		viewModelScope.launch {
			_ui.update {
				it.copy(
					running = true,
					error = null,
					question = 0,
					card = null,
					failed = emptyList(),
					regressions = emptyList(),
					expanded = emptySet(),
					modelMissing = false,
				)
			}
			try {
				val before = history.lastPassed()
				val [card, results] = runExam(
					label,
					Yaad.embedder,
					app.filesDir,
					onProgress = { q, n -> _ui.update { it.copy(question = q, total = n) } },
					offline = offline,
				)
				_ui.update {
					it.copy(
						running = false,
						card = card,
						failed = card.failed,
						regressions = regressions(before, results),
						history = history.runs(),
					)
				}
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				_ui.update {
					it.copy(running = false, error = e.message ?: "Exam failed.")
				}
			}
		}
	}
}
