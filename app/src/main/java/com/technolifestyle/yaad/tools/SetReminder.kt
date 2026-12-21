package com.technolifestyle.yaad.tools

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.technolifestyle.yaad.database.Reminder
import com.technolifestyle.yaad.openTasksDb
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class SetReminder(private val context: Context) : YaadTool {
	override val name = "setReminder"
	override val changesThings = true
	override val declaration = FunctionDeclaration(
		name,
		"Show a notification on this phone at a future date and time. If the time is in the past, refuse and do not invent a new time.",
		mapOf(
			"message" to Schema.string("The reminder text, under 12 words"),
			"when" to Schema.string(
				"Local date and time as YYYY-MM-DDTHH:MM, for example 2026-12-18T09:00"
			),
		),
	)
	
	override fun describe(args: Map<String, JsonElement>) =
		"Remind you: ${args.textOrNull("message")}, at ${
			args.textOrNull("when")?.replace('T', ' ')
		}"
	
	override suspend fun run(args: Map<String, JsonElement>): JsonObject {
		val message = args.text("message")
		val at = runCatching {
			LocalDateTime.parse(args.text("when"))
		}.getOrNull() ?: throw ToolError("when must look like 2026-12-18T09:00")
		
		scheduleReminder(context, message, at)
		return buildJsonObject {
			put("status", "set")
			put("when", at.toString())
		}
	}
}

internal fun reminderWorkName(message: String, at: LocalDateTime) = "reminder $at $message"

/** Call only after approval. Shared by the agent tool and the model-free bill workflow. */
internal suspend fun scheduleReminder(context: Context, message: String, at: LocalDateTime) {
	val wait = Duration.between(LocalDateTime.now(), at)
	if (wait.isNegative) throw ToolError("$at is in the past. It is now ${LocalDateTime.now()}.")
	if (wait.toDays() > 366) throw ToolError("$at is more than a year away. Check the date with the user.")

	val workName = reminderWorkName(message, at)
	val request = OneTimeWorkRequestBuilder<ReminderWorker>()
		.setInitialDelay(wait.toMillis(), TimeUnit.MILLISECONDS)
		.setInputData(workDataOf("message" to message, "workName" to workName))
		.build()
	WorkManager.getInstance(context)
		.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)
		.await()
	openTasksDb(context).reminders().upsert(
		Reminder(message = message, at = at.toString(), workName = workName),
	)
}

class ReminderWorker(context: Context, params: WorkerParameters) :
	CoroutineWorker(context, params) {
	
	@SuppressLint("MissingPermission") // asked for before the first reminder is set
	override suspend fun doWork(): Result {
		val manager = NotificationManagerCompat.from(applicationContext)
		applicationContext.getSystemService(NotificationManager::class.java)
			.createNotificationChannel(
				NotificationChannel(
					"reminders",
					"Reminders",
					NotificationManager.IMPORTANCE_HIGH
				)
			)
		
		if (manager.areNotificationsEnabled()) {
			val note = NotificationCompat.Builder(applicationContext, "reminders")
				.setSmallIcon(android.R.drawable.ic_popup_reminder)
				.setContentTitle("Yaad")
				.setContentText(inputData.getString("message"))
				.setAutoCancel(true)
				.build()
			
			manager.notify(id.hashCode(), note)
		}

		inputData.getString("workName")?.let { workName ->
			openTasksDb(applicationContext).reminders().deleteByWorkName(workName)
		}
		
		return Result.success()
	}
}