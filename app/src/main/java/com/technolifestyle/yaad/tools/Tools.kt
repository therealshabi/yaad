package com.technolifestyle.yaad.tools

import com.google.firebase.ai.type.FunctionDeclaration
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

interface YaadTool {
	val name: String
	val changesThings: Boolean // true: ask the user first
	val declaration: FunctionDeclaration // what the model sees
	fun describe(args: Map<String, JsonElement>): String //what the user sees
	suspend fun run(args: Map<String, JsonElement>): JsonObject
}

/** A message the model can read and act on, like "when
must be in the future".*/
class ToolError(message: String) : Exception(message)

fun Map<String, JsonElement>.textOrNull(key: String): String? =
	(this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf {
		it.isNotEmpty()
	}

fun Map<String, JsonElement>.text(key: String): String =
	textOrNull(key) ?: throw ToolError("Missing \"$key\". Ask the user for it.")