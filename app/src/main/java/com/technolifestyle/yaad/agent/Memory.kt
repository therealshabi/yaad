package com.technolifestyle.yaad.agent

import android.content.Context
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.technolifestyle.yaad.strings
import com.technolifestyle.yaad.tools.YaadTool
import com.technolifestyle.yaad.tools.text
import com.technolifestyle.yaad.tools.textOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray

class Memory(context: Context) {
	private val prefs = context.getSharedPreferences("memory", Context.MODE_PRIVATE)
	
	fun facts(): List<String> = JSONArray(prefs.getString("facts", "[]")).strings()
	fun forget(fact: String) = save(facts() - fact)
	fun add(fact: String) = save((facts() - fact + fact).takeLast(20)) // keep the newest 20
	
	private fun save(facts: List<String>) =
		prefs.edit().putString("facts", JSONArray(facts).toString()).apply()
}

class Remember(private val memory: Memory) : YaadTool {
	override val name = "remember"
	override val changesThings = true // the user sees and approves every memory
	override val declaration = FunctionDeclaration(
		name,
		"Save one lasting fact or preference about the user, like \"prefers reminders at 8 am\". " +
				"Not for tasks, dates or anything already in the notes.",
		mapOf("fact" to Schema.string("One short sentence")),
	)
	override fun describe(args: Map<String, JsonElement>) = "Remember: ${args.textOrNull("fact")}"
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		memory.add(args.text("fact").take(200))
		return buildJsonObject { put("status", "saved") }
	}
}