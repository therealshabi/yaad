package com.technolifestyle.yaad.agent

import android.content.Context
import androidx.work.WorkManager
import com.google.firebase.ai.type.FunctionCallPart
import com.technolifestyle.yaad.database.TaskDao
import com.technolifestyle.yaad.openTasksDb
import com.technolifestyle.yaad.tools.reminderWorkName
import com.technolifestyle.yaad.tools.textOrNull
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first

internal suspend fun changeExists(context: Context, tasks: TaskDao, memory: Memory, call: FunctionCallPart): Boolean {
	val args = call.args
	return when (call.name) {
		"createTask" -> tasks.all().first().any {
			it.title == args.textOrNull("title") && it.due == args.textOrNull("due")
		}
		"remember" -> args.textOrNull("fact")?.take(200) in memory.facts()
		"setReminder" -> {
			val message = args.textOrNull("message") ?: return false
			val time = args.textOrNull("when") ?: return false
			val at = runCatching { LocalDateTime.parse(time) }.getOrNull() ?: return false
			reminderExists(context, BillReminder(message, at))
		}
		else -> false
	}
}

internal suspend fun reminderExists(context: Context, reminder: BillReminder): Boolean {
	val name = reminderWorkName(reminder.message, reminder.at)
	return openTasksDb(context).reminders().all().first().any { it.workName == name } || WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(name).first().any { !it.state.isFinished }
	// The process may have died after enqueueUniqueWork but before the Room insert.
}
