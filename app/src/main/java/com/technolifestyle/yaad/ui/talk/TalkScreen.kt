package com.technolifestyle.yaad.ui.talk

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.androidengineers.agent_quickstart_android.config.QuickstartConfig
import com.androidengineers.agent_quickstart_android.ui.ConversationViewModel
import com.technolifestyle.yaad.TalkButton
import com.technolifestyle.yaad.VoiceScreen
import com.technolifestyle.yaad.evals.Suspicion
import com.technolifestyle.yaad.evals.warningApprove
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.tools.YaadTool
import com.technolifestyle.yaad.tools.askOnce
import com.technolifestyle.yaad.ui.goals.ApprovalCard
import com.technolifestyle.yaad.ui.theme.YaadTheme
import kotlinx.coroutines.CancellationException

private const val VOICE_NOTICE = "Your voice, and the notes I look up, are sent to Agora and its AI services. Your notebook stays on this phone."

@Composable
fun TalkScreen(onBack: () -> Unit) {
	val app = LocalContext.current.applicationContext
	val configured = QuickstartConfig.isConfigured
	val prefs = remember { app.getSharedPreferences("talk", Context.MODE_PRIVATE) }
	// Switching providers requires a new decision; declining is distinct from never being asked.
	val key = if (configured) "agora_consent" else "speech_consent"
	var consent by remember(key) {
		mutableStateOf(if (prefs.contains(key)) prefs.getBoolean(key, false) else null)
	}
	val colors = YaadTheme.colors
	Column(Modifier.fillMaxSize().statusBarsPadding()) {
		Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
			IconButton(onClick = onBack) {
				Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.brand)
			}
			Text("Talk", style = MaterialTheme.typography.titleLarge, color = colors.brand)
		}
		if (consent != true) {
			Column(
				Modifier.fillMaxSize(),
				horizontalAlignment = Alignment.CenterHorizontally,
				verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
			) {
				Text("Voice is off", color = colors.muted)
				Button(onClick = { consent = null }) { Text("Review voice privacy") }
			}
			if (consent == null) {
				VoiceNotice(configured) { accepted ->
					prefs.edit { putBoolean(key, accepted) }
					consent = accepted
				}
			}
			return@Column
		}

		val events = remember { mutableStateListOf<String>() }
		val kit = remember { talkTools(app) { events.add(it) } }
		val voice = if (configured) viewModel<ConversationViewModel>() else null
		Box(Modifier.fillMaxWidth().weight(1f)) {
			if (voice != null) VoiceScreen(kit.tools, kit.suspicion, voice, showTopBar = false)
			else PhoneTalk(kit.tools, kit.suspicion)
		}
		if (events.isNotEmpty()) WhatHappened(events)
		if (voice != null) VoiceDiagnosticsPanel(voice.diagnostics)
	}
}

@Composable
private fun VoiceNotice(configured: Boolean, decide: (Boolean) -> Unit) {
	AlertDialog(
		onDismissRequest = { decide(false) },
		title = { Text("Before you talk") },
		text = {
			Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
				if (!configured) {
					Text("This phone uses Android speech services. Your words and matching notes are sent to Gemini for a reply.")
					Text("If you connect an Agora server:", style = MaterialTheme.typography.labelLarge)
				}
				Text(VOICE_NOTICE)
			}
		},
		confirmButton = { Button(onClick = { decide(true) }) { Text("Continue") } },
		dismissButton = { TextButton(onClick = { decide(false) }) { Text("Cancel") } },
	)
}

@Composable
private fun PhoneTalk(tools: List<YaadTool>, suspicion: Suspicion) {
	val gate = remember { ApprovalGate() }
	val runner = remember(tools, suspicion) { ToolRunner(tools, warningApprove(gate, suspicion)) }
	val pending by gate.pending.collectAsStateWithLifecycle()
	var heard by rememberSaveable { mutableStateOf("") }
	var answer by rememberSaveable { mutableStateOf("") }
	var busy by remember { mutableStateOf(false) }
	val colors = YaadTheme.colors
	Column(Modifier.fillMaxSize()) {
		Column(
			modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
			verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			if (heard.isNotEmpty()) Text("You: $heard", color = colors.muted)
			TalkButton { words ->
				heard = words
				answer = ""
				busy = true
				try {
					askOnce(words, runner).ifBlank { "I didn’t get an answer. Please try again." }
				} catch (e: CancellationException) {
					answer = "Reply stopped."
					throw e
				} catch (_: Exception) {
					"I couldn’t finish the reply. Check what happened before trying again."
				} finally {
					busy = false
				}.also { answer = it }
			}
			if (busy && pending == null) {
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
					CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
					Text("Thinking…", color = colors.muted)
				}
			}
			if (answer.isNotEmpty()) Text("Yaad: $answer", color = colors.brand)
		}
		pending?.let { request ->
			ApprovalCard(request, { request.answer.complete(true) }, { request.answer.complete(false) })
		}
	}
}

@Composable
private fun WhatHappened(events: List<String>) {
	val colors = YaadTheme.colors
	val state = rememberLazyListState()
	LaunchedEffect(events.size) { state.scrollToItem(events.lastIndex) }
	HorizontalDivider(color = colors.edge)
	Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
		Text("What happened", style = MaterialTheme.typography.labelLarge, color = colors.brand)
		LazyColumn(state = state, modifier = Modifier.heightIn(max = 84.dp)) {
			items(events) { line ->
				Text(
					line, style = MaterialTheme.typography.bodyMedium, color = colors.muted,
					maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 4.dp),
				)
			}
		}
	}
}
