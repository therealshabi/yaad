package com.technolifestyle.yaad.ui.search

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.DimBenchResult
import com.technolifestyle.yaad.EMBED_DIM_FULL
import com.technolifestyle.yaad.EMBED_DIM_SHORT
import com.technolifestyle.yaad.MemoryBenchResult
import com.technolifestyle.yaad.NoteIndex
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.evals.Probe
import com.technolifestyle.yaad.evals.day18Notes
import com.technolifestyle.yaad.evals.day18Probes
import com.technolifestyle.yaad.evals.recallAt5
import com.technolifestyle.yaad.evals.toNote
import com.technolifestyle.yaad.hasEmbeddingModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.system.measureTimeMillis

data class ModeBench(
	val recall: Float? = null,
	val msPerSearch: Long? = null,
)

data class ChunkRunResult(
	val chunkSize: Int,
	val words: ModeBench = ModeBench(),
	val meaning: ModeBench = ModeBench(),
	val both: ModeBench = ModeBench(),
	val failedBoth: List<String> = emptyList(),
	val failWhy: String? = null,
)

data class SearchTestUiState(
	val probes: List<Probe> = emptyList(),
	val draftQuestion: String = "",
	val selectedNoteId: Long? = null,
	val running: Boolean = false,
	val status: String? = null,
	val words: ModeBench = ModeBench(),
	val meaning: ModeBench = ModeBench(),
	val both: ModeBench = ModeBench(),
	val failedWords: List<String> = emptyList(),
	val failedMeaning: List<String> = emptyList(),
	val failedBoth: List<String> = emptyList(),
	val chunkRuns: List<ChunkRunResult> = emptyList(),
	val winner: String? = null,
	val memoryBench: MemoryBenchResult? = null,
	val dimBench: DimBenchResult? = null,
	val error: String? = null,
)

class SearchTestViewModel(application: Application) : AndroidViewModel(application) {
	private val prefs = application.getSharedPreferences("search_probes", Context.MODE_PRIVATE)

	val notes: StateFlow<List<Note>> = Yaad.notes.all()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	private val _ui = MutableStateFlow(SearchTestUiState(probes = loadProbes()))
	val ui: StateFlow<SearchTestUiState> = _ui.asStateFlow()

	fun onDraftQuestion(value: String) = _ui.update { it.copy(draftQuestion = value, error = null) }

	fun onSelectNote(noteId: Long?) = _ui.update { it.copy(selectedNoteId = noteId, error = null) }

	fun addProbe() {
		val question = _ui.value.draftQuestion.trim()
		val noteId = _ui.value.selectedNoteId
		if (question.isEmpty() || noteId == null) {
			_ui.update { it.copy(error = "Type a question and pick the right note.") }
			return
		}
		val next = _ui.value.probes + Probe(question, noteId)
		saveProbes(next)
		_ui.update {
			it.copy(
				probes = next,
				draftQuestion = "",
				selectedNoteId = null,
				error = null,
			)
		}
	}

	fun removeProbe(index: Int) {
		val next = _ui.value.probes.toMutableList()
		if (index !in next.indices) return
		next.removeAt(index)
		saveProbes(next)
		_ui.update { it.copy(probes = next) }
	}

	fun run() {
		val probes = _ui.value.probes
		if (probes.isEmpty()) {
			_ui.update { it.copy(error = "Add at least one test question.") }
			return
		}
		viewModelScope.launch {
			_ui.update { it.copy(running = true, error = null, status = "Running Recall@5…") }
			try {
				val result = benchAll(probes)
				_ui.update {
					it.copy(
						running = false,
						status = null,
						words = result.words,
						meaning = result.meaning,
						both = result.both,
						failedWords = result.failedWords,
						failedMeaning = result.failedMeaning,
						failedBoth = result.failedBoth,
					)
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(running = false, status = null, error = e.message ?: "Could not run the test.")
				}
			}
		}
	}

	/** Score 1,000 chunks from DB decode vs in-memory vectors. */
	fun runMemoryBench() {
		if (!hasEmbeddingModel(getApplication())) {
			_ui.update { it.copy(error = "Embedding model missing. Push the .litertlm file first.") }
			return
		}
		viewModelScope.launch {
			_ui.update {
				it.copy(running = true, error = null, status = "Benching memory vs DB (1,000 chunks)…")
			}
			try {
				Yaad.init(getApplication())
				Yaad.index.catchUp()
				val result = Yaad.index.benchMemoryVsDb(targetChunks = 1_000)
				_ui.update {
					it.copy(running = false, status = null, memoryBench = result)
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(
						running = false,
						status = null,
						error = e.message ?: "Memory bench failed.",
					)
				}
			}
		}
	}

	/** Rebuild at 768 vs 256 dims and compare hybrid Recall@5. */
	fun runDimBench() {
		if (!hasEmbeddingModel(getApplication())) {
			_ui.update { it.copy(error = "Embedding model missing. Push the .litertlm file first.") }
			return
		}
		viewModelScope.launch {
			_ui.update {
				it.copy(running = true, error = null, dimBench = null, status = "Seeding notes for dim bench…")
			}
			try {
				Yaad.init(getApplication())
				val probes = ensureDay18NotesAndProbes()
				saveProbes(probes)
				_ui.update { it.copy(probes = probes, status = "Rebuilding full $EMBED_DIM_FULL-d index…") }
				Yaad.index.rebuildAll(maxChars = 600, dims = EMBED_DIM_FULL)
				val fullRecall = recallAt5(probes) { Yaad.index.byMeaning(it) }

				_ui.update { it.copy(status = "Rebuilding short $EMBED_DIM_SHORT-d index…") }
				Yaad.index.rebuildAll(maxChars = 600, dims = EMBED_DIM_SHORT)
				val shortRecall = recallAt5(probes) { Yaad.index.byMeaning(it) }

				_ui.update {
					it.copy(
						running = false,
						status = null,
						dimBench = DimBenchResult(fullRecall = fullRecall, shortRecall = shortRecall),
					)
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(
						running = false,
						status = null,
						error = e.message ?: "Dim bench failed.",
					)
				}
			}
		}
	}

	/** Seed 15 notes, attach 10 probes, rebuild at 600/200/1500, compare Recall@5. */
	fun runDay18Experiment() {
		if (!hasEmbeddingModel(getApplication())) {
			_ui.update { it.copy(error = "Embedding model missing. Push the .litertlm file first.") }
			return
		}
		viewModelScope.launch {
			_ui.update {
				it.copy(
					running = true,
					error = null,
					chunkRuns = emptyList(),
					winner = null,
					status = "Seeding notes…",
				)
			}
			try {
				Yaad.init(getApplication())
				val probes = ensureDay18NotesAndProbes()
				saveProbes(probes)
				_ui.update { it.copy(probes = probes) }

				val sizes = listOf(600, 200, 1500)
				val runs = mutableListOf<ChunkRunResult>()
				for (size in sizes) {
					_ui.update { it.copy(status = "Rebuilding index at chunk $size…") }
					Yaad.index.rebuildAll(size)
					_ui.update { it.copy(status = "Running Recall@5 at chunk $size…") }
					val bench = benchAll(probes)
					val failWhy = explainFailure(probes, bench.failedBoth.firstOrNull())
					runs += ChunkRunResult(
						chunkSize = size,
						words = bench.words,
						meaning = bench.meaning,
						both = bench.both,
						failedBoth = bench.failedBoth,
						failWhy = failWhy,
					)
					_ui.update { it.copy(chunkRuns = runs.toList()) }
				}

				val winner = runs.maxByOrNull { it.both.recall ?: -1f }
				val winnerText = winner?.let { best ->
					val ties = runs.filter { it.both.recall == best.both.recall }
					if (ties.size > 1) {
						"Tie on hybrid Recall@5: " + ties.joinToString { "${it.chunkSize}" }
					} else {
						"Chunk ${best.chunkSize} wins on hybrid Recall@5 " +
							"(${"%.0f".format((best.both.recall ?: 0f) * 100)}%)."
					}
				}

				_ui.update {
					it.copy(
						running = false,
						status = null,
						words = runs.firstOrNull { it.chunkSize == 600 }?.words ?: it.words,
						meaning = runs.firstOrNull { it.chunkSize == 600 }?.meaning ?: it.meaning,
						both = runs.firstOrNull { it.chunkSize == 600 }?.both ?: it.both,
						failedBoth = runs.firstOrNull { it.chunkSize == 600 }?.failedBoth.orEmpty(),
						winner = winnerText,
					)
				}
			} catch (e: Exception) {
				_ui.update {
					it.copy(
						running = false,
						status = null,
						error = e.message ?: "Day 18 experiment failed.",
					)
				}
			}
		}
	}

	private suspend fun ensureDay18NotesAndProbes(): List<Probe> {
		val existing = Yaad.notes.list()
		val byTitle = existing.associateBy { it.title }
		val titleToId = linkedMapOf<String, Long>()

		for (seed in day18Notes) {
			val prior = byTitle[seed.title]
			val id = if (prior != null) {
				Yaad.notes.update(
					seed.toNote().copy(id = prior.id, createdAt = prior.createdAt, tag = prior.tag),
				)
				prior.id
			} else {
				Yaad.notes.insert(seed.toNote())
			}
			titleToId[seed.title] = id
		}

		return day18Probes.map { seed ->
			val noteId = titleToId[seed.noteTitle]
				?: error("Missing note for probe: ${seed.noteTitle}")
			Probe(seed.question, noteId)
		}
	}

	private data class FullBench(
		val words: ModeBench,
		val meaning: ModeBench,
		val both: ModeBench,
		val failedWords: List<String>,
		val failedMeaning: List<String>,
		val failedBoth: List<String>,
	)

	private suspend fun benchAll(probes: List<Probe>): FullBench {
		val failedWords = mutableListOf<String>()
		val failedMeaning = mutableListOf<String>()
		val failedBoth = mutableListOf<String>()
		lateinit var words: ModeBench
		lateinit var meaning: ModeBench
		lateinit var both: ModeBench

		val wordsTotal = measureTimeMillis {
			words = benchMode(probes, failedWords) { Yaad.index.byWords(it) }
		}
		val meaningTotal = measureTimeMillis {
			meaning = benchMode(probes, failedMeaning) { Yaad.index.byMeaning(it) }
		}
		val bothTotal = measureTimeMillis {
			both = benchMode(probes, failedBoth) { Yaad.index.search(it) }
		}
		val n = probes.size.coerceAtLeast(1)
		return FullBench(
			words = words.copy(msPerSearch = wordsTotal / n),
			meaning = meaning.copy(msPerSearch = meaningTotal / n),
			both = both.copy(msPerSearch = bothTotal / n),
			failedWords = failedWords,
			failedMeaning = failedMeaning,
			failedBoth = failedBoth,
		)
	}

	private suspend fun benchMode(
		probes: List<Probe>,
		failed: MutableList<String>,
		search: suspend (String) -> List<NoteIndex.Hit>,
	): ModeBench {
		failed.clear()
		val found = probes.count { p ->
			val hits = search(p.question).take(5)
			val ok = hits.any { it.noteId == p.noteId }
			if (!ok) failed += p.question
			ok
		}
		return ModeBench(recall = found.toFloat() / probes.size)
	}

	private suspend fun explainFailure(probes: List<Probe>, failedQuestion: String?): String? {
		if (failedQuestion == null) return "No hybrid failures at this chunk size."
		val probe = probes.firstOrNull { it.question == failedQuestion } ?: return null
		val expected = Yaad.notes.byId(probe.noteId)
		val hits = Yaad.index.search(failedQuestion, k = 5)
		val titles = hits.associate { h -> h.noteId to (Yaad.notes.byId(h.noteId)?.title ?: "#${h.noteId}") }
		val top = hits.joinToString("; ") { h ->
			"${titles[h.noteId]} (%.2f, ${h.words}w)".format(h.cosine)
		}
		val seed = day18Probes.firstOrNull { it.question == failedQuestion }
		val kind = seed?.kind ?: "unknown"
		return buildString {
			append("Still fails: “$failedQuestion”. ")
			append("Expected “${expected?.title ?: probe.noteId}” ($kind). ")
			append("Top-5 hybrid: $top. ")
			when (kind) {
				"no_shared_words" ->
					append("Words search can’t help; meaning may confuse nearby household/work notes.")
				"name_or_number" ->
					append("Names/numbers can drown in longer chunks or get beaten by similar bills/invites.")
				else ->
					append("Another note ranked higher on meaning or shared generic words.")
			}
		}
	}

	private fun loadProbes(): List<Probe> {
		val raw = prefs.getString(KEY, null) ?: return emptyList()
		return runCatching {
			val arr = JSONArray(raw)
			List(arr.length()) { i ->
				val obj = arr.getJSONObject(i)
				Probe(obj.getString("question"), obj.getLong("noteId"))
			}
		}.getOrDefault(emptyList())
	}

	private fun saveProbes(probes: List<Probe>) {
		val arr = JSONArray()
		probes.forEach { p ->
			arr.put(JSONObject().put("question", p.question).put("noteId", p.noteId))
		}
		prefs.edit().putString(KEY, arr.toString()).apply()
	}

	companion object {
		private const val KEY = "probes"
	}
}
