package com.technolifestyle.yaad.ui.costs

import androidx.lifecycle.ViewModel
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.budgeting.CostsSnapshot
import com.technolifestyle.yaad.budgeting.costsSnapshot
import com.technolifestyle.yaad.budgeting.monthlyUsd
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CostsUiState(
	val snapshot: CostsSnapshot = costsSnapshot(Yaad.meter, 0),
	val rupeesPerDollar: String = "85",
	val users: String = "1",
	val questionsPerDay: String = "10",
) {
	val rate: Double get() = rupeesPerDollar.toDoubleOrNull()?.takeIf { it > 0 } ?: 85.0
	val userCount: Int get() = users.toIntOrNull()?.coerceAtLeast(0) ?: 0
	val questions: Int get() = questionsPerDay.toIntOrNull()?.coerceAtLeast(0) ?: 0
	val monthUsd: Double get() = monthlyUsd(userCount, questions, snapshot.avgUsd ?: 0.0)
	val spentInr: Double get() = snapshot.spentUsd * rate
	val limitInr: Double get() = snapshot.limitUsd * rate
	val monthlyInr: Double get() = monthUsd * rate
	val used: Float
		get() {
			val limit = snapshot.limitUsd
			if (limit <= 0) return 0f
			return (snapshot.spentUsd / limit).toFloat().coerceAtLeast(0f)
		}
}

class CostsViewModel : ViewModel() {
	private val _ui = MutableStateFlow(CostsUiState())
	val ui: StateFlow<CostsUiState> = _ui.asStateFlow()

	init {
		refresh()
	}

	fun refresh() {
		_ui.update { it.copy(snapshot = costsSnapshot(Yaad.meter, Yaad.answerHits)) }
	}

	fun onRate(value: String) = _ui.update { it.copy(rupeesPerDollar = value.filter { ch -> ch.isDigit() || ch == '.' }) }

	fun onUsers(value: String) = _ui.update { it.copy(users = value.filter { ch -> ch.isDigit() }) }

	fun onQuestions(value: String) = _ui.update { it.copy(questionsPerDay = value.filter { ch -> ch.isDigit() }) }
}
