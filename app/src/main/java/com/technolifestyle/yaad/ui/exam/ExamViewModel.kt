package com.technolifestyle.yaad.ui.exam

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.evals.Agreement
import com.technolifestyle.yaad.evals.ExamHistory
import com.technolifestyle.yaad.evals.ExamRun
import com.technolifestyle.yaad.evals.Final
import com.technolifestyle.yaad.evals.GoalGraded
import com.technolifestyle.yaad.evals.Graded
import com.technolifestyle.yaad.evals.ModelScore
import com.technolifestyle.yaad.evals.ReportCard
import com.technolifestyle.yaad.evals.TrapResult
import com.technolifestyle.yaad.evals.TwoGrades
import com.technolifestyle.yaad.evals.agreement
import com.technolifestyle.yaad.evals.aiErrorMessage
import com.technolifestyle.yaad.evals.compareModels
import com.technolifestyle.yaad.evals.examCases
import com.technolifestyle.yaad.evals.geminiJudge
import com.technolifestyle.yaad.evals.gradeYourselfCards
import com.technolifestyle.yaad.evals.judgeExam
import com.technolifestyle.yaad.evals.regressions
import com.technolifestyle.yaad.evals.runAgentExam
import com.technolifestyle.yaad.evals.runExam
import com.technolifestyle.yaad.evals.runExamTimes
import com.technolifestyle.yaad.evals.testTheJudge
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.hasLocalAskModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

enum class ExamTab { Paper, Judge }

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
	val phase: String = "",
	val flakes: List<String>? = null,
	val models: List<ModelScore> = emptyList(),
	val agentScore: Pair<Int, Int>? = null,
	val agentFailed: List<GoalGraded> = emptyList(),
	val tab: ExamTab = ExamTab.Paper,
	val lastResults: List<Graded> = emptyList(),
	val traps: List<TrapResult> = emptyList(),
	val humanCards: List<Graded> = emptyList(),
	val myGrades: Map<String, Boolean> = emptyMap(),
	val finals: List<Final> = emptyList(),
	val judgeBusy: Boolean = false,
) {
	val busy get() = running || judgeBusy
	val revealJudge get() = humanCards.isNotEmpty() && myGrades.size == humanCards.size && finals.isNotEmpty()
	val agreement: Agreement?
		get() {
			if (!revealJudge) return null
			val pairs = humanCards.mapNotNull { card ->
				val mine = myGrades[card.case.question] ?: return@mapNotNull null
				val judged = finals.find { it.graded.case.question == card.case.question }
				val judgePass = judged?.verdict?.passed ?: judged?.graded?.passed ?: return@mapNotNull null
				TwoGrades(card.case.question, mine, judgePass)
			}
			return if (pairs.size == humanCards.size) agreement(pairs) else null
		}
	val wordChecks get() = lastResults.count { it.passed } to lastResults.size
	val wordChecksPlusJudge get() = if (finals.isEmpty()) null else finals.count { it.passed } to finals.size
	val caught get() = finals.filter { it.graded.passed && !it.passed }
}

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

	fun onTab(tab: ExamTab) = _ui.update { it.copy(tab = tab) }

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
		val label = _ui.value.label.trim().ifEmpty { "baseline" }
		val offline = _ui.value.offline
		launchExam {
			val before = history.lastPassed()
			val [card, results] = runExam(
				label,
				Yaad.embedder,
				getApplication<Application>().filesDir,
				onProgress = ::progress,
				offline = offline,
			)
			_ui.update {
				it.copy(
					running = false,
					phase = "",
					card = card,
					failed = card.failed,
					lastResults = results,
					regressions = regressions(before, results),
					history = history.runs(),
				)
			}
		}
	}

	fun runThreeTimes() = launchExam {
		val offline = _ui.value.offline
		val (cards, weak, last) = runExamTimes(
			Yaad.embedder,
			getApplication<Application>().filesDir,
			onProgress = ::progress,
			onPhase = { phase -> _ui.update { it.copy(phase = phase) } },
			offline = offline,
		)
		_ui.update {
			it.copy(
				running = false,
				phase = "",
				card = cards.lastOrNull(),
				failed = cards.lastOrNull()?.failed.orEmpty(),
				lastResults = last,
				flakes = weak,
				history = history.runs(),
			)
		}
	}

	fun compareAskModels() = launchExam {
		val offline = _ui.value.offline
		val scores = compareModels(
			Yaad.embedder,
			getApplication<Application>().filesDir,
			onProgress = ::progress,
			onPhase = { phase -> _ui.update { it.copy(phase = phase) } },
			offline = offline,
		)
		_ui.update {
			it.copy(
				running = false,
				phase = "",
				models = scores,
				history = history.runs(),
			)
		}
	}

	fun runAgent() = launchExam {
		val results = runAgentExam(Yaad.embedder, onProgress = ::progress)
		_ui.update {
			it.copy(
				running = false,
				phase = "",
				agentScore = results.count { it.passed } to results.size,
				agentFailed = results.filterNot { it.passed },
			)
		}
	}

	fun testJudge() {
		if (_ui.value.busy) return
		viewModelScope.launch {
			_ui.update {
				it.copy(judgeBusy = true, error = null, traps = emptyList(), question = 0, total = 7, phase = "Traps")
			}
			try {
				val traps = testTheJudge(geminiJudge(), onProgress = ::progress)
				_ui.update { it.copy(judgeBusy = false, phase = "", traps = traps) }
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				_ui.update { it.copy(judgeBusy = false, phase = "", error = aiErrorMessage(e)) }
			}
		}
	}

	fun gradeYourself() {
		if (_ui.value.busy) return
		val cards = gradeYourselfCards(_ui.value.lastResults)
		if (cards.isEmpty()) {
			_ui.update { it.copy(error = "Run the exam first.") }
			return
		}
		viewModelScope.launch {
			_ui.update {
				it.copy(
					judgeBusy = true,
					error = null,
					humanCards = cards,
					myGrades = emptyMap(),
					finals = emptyList(),
					question = 0,
					total = _ui.value.lastResults.size,
					phase = "Judge",
				)
			}
			try {
				val finals = judgeExam(_ui.value.lastResults, geminiJudge(), onProgress = ::progress)
				_ui.update { it.copy(judgeBusy = false, phase = "", finals = finals) }
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				_ui.update { it.copy(judgeBusy = false, phase = "", error = aiErrorMessage(e)) }
			}
		}
	}

	fun grade(question: String, pass: Boolean) = _ui.update {
		if (it.humanCards.none { card -> card.case.question == question }) it
		else it.copy(myGrades = it.myGrades + (question to pass))
	}

	private fun progress(q: Int, n: Int) = _ui.update { it.copy(question = q, total = n) }

	private fun launchExam(block: suspend () -> Unit) {
		if (_ui.value.busy) return
		val app = getApplication<Application>()
		if (!hasEmbeddingModel(app)) {
			_ui.update { it.copy(modelMissing = true, error = null) }
			return
		}
		viewModelScope.launch {
			_ui.update {
				it.copy(
					running = true,
					error = null,
					question = 0,
					phase = "",
					card = null,
					failed = emptyList(),
					regressions = emptyList(),
					expanded = emptySet(),
					flakes = null,
					models = emptyList(),
					agentScore = null,
					agentFailed = emptyList(),
					humanCards = emptyList(),
					myGrades = emptyMap(),
					finals = emptyList(),
					modelMissing = false,
				)
			}
			try {
				block()
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				_ui.update {
					it.copy(running = false, phase = "", error = aiErrorMessage(e))
				}
			}
		}
	}
}
