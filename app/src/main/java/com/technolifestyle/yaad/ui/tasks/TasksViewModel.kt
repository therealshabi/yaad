package com.technolifestyle.yaad.ui.tasks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.technolifestyle.yaad.database.Reminder
import com.technolifestyle.yaad.database.Task
import com.technolifestyle.yaad.openTasksDb
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TasksViewModel(application: Application) : AndroidViewModel(application) {
	private val db = openTasksDb(application)
	private val dao = db.tasks()
	private val remindersDao = db.reminders()

	val tasks: StateFlow<List<Task>> = dao.all()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	val reminders: StateFlow<List<Reminder>> = remindersDao.all()
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

	fun setDone(task: Task, done: Boolean) {
		viewModelScope.launch { dao.setDone(task.id, done) }
	}

	fun cancelReminder(reminder: Reminder) {
		viewModelScope.launch {
			WorkManager.getInstance(getApplication()).cancelUniqueWork(reminder.workName)
			remindersDao.delete(reminder.id)
		}
	}
}
