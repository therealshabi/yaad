package com.technolifestyle.yaad.ui.assistant

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.technolifestyle.yaad.Yaad
import com.technolifestyle.yaad.evals.Suspicion
import com.technolifestyle.yaad.evals.warningApprove
import com.technolifestyle.yaad.openTasksDb
import com.technolifestyle.yaad.tools.AddToCalendar
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.tools.CreateTask
import com.technolifestyle.yaad.tools.SearchNotes
import com.technolifestyle.yaad.tools.SetReminder
import com.technolifestyle.yaad.tools.ToolError
import com.technolifestyle.yaad.tools.ToolRunner
import com.technolifestyle.yaad.tools.YaadTool
import com.technolifestyle.yaad.tools.askOnce
import com.technolifestyle.yaad.tools.textOrNull
import kotlinx.coroutines.Job
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

sealed interface ChatLine {
	data class User(val text: String) : ChatLine
	data class Assistant(val text: String) : ChatLine
	data class Ran(val text: String) : ChatLine
}

data class AssistantUiState(
	val lines: List<ChatLine> = emptyList(),
	val draft: String = "",
	val sending: Boolean = false,
	val error: String? = null,
	val askNotifyPermission: Boolean = false,
	val offerNotifyPermission: Boolean = false,
)

class AssistantViewModel(application: Application) : AndroidViewModel(application) {
	val gate = ApprovalGate()
	private val suspicion = Suspicion()
	
	private val taskDao = openTasksDb(application).tasks()
	private val setReminder = SetReminder(application)
	private val tools: List<YaadTool> = listOf(
		LoggedTool(SearchNotes(suspicion = suspicion), "Searched notes", ::noteRan),
		LoggedTool(CreateTask(taskDao), "Added a task", ::noteRan),
		LoggedTool(setReminder, "Set a reminder", ::noteRan, ::rememberReminder),
		LoggedTool(AddToCalendar(application), "Opened calendar", ::noteRan),
	)
	
	val runner = ToolRunner(tools, warningApprove(gate, suspicion))
	
	private val _ui = MutableStateFlow(AssistantUiState())
	val ui: StateFlow<AssistantUiState> = _ui.asStateFlow()
	
	private var sendJob: Job? = null
	private val prefs = application.getSharedPreferences("assistant", 0)
	private var waitingForNotifyAnswer = false
	private var remindersWillNotShow = false
	private var lastReminderArgs: Map<String, JsonElement>? = null
	
	fun onDraftChange(value: String) {
		_ui.update { it.copy(draft = value) }
	}
	
	fun send(message: String = _ui.value.draft) {
		val text = message.trim()
		if (text.isEmpty() || _ui.value.sending || gate.pending.value != null) return
		_ui.update {
			it.copy(
				lines = it.lines + ChatLine.User(text),
				draft = "",
				sending = true,
				error = null,
				offerNotifyPermission = false,
			)
		}
		
		sendJob = viewModelScope.launch {
			try {
				Yaad.index.catchUp()
				val reply = askOnce(text, runner)
				val blocked = remindersWillNotShow
				remindersWillNotShow = false
				val shown = if (blocked) NOTIFY_DENIED else reply.ifBlank { "No reply." }
				_ui.update {
					it.copy(
						lines = it.lines + ChatLine.Assistant(shown),
						sending = false,
						offerNotifyPermission = blocked,
					)
				}
			} catch (e: Exception) {
				remindersWillNotShow = false
				_ui.update {
					it.copy(
						sending = false,
						error = e.message ?: "Could not reach the assistant.",
					)
				}
			}
		}
	}
	
	fun allow() {
		val request = gate.pending.value ?: return
		if (request.text.startsWith("Remind you:") && shouldAskNotifications()) {
			waitingForNotifyAnswer = true
			prefs.edit().putBoolean(PREF_ASKED_NOTIFY, true).apply()
			_ui.update { it.copy(askNotifyPermission = true) }
			return
		}
		if (request.text.startsWith("Remind you:") && notificationsDenied()) {
			remindersWillNotShow = true
		}
		request.answer.complete(true)
	}
	
	fun deny() {
		waitingForNotifyAnswer = false
		gate.pending.value?.answer?.complete(false)
	}
	
	fun onNotificationPermission(granted: Boolean) {
		_ui.update { it.copy(askNotifyPermission = false) }
		if (waitingForNotifyAnswer) {
			waitingForNotifyAnswer = false
			if (!granted) remindersWillNotShow = true
			gate.pending.value?.answer?.complete(true)
			return
		}
		if (granted) retryReminder()
	}
	
	fun requestNotifyPermission() {
		if (notificationsGranted()) {
			retryReminder()
			return
		}
		_ui.update { it.copy(askNotifyPermission = true) }
	}
	
	fun onReturnedToAssistant() {
		if (_ui.value.offerNotifyPermission && notificationsGranted()) retryReminder()
	}
	
	private fun retryReminder() {
		val args = lastReminderArgs
		_ui.update { it.copy(offerNotifyPermission = false, sending = true) }
		viewModelScope.launch {
			val reply = if (args == null) {
				"Notifications are on. Ask again to set the reminder."
			} else {
				try {
					setReminder.run(args)
					noteRan("Set a reminder")
					reminderSetMessage(args)
				} catch (e: ToolError) {
					e.message ?: "Ask again to set the reminder."
				} catch (_: Exception) {
					"Could not set the reminder. Ask again."
				}
			}
			_ui.update {
				it.copy(
					lines = it.lines + ChatLine.Assistant(reply),
					sending = false,
				)
			}
		}
	}
	
	private fun rememberReminder(args: Map<String, JsonElement>) {
		lastReminderArgs = args.toMap()
	}
	
	private fun reminderSetMessage(args: Map<String, JsonElement>): String {
		val title = args.textOrNull("message") ?: "your reminder"
		val at = args.textOrNull("when")
			?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
		val whenText =
			at?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
		return if (whenText != null) {
			"Reminder set for $whenText: $title. You can view it in Tasks."
		} else {
			"Reminder set: $title. You can view it in Tasks."
		}
	}
	
	private fun shouldAskNotifications(): Boolean {
		if (Build.VERSION.SDK_INT < 33) return false
		if (notificationsGranted()) return false
		return !prefs.getBoolean(PREF_ASKED_NOTIFY, false)
	}
	
	private fun notificationsDenied(): Boolean {
		return Build.VERSION.SDK_INT >= 33 && !notificationsGranted()
	}
	
	private fun notificationsGranted(): Boolean =
		Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(
			getApplication(),
			Manifest.permission.POST_NOTIFICATIONS,
		) == PackageManager.PERMISSION_GRANTED
	
	private fun noteRan(label: String) {
		_ui.update { it.copy(lines = it.lines + ChatLine.Ran(label)) }
	}
	
	private companion object {
		const val PREF_ASKED_NOTIFY = "asked_notify"
		const val NOTIFY_DENIED = "Reminders won't show until notifications are allowed."
	}
}

private class LoggedTool(
	private val inner: YaadTool,
	private val ranLabel: String,
	private val onRan: (String) -> Unit,
	private val onReminder: ((Map<String, JsonElement>) -> Unit)? = null,
) : YaadTool {
	override val name get() = inner.name
	override val changesThings get() = inner.changesThings
	override val declaration get() = inner.declaration
	override fun describe(args: Map<String, JsonElement>) = inner.describe(args)
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		onReminder?.invoke(args)
		val result = inner.run(args)
		onRan(ranLabel)
		return result
	}
}
