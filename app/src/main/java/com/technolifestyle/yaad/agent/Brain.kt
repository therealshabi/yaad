package com.technolifestyle.yaad.agent

import com.google.firebase.ai.Chat
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.retryGemini

data class Turn(val text: String?, val calls: List<FunctionCallPart>, val tokens: Int)

/** The loop talks to this, so you can test it with a fake brain and no network. */
fun interface Brain {
	suspend fun send(message: Content): Turn
}

class GeminiBrain(private val chat: Chat) : Brain {
	
	override suspend fun send(message: Content): Turn {
		val reply = retryGemini { chat.sendMessage(message) }
		return Turn(reply.text, reply.functionCalls, reply.usageMetadata?.totalTokenCount ?: 0)
	}
}