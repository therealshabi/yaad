package com.technolifestyle.yaad

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.technolifestyle.yaad.evals.citeable
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

const val LOCAL_ASK_MODEL_FILE = "gemma.litertlm"

private val GREEDY = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1)

fun localAskModelFile(context: Context): File? {
	val dir = context.getExternalFilesDir(null) ?: return null
	val named = File(dir, LOCAL_ASK_MODEL_FILE)
	if (named.isFile) return named
	return dir.listFiles()
		?.filter { it.isFile && it.extension.equals("litertlm", true) }
		?.filterNot { it.name.contains("embedding", ignoreCase = true) }
		?.minByOrNull { it.length() }
}

fun hasLocalAskModel(context: Context): Boolean = localAskModelFile(context) != null

class LocalAsk(private val context: Context) {
	private val lock = Mutex()
	private var engine: Engine? = null
	private var loadedPath: String? = null

	suspend fun generate(prompt: String, system: String): String = lock.withLock {
		withContext(Dispatchers.IO) {
			val model = localAskModelFile(context)
				?: error("Put gemma.litertlm in the app’s files folder first.")
			ensureEngine(model)
			val chat = checkNotNull(engine).createConversation(
				ConversationConfig(
					systemInstruction = Contents.of(system),
					samplerConfig = GREEDY,
				)
			)
			try {
				val out = StringBuilder()
				chat.sendMessageAsync(prompt).collect { piece -> out.append(piece.toString()) }
				out.toString()
			} finally {
				chat.close()
			}
		}
	}

	private fun ensureEngine(model: File) {
		if (engine != null && loadedPath == model.path) return
		engine?.close()
		engine = null
		for (choice in listOf(Backend.GPU(), Backend.CPU())) {
			val candidate = Engine(
				EngineConfig(
					modelPath = model.path,
					backend = choice,
					cacheDir = context.cacheDir.path,
				)
			)
			try {
				candidate.initialize()
				engine = candidate
				loadedPath = model.path
				return
			} catch (_: Exception) {
				candidate.close()
			}
		}
		error("The on-device Gemma model didn't load.")
	}

	fun close() {
		engine?.close()
		engine = null
		loadedPath = null
	}
}

private var localAsk: LocalAsk? = null

fun openLocalAsk(context: Context): LocalAsk {
	localAsk?.let { return it }
	return synchronized(Yaad) {
		localAsk ?: LocalAsk(context.applicationContext).also { localAsk = it }
	}
}

suspend fun askLocalNotes(prompt: String): String {
	val app = YaadAppContext.get()
	return openLocalAsk(app).generate(
		prompt = prompt + "\n\n" + PLAIN_ANSWER_RULES,
		system = NOTES_SYSTEM.trimIndent() + "\n" + PLAIN_ANSWER_RULES,
	)
}

suspend fun rewriteFollowUpOffline(followUp: String, last: LastAsk): String {
	val app = YaadAppContext.get()
	val raw = openLocalAsk(app).generate(
		prompt = """
			Last question: ${last.question}
			Last answer: ${last.answer}
			Follow-up: $followUp
			Rewrite the follow-up as one standalone question. Return only that question.
		""".trimIndent(),
		system = "Rewrite follow-up questions. Return only the rewritten question.",
	)
	return raw.lineSequence().map { it.trim().trim('"', '\'') }.firstOrNull { it.isNotEmpty() }
		?: followUp
}

const val PLAIN_ANSWER_RULES = """
Reply in plain text with exactly these lines:
FOUND: yes or no
ANSWER: one to three short sentences
SOURCES: the source numbers, like 1 or 1,2
QUOTES: exact words from those sources, under 20 words each
If the sources do not mention the topic, FOUND must be no.
If they mention the person or event, FOUND must be yes even when the question adds a place the notes never wrote. Answer with the notes. Do not repeat that extra place.
"""

data class ParsedPlainAnswer(val answer: NotesAnswer, val followedRules: Boolean)

fun parsePlainAnswer(raw: String, sources: List<Source>): ParsedPlainAnswer {
	val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
	fun field(name: String): String? =
		lines.firstOrNull { it.startsWith("$name:", ignoreCase = true) }
			?.substringAfter(':')
			?.trim()

	val foundRaw = field("FOUND")?.lowercase()
	val answerText = field("ANSWER").orEmpty()
	val sourcesRaw = field("SOURCES").orEmpty()
	val quotesRaw = field("QUOTES").orEmpty()
	val hasShape = foundRaw in setOf("yes", "no") && answerText.isNotEmpty()
	if (!hasShape) {
		return ParsedPlainAnswer(
			NotesAnswer.NotInNotes("The on-device model did not follow the answer rules."),
			followedRules = false,
		)
	}
	if (foundRaw == "no") {
		return ParsedPlainAnswer(
			NotesAnswer.NotInNotes("Your notes don't answer this."),
			followedRules = true,
		)
	}

	val numbers = Regex("\\d+").findAll(sourcesRaw).map { it.value.toInt() }.toList()
	val quotes = quotesRaw.split(';', '|').map { it.trim().trim('"', '“', '”') }.filter { it.isNotEmpty() }
	val citations = numbers.mapIndexedNotNull { index, number ->
		val source = sources.find { it.number == number } ?: return@mapIndexedNotNull null
		val quote = quotes.getOrNull(index) ?: quotes.firstOrNull().orEmpty()
		val haystack = citeable(source).plainForCheck()
		val inSource = quote.plainForCheck().let { it.isNotEmpty() && it in haystack }
		if (inSource) Citation(source, quote) else null
	}
	val followed = numbers.isNotEmpty() && citations.size == numbers.size && quotes.isNotEmpty()
	val answer = if (citations.isEmpty()) {
		NotesAnswer.NotInNotes("The answer had no source I could check.")
	} else {
		NotesAnswer.Grounded(answerText, citations)
	}
	return ParsedPlainAnswer(answer, followedRules = followed)
}

private fun String.plainForCheck() =
	lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ").trim()

/** Tiny holder so LocalAsk can find a Context without threading it through every call. */
object YaadAppContext {
	@Volatile
	private var app: Context? = null

	fun set(context: Context) {
		app = context.applicationContext
	}

	fun get(): Context = checkNotNull(app) { "Yaad.init first." }
}
