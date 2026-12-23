package com.technolifestyle.yaad

import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

fun geminiErrorText(error: Throwable): String =
	listOfNotNull(error.message, error.cause?.message).joinToString(" ").lowercase()

fun isQuotaError(error: Throwable): Boolean {
	val text = geminiErrorText(error)
	return "quota" in text || "resource_exhausted" in text || "rate-limit" in text || "429" in text
}

fun isOverloadedError(error: Throwable): Boolean {
	val text = geminiErrorText(error)
	return "overload" in text ||
		"unavailable" in text ||
		"try again later" in text ||
		"high demand" in text ||
		"503" in text
}

fun aiErrorMessage(error: Throwable): String = when {
	isQuotaError(error) ->
		"Today's Gemini quota for this model is used up. Try the smaller model, or try again tomorrow."
	isOverloadedError(error) ->
		"Gemini is busy right now. Wait a minute and try again."
	else -> error.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(160)
		?: "Could not reach Gemini."
}

suspend fun <T> retryGemini(
	tries: Int = 4,
	firstWaitMs: Long = 2_000,
	block: suspend () -> T,
): T {
	var wait = firstWaitMs
	repeat(tries) { i ->
		try {
			return block()
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			if (!isOverloadedError(e) || i == tries - 1) throw e
			delay(wait.milliseconds)
			wait *= 2
		}
	}
	error("retryGemini")
}
