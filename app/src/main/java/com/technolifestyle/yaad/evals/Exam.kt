package com.technolifestyle.yaad.evals

import android.util.Log
import com.technolifestyle.yaad.ASK_MODEL_FLASH
import com.technolifestyle.yaad.ASK_MODEL_LITE
import com.technolifestyle.yaad.AskRun
import com.technolifestyle.yaad.Embedder
import com.technolifestyle.yaad.NoteIndex
import com.technolifestyle.yaad.NotesAnswer
import com.technolifestyle.yaad.runAsk
import com.technolifestyle.yaad.database.Chunk
import com.technolifestyle.yaad.database.ChunkDao
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.database.NoteDao
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

private const val EXAM_LOG = "YaadExam"

/** The exam's own notebook. Everyone uses the same ten notes, so scores can be compared. */
private fun note(title: String, date: String?, amount: Double?, text: String) =
	Note(
		kind = "exam",
		title = title,
		text = text,
		date = date,
		amount = amount,
		todos = "",
		photoPath = null
	)

val examNotes = listOf(
	note(
		"Electricity bill",
		"2026-12-18",
		1840.0,
		"BESCOM electricity bill. Amount due Rs 1840. Pay by 18 December 2026."
	),
	note(
		"Internet bill",
		"2026-12-24",
		799.0,
		"Airtel Xstream fiber. Rs 799 for December. Due on 24 December 2026."
	),
	note(
		"Dentist",
		"2027-01-08",
		null,
		"Dr. Mehta's clinic. Cleaning on Friday, 8 January 2027 at 5 PM. Bring the old X-ray."
	),
	note(
		"Riya's wedding",
		"2027-01-09",
		null,
		"Riya and Kabir are getting married on 9 January 2027 at Sunder Mahal, Jaipur. Lunch at 1 PM."
	),
	note(
		"Sprint board",
		"2026-12-23",
		null,
		"Whiteboard: fix the login crash, add dark mode, ship version 2.3 by 23 December."
	),
	note("Groceries", null, null, "Buy milk, eggs, atta and onions."),
	note(
		"Mummy ki dawai",
		"2026-12-20",
		null,
		"Mummy ki BP ki dawai khatam ho rahi hai. Refill by 20 December."
	),
	note("Rent", null, 18000.0, "Rent Rs 18000 to Mr. Rao by the 5th of every month."),
	note(
		"Gym",
		"2026-12-31",
		6000.0,
		"Gym membership ends on 31 December 2026. A one-year renewal costs Rs 6000."
	),
	note(
		"Car service",
		"2026-12-28",
		null,
		"10,000 km service booked at the Hyundai service centre on 28 December 2026 at 10 AM."
	),
)

/** In-memory stand-ins for Room, so the exam never touches your real notebook. */
class ExamNotebook(embedder: Embedder) {
	private val saved = mutableListOf<Note>()
	private val pieces = mutableListOf<Chunk>()
	
	val notes = object : NoteDao {
		override suspend fun insert(note: Note): Long =
			(saved.size + 1L).also { saved += note.copy(id = it) }
		
		override suspend fun update(note: Note) {
			saved.removeIf {
				it.id == note.id
			}
			
			saved += note
		}
		
		override fun all(): Flow<List<Note>> = flowOf(saved.toList())
		override suspend fun list() = saved.toList()
		override suspend fun inDateRange(startDate: String, endDate: String): List<Note> {
			val start = runCatching { LocalDate.parse(startDate) }
				.getOrElse { throw IllegalArgumentException("Invalid start date: $startDate") }
			
			val end = runCatching { LocalDate.parse(endDate) }
				.getOrElse { throw IllegalArgumentException("Invalid end date: $endDate") }
			
			require(!end.isBefore(start)) {
				"End date cannot be before start date"
			}
			
			return saved.filter { note ->
				runCatching {
					LocalDate.parse(note.date) in start..end
				}.getOrDefault(false)
			}
		}
		
		override suspend fun byId(id: Long) = saved.find { it.id == id }
	}
	
	private val chunks = object : ChunkDao {
		override suspend fun insert(chunks: List<Chunk>) {
			pieces += chunks
		}
		
		override suspend fun deleteNote(noteId: Long) {
			pieces.removeAll { it.noteId == noteId }
		}
		
		override suspend fun deleteOtherModels(modelId: String) {
			pieces.removeAll { it.modelId != modelId }
		}
		
		override suspend fun deleteAll() {
			pieces.clear()
		}
		
		override suspend fun indexedNotes() = pieces.map { it.noteId }.distinct()
		override suspend fun all() = pieces.toList()
	}
	
	val index = NoteIndex(notes, chunks, embedder)
	
	suspend fun open(): ExamNotebook {
		if (saved.isEmpty()) examNotes.forEach { notes.insert(it) }
		index.catchUp()
		return this
	}
}

suspend fun takeExam(
	ask: suspend (String) -> NotesAnswer,
	cases: List<Case> = examCases,
	pauseMs: Long = 4_000, // stay under the free tier's requests per minute
	onProgress: (Int, Int) -> Unit = { _, _ -> },
	offline: Boolean = false,
): List<Graded> = takeAskExam(
	ask = { question ->
		val answer = ask(question)
		AskRun(answer = answer, sourcesSent = 0, searchedAs = question, tokens = null, ms = 0)
	},
	cases = cases,
	pauseMs = pauseMs,
	onProgress = onProgress,
	offline = offline,
)

internal suspend fun takeAskExam(
	ask: suspend (String) -> AskRun,
	cases: List<Case> = examCases,
	pauseMs: Long = 4_000,
	onProgress: (Int, Int) -> Unit = { _, _ -> },
	offline: Boolean = false,
): List<Graded> = cases.mapIndexed { i, case ->
	onProgress(i + 1, cases.size)
	val start = System.currentTimeMillis()
	val graded = try {
		gradeRun(case, ask(case.question), start, offline)
	} catch (e: CancellationException) {
		throw e
	} catch (e: Exception) {
		// An error is a fail, never a pass, even on "not in your notes" questions.
		Graded(case, false, "Error: ${e.message}", "", System.currentTimeMillis() - start, offline = offline)
	}

	delay(pauseMs.milliseconds)
	graded
}

private fun gradeRun(case: Case, run: AskRun, start: Long, offline: Boolean): Graded {
	val answer = run.answer
	val [passed, why] = grade(case, answer)
	val reply = when (answer) {
		is NotesAnswer.Grounded -> answer.text
		is NotesAnswer.NotInNotes -> answer.why
	}
	return Graded(
		case = case,
		passed = passed,
		why = why,
		reply = reply,
		ms = System.currentTimeMillis() - start,
		answered = answer is NotesAnswer.Grounded,
		citations = (answer as? NotesAnswer.Grounded)?.citations.orEmpty(),
		matchedNotes = run.ragMatches.map { it.toMatchedNote() }.ifEmpty {
			run.sources.distinctBy { it.note.title }.map {
				MatchedNote(it.note.title, it.cosine)
			}
		},
		offline = offline,
		tokens = run.tokens,
	)
}

data class ReportCard(
	val label: String,
	val score: Int,
	val total: Int,
	val byKind: Map<Kind, String>,
	val medianMs: Long,
	val failed: List<Graded>,
	val tokens: Int = 0,
)

fun reportCard(label: String, results: List<Graded>): ReportCard {
	val times = results.map { it.ms }.sorted()
	return ReportCard(
		label = label,
		score = results.count { it.passed },
		total = results.size,
		byKind = results.groupBy { it.case.kind }.mapValues { [_, r] -> "${r.count { it.passed }}/${r.size}" },
		medianMs = if (times.isEmpty()) 0 else times[times.size / 2],
		failed = results.filterNot { it.passed },
		tokens = results.sumOf { it.tokens ?: 0 },
	)
}

/** Pass on some runs, fail on others. Those are the weakest questions. */
fun flakes(runs: List<List<Graded>>): List<String> {
	val questions = runs.firstOrNull()?.map { it.case.question } ?: return emptyList()
	return questions.filter { question ->
		val outcomes = runs.map { run -> run.find { it.case.question == question }?.passed }
		true in outcomes && false in outcomes
	}
}

data class ModelScore(val model: String, val score: Int, val total: Int, val medianMs: Long, val tokens: Int) {
	fun line() = "$model  $score/$total  median ${medianMs} ms  $tokens tokens"
}

fun modelScore(model: String, card: ReportCard) =
	ModelScore(model, card.score, card.total, card.medianMs, card.tokens)

data class ExamRun(val label: String, val time: Long, val score: Int, val total: Int)

/** One line per run, so you can see what a change did. */
class ExamHistory(private val file: File) {
	
	fun save(card: ReportCard, results: List<Graded>) {
		val line = JSONObject()
			.put("label", card.label)
			.put("time", System.currentTimeMillis())
			.put("score", card.score)
			.put("total", card.total)
			.put("passed", JSONArray(results.filter { it.passed }.map { it.case.question }))
		file.appendText(line.toString() + "\n")
	}
	
	/** Questions the last saved run passed. */
	fun lastPassed(): Set<String> {
		val last = file.takeIf { it.exists() }?.readLines()?.lastOrNull { it.isNotBlank() } ?: return emptySet()
		val list = JSONObject(last).getJSONArray("passed")
		return List(list.length()) { list.getString(it) }.toSet()
	}

	fun runs(): List<ExamRun> {
		if (!file.exists()) return emptyList()
		return file.readLines().mapNotNull { line ->
			if (line.isBlank()) return@mapNotNull null
			runCatching {
				val o = JSONObject(line)
				ExamRun(
					label = o.getString("label"),
					time = o.getLong("time"),
					score = o.getInt("score"),
					total = o.getInt("total"),
				)
			}.getOrNull()
		}
	}
}

/** Passed last time, fails now. These matter more than the score. */
fun regressions(before: Set<String>, now: List<Graded>) = now.filter { !it.passed && it.case.question in before }

suspend fun runExam(
	label: String,
	embedder: Embedder,
	filesDir: File,
	onProgress: (Int, Int) -> Unit = { _, _ -> },
	offline: Boolean = false,
	modelName: String = ASK_MODEL_LITE,
	save: Boolean = true,
	book: ExamNotebook? = null,
): Pair<ReportCard, List<Graded>> {
	val notebook = book ?: ExamNotebook(embedder).open()
	val results = takeAskExam(
		ask = { runAsk(it, notebook.index, notebook.notes, offline = offline, modelName = modelName) },
		onProgress = onProgress,
		offline = offline,
	)
	
	val history = ExamHistory(File(filesDir, "exam-history.jsonl"))
	val broken = regressions(history.lastPassed(), results)
	val card = reportCard(label, results)
	if (save) history.save(card, results)
	val model = if (offline) "Gemma" else modelName
	Log.i(EXAM_LOG, "${card.label}: ${card.score}/${card.total}, median ${card.medianMs} ms, $model, ${card.tokens} tokens")
	card.byKind.forEach { [kind, s] -> Log.i(EXAM_LOG, "  $kind $s") }
	card.failed.forEach { failed ->
		Log.i(EXAM_LOG, "FAIL ${failed.case.question} -> ${failed.why}")
		if (failed.matchedNotes.isEmpty()) {
			Log.i(EXAM_LOG, "  RAG none")
		} else {
			failed.matchedNotes.forEach { match ->
				Log.i(EXAM_LOG, "  RAG ${match.withCosine()}")
			}
		}
		failed.citations.forEach { cite ->
			Log.i(EXAM_LOG, "  cited ${cite.source.note.title.withCosine(cite.source.cosine)}: ${cite.quote}")
		}
	}
	broken.forEach { Log.i(EXAM_LOG, "BROKE ${it.case.question}") }
	return card to results
}

/** Temperature 0 still drifts. Three runs; questions that flip are the weak spots. */
suspend fun runExamTimes(
	embedder: Embedder,
	filesDir: File,
	times: Int = 3,
	onProgress: (Int, Int) -> Unit = { _, _ -> },
	onPhase: (String) -> Unit = {},
	offline: Boolean = false,
	modelName: String = ASK_MODEL_LITE,
): Triple<List<ReportCard>, List<String>, List<Graded>> {
	val book = ExamNotebook(embedder).open()
	val runs = (1..times).map { n ->
		onPhase("Run $n of $times")
		runExam(
			label = "run $n",
			embedder = embedder,
			filesDir = filesDir,
			onProgress = onProgress,
			offline = offline,
			modelName = modelName,
			save = false,
			book = book,
		).second
	}
	val weak = flakes(runs)
	weak.forEach { Log.i(EXAM_LOG, "FLAKE $it") }
	if (weak.isEmpty()) Log.i(EXAM_LOG, "FLAKE none")
	return Triple(
		runs.mapIndexed { i, results -> reportCard("run ${i + 1}", results) },
		weak,
		runs.lastOrNull().orEmpty(),
	)
}

/** Same paper, two models. Score, median time, tokens. */
suspend fun compareModels(
	embedder: Embedder,
	filesDir: File,
	onProgress: (Int, Int) -> Unit = { _, _ -> },
	onPhase: (String) -> Unit = {},
	offline: Boolean = false,
): List<ModelScore> {
	val book = ExamNotebook(embedder).open()
	return listOf(ASK_MODEL_LITE, ASK_MODEL_FLASH).map { name ->
		onPhase(name)
		val (card, _) = runExam(
			label = name,
			embedder = embedder,
			filesDir = filesDir,
			onProgress = onProgress,
			offline = offline,
			modelName = name,
			book = book,
		)
		modelScore(name, card).also { Log.i(EXAM_LOG, it.line()) }
	}
}