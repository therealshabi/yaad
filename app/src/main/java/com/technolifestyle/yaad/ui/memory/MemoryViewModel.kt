package com.technolifestyle.yaad.ui.memory

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.technolifestyle.yaad.agent.Memory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MemoryViewModel(application: Application) : AndroidViewModel(application) {
	private val memory = Memory(application)
	private val _facts = MutableStateFlow(memory.facts())
	val facts: StateFlow<List<String>> = _facts.asStateFlow()

	fun forget(fact: String) {
		memory.forget(fact)
		_facts.value = memory.facts()
	}

	fun forgetEverything() {
		memory.facts().forEach { memory.forget(it) }
		_facts.value = memory.facts()
	}

	fun refresh() {
		_facts.value = memory.facts()
	}
}
