package com.technolifestyle.yaad.ui.talk

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.agent_quickstart_android.config.QuickstartConfig
import com.technolifestyle.agent_quickstart_android.ui.ConversationScreen
import com.technolifestyle.agent_quickstart_android.ui.ConversationViewModel
import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.agent.Step
import com.technolifestyle.yaad.evals.Suspicion
import com.technolifestyle.yaad.evals.warningApprove
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.tools.YaadTool
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.milliseconds

/** Runs the tools a cloud agent asks for, on this phone, with your Day 19 rules. */
class PhoneBridge(private val server: String, private val runner: ToolRunner) {
	private val http = OkHttpClient.Builder().readTimeout(40, TimeUnit.SECONDS).build()

	suspend fun serve(channel: String) {
		val base = "$server/v1/phone/$channel"
		while (currentCoroutineContext().isActive) {
			try {
				val call = http.ask(Request.Builder().url("$base/next").build()) ?: continue
				val id = call["id"]!!.jsonPrimitive.content
				// One at a time, and never after the agent has given up waiting.
				val result = withTimeoutOrNull(call["msLeft"]!!.jsonPrimitive.long.milliseconds) {
					runner.run(
						FunctionCallPart(
							call["name"]!!.jsonPrimitive.content,
							call["args"]!!.jsonObject,
							id
						)
					)
				} ?: buildJsonObject {
					put(
						"error",
						"The user didn't answer in time. Nothing was changed."
					)
				}
				val body = buildJsonObject { put("id", id); put("result", result) }.toString()
				http.ask(
					Request.Builder().url("$base/result").post(body.toRequestBody(JSON)).build()
				)
			} catch (e: IOException) {
				delay(2_000.milliseconds) // no network or the server restarted: try again
			}
		}
	}

	private companion object {
		val JSON = "application/json".toMediaType()
	}
}

/** Returns the JSON, or null when there is nothing (204). Cancelling stops the request. */
private suspend fun OkHttpClient.ask(request: Request): JsonObject? =
	suspendCancellableCoroutine { wait ->
		val call = newCall(request)
		wait.invokeOnCancellation { call.cancel() }
		call.enqueue(object : Callback {
			override fun onFailure(call: Call, e: IOException) = wait.resumeWithException(e)
			override fun onResponse(call: Call, response: Response) = try {
				val json = response.use {
					if (!it.isSuccessful) throw IOException("Server said ${it.code}")
					if (it.code == 204) null else Json.parseToJsonElement(it.body.string()).jsonObject
				}

				wait.resume(json)
			} catch (e: Exception) {
				wait.resumeWithException(e as? IOException ?: IOException(e))
			}
		})
	}

@Composable
fun VoiceScreen(
	tools: List<YaadTool>,
	suspicion: Suspicion,
	voice: ConversationViewModel = viewModel(),
	showTopBar: Boolean = true,
) {
	val state by voice.uiState.collectAsStateWithLifecycle()
	val gate = remember { ApprovalGate() }
	val bridge =
		remember {
			PhoneBridge(QuickstartConfig.backendBaseUrl, ToolRunner(tools, warningApprove(gate, suspicion)))
		}
	val waiting by gate.pending.collectAsStateWithLifecycle()

	// A stopped Activity can stay composed with a stale channel until the next frame.
	val scope = rememberCoroutineScope()
	LifecycleStartEffect(voice) {
		onStopOrDispose { voice.endConversation() }
	}
	LifecycleStartEffect(state.channelName) {
		val serving = state.channelName?.takeIf { it == voice.uiState.value.channelName }?.let { channel ->
			scope.launch { bridge.serve(channel) }
		}
		onStopOrDispose { serving?.cancel() }
	}

	val askMic =
		rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
			voice.updateMicrophonePermission(ok)
			if (ok) voice.startConversation()
		}
	Box(Modifier.fillMaxSize()) {
		ConversationScreen(
			uiState = state,
			onStartRequested = { askMic.launch(Manifest.permission.RECORD_AUDIO) },
			onEndConversation = voice::endConversation,
			onToggleMicrophone = voice::toggleMicrophone,
			onToggleTheme = voice::toggleTheme,
			onDismissMessages = voice::clearTransientMessages,
			onTextChanged = voice::updateTextDraft,
			onSendText = voice::sendText,
			showTopBar = showTopBar,
		)
		waiting?.let { request ->
			DisposableEffect(request) {
				voice.diagnostics.approvalShown()
				onDispose { voice.diagnostics.approvalClosed() }
			}
			Card(
				Modifier
					.align(Alignment.BottomCenter)
					.safeDrawingPadding()
					.padding(16.dp)
					.fillMaxWidth()
			) {
				Column(Modifier.padding(16.dp)) {
					Text(request.text, style = MaterialTheme.typography.titleMedium)
					Row(Modifier.align(Alignment.End)) {
						TextButton(onClick = { request.answer.complete(false) }) { Text("Don't allow") }
						Button(onClick = { request.answer.complete(true) }) { Text("Allow") }
					}
				}
			}
		}
	}
}

/** Android handles recognition in a separate activity. Keep its result launcher registered on stop. */
@Composable
fun TalkButton(reply: suspend (heard: String) -> String) {
	val context = LocalContext.current
	val scope = rememberCoroutineScope()
	val voice = remember { TextToSpeech(context.applicationContext) {} }
	var turn by remember { mutableStateOf<Job?>(null) }
	var unavailable by remember { mutableStateOf(false) }
	LifecycleStartEffect(voice) {
		onStopOrDispose {
			turn?.cancel()
			voice.stop()
		}
	}
	DisposableEffect(Unit) { onDispose { voice.shutdown() } }

	val listen =
		rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
			val heard =
				result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
			if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) {
				turn = scope.launch {
					try {
						val answer = reply(heard)
						ensureActive()
						voice.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "yaad")
					} finally {
						turn = null
					}
				}
			}
		}
	Button(enabled = turn?.isActive != true, onClick = {
		voice.stop() // a tap interrupts the old answer
		unavailable = false
		try {
			listen.launch(
				Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
					.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
			)
		} catch (_: ActivityNotFoundException) {
			unavailable = true
		}
	}) {
		Icon(Icons.Outlined.Mic, contentDescription = null)
		Text("Talk to Yaad", modifier = Modifier.padding(start = 8.dp))
	}
	if (unavailable) Text("Speech recognition isn’t available on this phone.")
}

/** The last step of an agent run, as something to say. */
fun Step.spoken(): String = when (this) {
	is Step.Answer -> text
	is Step.Stopped -> "I stopped. $why"
	else -> ""
}
// TalkButton { heard -> newAgent(context, tasks, memory, gate, onPlan).run(heard).last().spoken() }
