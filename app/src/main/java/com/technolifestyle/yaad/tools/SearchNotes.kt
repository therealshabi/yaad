package com.technolifestyle.yaad.tools

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.technolifestyle.yaad.Source
import com.technolifestyle.yaad.evals.Suspicion
import com.technolifestyle.yaad.evals.looksLikeOrders
import com.technolifestyle.yaad.evals.redactOrders
import com.technolifestyle.yaad.gather
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

class SearchNotes(
	private val find: suspend (String) -> List<Source> = { gather(it) },
	val suspicion: Suspicion = Suspicion(),
	private val prepareIndex: suspend () -> Unit = {},
) : YaadTool {
	override val name = "searchNotes"
	override val changesThings = false
	override val declaration = FunctionDeclaration(
		name,
		"Search the user's saved notes by meaning. Use it for any question about bills, invites," + "dates, plans or anything the user may have saved. Returns up to 5 matching pieces.",
		mapOf(
			"query" to Schema.string(
				"What to look for, for example : electricity bill due date"
			)
		),
	)
	
	override fun describe(args: Map<String, JsonElement>) =
		"Search notes for \"${args.textOrNull("query")}\""
	
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val query = args.text("query")
		prepareIndex()
		val sources = find(query)
		if (sources.any { looksLikeOrders("${it.note.title} ${it.text}") }) {
			suspicion.reason = "a note that looks like it gives orders"
		}
		
		return buildJsonObject {
			putJsonArray("results") {
				sources.forEach { s ->
					addJsonObject {
						put("title", s.note.title)
						put("date", s.note.date)
						put("text", redactOrders(s.note.title, "${s.note.text} ${s.text}", s.note.date, s.note.amount))
					}
				}
			}
			
			if (sources.isEmpty()) put("message", "No matching notes.")
		}
	}
}