package com.technolifestyle.yaad

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class EngineSide(
	val ms: Long,
	val text: String,
	val title: String? = null,
	val date: String? = null,
	val amount: Double? = null,
	val todos: String? = null,
	val kind: String? = null,
	val readable: Boolean? = null,
	val understands: String,
)

data class EngineCompareResult(
	val label: String,
	val mlKit: EngineSide,
	val gemini: EngineSide,
)

private val mlKitRecognizer by lazy {
	TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
}

suspend fun recognizeTextMlKit(photo: Bitmap): Pair<String, Long> {
	val start = System.nanoTime()
	val result = mlKitRecognizer
		.process(InputImage.fromBitmap(photo, 0))
		.await()
	val ms = (System.nanoTime() - start) / 1_000_000
	return result.text.trim() to ms
}

/**
 * Run ML Kit OCR and Gemini note-reading on the same photos (up to three).
 * Compares speed, raw text vs structured fields, and what each engine “understands.”
 */
suspend fun compareEngines(context: Context, uris: List<Uri>): List<EngineCompareResult> {
	require(uris.isNotEmpty()) { "Pick at least one photo." }
	return uris.take(3).mapIndexed { index, uri ->
		val photo = loadPhoto(context, uri)
		val (mlText, mlMs) = recognizeTextMlKit(photo)

		val geminiStart = System.nanoTime()
		val geminiJson = askAboutPhoto(photo).text.orEmpty()
		val geminiMs = (System.nanoTime() - geminiStart) / 1_000_000
		val parsed = runCatching { parseNote(geminiJson, null) }.getOrNull()

		val geminiSide = when (parsed) {
			is PhotoResult.Read -> EngineSide(
				ms = geminiMs,
				text = parsed.note.text,
				title = parsed.note.title,
				date = parsed.note.date,
				amount = parsed.note.amount,
				todos = parsed.note.todos.takeIf { it.isNotBlank() },
				kind = parsed.note.kind,
				readable = true,
				understands = buildString {
					append("Structured note (${parsed.note.kind})")
					if (parsed.note.date != null) append(", date")
					if (parsed.note.amount != null) append(", amount")
					if (parsed.note.todos.isNotBlank()) append(", to-dos")
					if (parsed.unsure.isNotEmpty()) {
						append("; unsure: ")
						append(parsed.unsure.joinToString(", "))
					}
				},
			)

			PhotoResult.Unreadable -> EngineSide(
				ms = geminiMs,
				text = "",
				readable = false,
				understands = "Said the photo is unreadable",
			)

			null -> EngineSide(
				ms = geminiMs,
				text = geminiJson,
				understands = "Returned JSON that could not be parsed",
			)
		}

		EngineCompareResult(
			label = "Photo ${index + 1}",
			mlKit = EngineSide(
				ms = mlMs,
				text = mlText,
				understands = if (mlText.isBlank()) {
					"No text found (OCR only, no structure)"
				} else {
					"Raw text only — no kind, date, amount, or to-dos"
				},
			),
			gemini = geminiSide,
		)
	}
}
