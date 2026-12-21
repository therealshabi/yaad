package com.technolifestyle.yaad.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks", indices = [Index("title", unique = true)])
data class Task(
	@PrimaryKey(autoGenerate = true) val id: Long = 0,
	val title: String,
	val due: String?,
	val done: Boolean = false,
)

@Dao
interface TaskDao {
	/** Returns -1 if a task with this title already exists.
	 */
	@Insert(onConflict = OnConflictStrategy.IGNORE)
	suspend fun insert(task: Task): Long
	
	@Query("SELECT * FROM tasks ORDER BY due IS NULL, due")
	fun all(): Flow<List<Task>>
	
	@Query("SELECT * FROM tasks WHERE done = 0 ORDER BY due IS NULL, due")
	suspend fun open(): List<Task>

	@Query("UPDATE tasks SET done = :done WHERE id = :id")
	suspend fun setDone(id: Long, done: Boolean)
}

@Entity(tableName = "reminders", indices = [Index("workName", unique = true)])
data class Reminder(
	@PrimaryKey(autoGenerate = true) val id: Long = 0,
	val message: String,
	val at: String,
	val workName: String,
)

@Dao
interface ReminderDao {
	@Insert(onConflict = OnConflictStrategy.REPLACE)
	suspend fun upsert(reminder: Reminder): Long

	@Query("SELECT * FROM reminders ORDER BY at")
	fun all(): Flow<List<Reminder>>

	@Query("DELETE FROM reminders WHERE id = :id")
	suspend fun delete(id: Long)

	@Query("DELETE FROM reminders WHERE workName = :workName")
	suspend fun deleteByWorkName(workName: String)
}

@Database(entities = [Task::class, Reminder::class], version = 2, exportSchema = false)
abstract class TasksDb : RoomDatabase() {
	abstract fun tasks(): TaskDao
	abstract fun reminders(): ReminderDao
}
				