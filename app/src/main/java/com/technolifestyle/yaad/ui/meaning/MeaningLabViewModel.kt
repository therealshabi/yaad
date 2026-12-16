package com.technolifestyle.yaad.ui.meaning

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.dot
import com.technolifestyle.yaad.hasEmbeddingModel
import com.technolifestyle.yaad.openEmbedder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class CalibrationPair(
	val a: String,
	val b: String,
	val same: Boolean,
)

/** Fresh Meaning Lab set — not the Embedder testPairs. At most 4 Hinglish pairs. */
private val calibrationPool = listOf(
	// Hinglish (4)
	CalibrationPair("Train to Jaipur leaves at 6", "6 baje Jaipur wali train hai", true),
	CalibrationPair("Call the plumber about the leak", "Nal se paani tapak raha hai, plumber ko phone karo", true),
	CalibrationPair("Aaj office late jaana padega", "I'll reach work late today", true),
	CalibrationPair("Thandi coffee peene ka mood nahi", "Server latency spiked after deploy", false),
	// English
	CalibrationPair("Need to refill the gas cylinder", "The cooking gas is empty — book a refill", true),
	CalibrationPair("Submit the expense report by Monday", "Expense sheet is due Monday", true),
	CalibrationPair("Baby's vaccines are due next week", "Vaccination appointment for the baby next week", true),
	CalibrationPair("The cricket match got washed out", "Rain cancelled the match", true),
	CalibrationPair("Flight boarding starts in twenty minutes", "Boarding begins in 20 minutes", true),
	CalibrationPair("Parking fine near Connaught Place", "Order biryani for dinner tonight", false),
	CalibrationPair("Passport renewal appointment", "Wi‑Fi router keeps restarting", false),
	CalibrationPair("School fees pending for March", "Trying on new sneakers this weekend", false),
	CalibrationPair("Diwali gifts for the neighbours", "Refactor the payment retry loop", false),
	CalibrationPair("Lost my umbrella in the metro", "Quarterly OKRs are due Friday", false),
	CalibrationPair("Stock up on tea and biscuits", "Kubernetes pods keep crashing", false),
)

data class MeaningTrial(
	val a: String,
	val b: String,
	val score: Float,
	val sameMeaning: Boolean = false,
)

data class MeaningLabUiState(
	val textA: String = "",
	val textB: String = "",
	val liveScore: Float? = null,
	val comparing: Boolean = false,
	val calibrating: Boolean = false,
	val calibrationStep: Int = 0,
	val calibrationTotal: Int = 0,
	val history: List<MeaningTrial> = emptyList(),
	val modelMissing: Boolean = false,
	val error: String? = null,
) {
	val busy: Boolean get() = comparing || calibrating

	val lowestSame: Float?
		get() = history.filter { it.sameMeaning }.minOfOrNull { it.score }

	val highestDifferent: Float?
		get() = history.filterNot { it.sameMeaning }.maxOfOrNull { it.score }

	/** Midpoint when same/diff separate; otherwise just above highest different. */
	val suggestedLimit: Float?
		get() {
			val low = lowestSame ?: return null
			val high = highestDifferent ?: return null
			return if (low > high) {
				(low + high) / 2f
			} else {
				(high + 0.02f).coerceAtMost(0.99f)
			}
		}
}

class MeaningLabViewModel(application: Application) : AndroidViewModel(application) {
	private val _ui = MutableStateFlow(
		MeaningLabUiState(modelMissing = !hasEmbeddingModel(application)),
	)
	val ui: StateFlow<MeaningLabUiState> = _ui.asStateFlow()

	private var calibrationJob: Job? = null

	fun onTextA(value: String) = _ui.update { it.copy(textA = value, error = null) }

	fun onTextB(value: String) = _ui.update { it.copy(textB = value, error = null) }

	fun compare() {
		val a = _ui.value.textA.trim()
		val b = _ui.value.textB.trim()
		if (a.isEmpty() || b.isEmpty()) {
			_ui.update { it.copy(error = "Enter two phrases to compare.") }
			return
		}
		val embedder = openEmbedder(getApplication())
		if (embedder == null) {
			_ui.update { it.copy(modelMissing = true) }
			return
		}
		viewModelScope.launch {
			_ui.update { it.copy(comparing = true, error = null, modelMissing = false) }
			try {
				val score = dot(embedder.forSimilarity(a), embedder.forSimilarity(b))
				val trial = MeaningTrial(a = a, b = b, score = score)
				_ui.update { state ->
					state.copy(
						liveScore = score,
						comparing = false,
						history = (listOf(trial) + state.history)
							.sortedByDescending { it.score },
					)
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(
						comparing = false,
						error = e.message ?: "Could not compare those phrases.",
					)
				}
			}
		}
	}

	fun runCalibration() {
		if (_ui.value.busy) return
		val embedder = openEmbedder(getApplication())
		if (embedder == null) {
			_ui.update { it.copy(modelMissing = true) }
			return
		}
		calibrationJob?.cancel()
		calibrationJob = viewModelScope.launch {
			val pairs = calibrationPool.shuffled().take(10)
			_ui.update {
				it.copy(
					calibrating = true,
					comparing = false,
					error = null,
					modelMissing = false,
					history = emptyList(),
					liveScore = null,
					calibrationStep = 0,
					calibrationTotal = pairs.size,
				)
			}
			try {
				val trials = mutableListOf<MeaningTrial>()
				pairs.forEachIndexed { index, pair ->
					_ui.update {
						it.copy(
							textA = pair.a,
							textB = pair.b,
							liveScore = null,
							calibrationStep = index + 1,
						)
					}
					delay(700)
					val score = dot(
						embedder.forSimilarity(pair.a),
						embedder.forSimilarity(pair.b),
					)
					val trial = MeaningTrial(
						a = pair.a,
						b = pair.b,
						score = score,
						sameMeaning = pair.same,
					)
					trials += trial
					_ui.update { state ->
						state.copy(
							liveScore = score,
							history = trials.sortedByDescending { it.score },
						)
					}
					delay(900)
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(error = e.message ?: "Calibration stopped.")
				}
			} finally {
				_ui.update {
					it.copy(
						calibrating = false,
						calibrationStep = 0,
						calibrationTotal = 0,
					)
				}
			}
		}
	}

	fun stopCalibration() {
		calibrationJob?.cancel()
		calibrationJob = null
		_ui.update {
			it.copy(
				calibrating = false,
				comparing = false,
				calibrationStep = 0,
				calibrationTotal = 0,
			)
		}
	}

	fun setSameMeaning(index: Int, same: Boolean) {
		_ui.update { state ->
			val next = state.history.toMutableList()
			if (index !in next.indices) return@update state
			next[index] = next[index].copy(sameMeaning = same)
			state.copy(history = next)
		}
	}

	override fun onCleared() {
		calibrationJob?.cancel()
		super.onCleared()
	}
}
