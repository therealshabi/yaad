package com.technolifestyle.yaad.agent

import com.google.firebase.ai.Chat
import com.google.firebase.ai.type.Content
import com.technolifestyle.yaad.budgeting.CostMeter
import com.technolifestyle.yaad.budgeting.cost

/** Day 20's GeminiBrain, now with a budget. The agent resends its history every step, so this is where caching pays. */
class MeteredGeminiBrain(
	private val chat: Chat,
	private val meter: CostMeter,
	private val enforce: Boolean = false,
) : Brain {
	
	override suspend fun send(message: Content): Turn {
		if (enforce) meter.check()
		val reply = chat.sendMessage(message)
		val usage = reply.usageMetadata
		usage?.let { meter.record(it.cost("agent", "gemini-3.5-flash-lite")) }
		return Turn(reply.text, reply.functionCalls, usage?.totalTokenCount ?: 0)
	}
}