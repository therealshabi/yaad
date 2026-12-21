package com.technolifestyle.yaad.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes")
data class Note(
	@PrimaryKey(autoGenerate = true) val id: Long = 0,
	val kind: String,          // bill, invite, whiteboard, handwritten, other
	val title: String,
	val text: String,          // everything readable in the photo
	val date: String?,         // "2026-12-18", or null if the photo doesn't say
	val amount: Double?,
	val todos: String,         // one per line
	val photoPath: String?,
	/** Nearest of health / money / home / work / travel (embedding classifier). */
	val tag: String = "",
	val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface NoteDao {
	@Insert
	suspend fun insert(note: Note): Long

	@Update
	suspend fun update(note: Note)

	@Query("SELECT * FROM notes ORDER BY createdAt DESC")
	fun all(): Flow<List<Note>>

	@Query("SELECT * FROM notes")
	suspend fun list(): List<Note>

	@Query("SELECT * FROM notes WHERE date BETWEEN :startDate AND :endDate ORDER BY date, id")
	suspend fun inDateRange(startDate: String, endDate: String): List<Note>

	@Query("SELECT * FROM notes WHERE id = :id")
	suspend fun byId(id: Long): Note?
}

@Database(entities = [Note::class], version = 2, exportSchema = false)
abstract class NotesDb : RoomDatabase() {
	abstract fun notes(): NoteDao
}