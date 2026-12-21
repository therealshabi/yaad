package com.technolifestyle.yaad

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.firebase.Firebase
import com.google.firebase.initialize
import com.technolifestyle.yaad.database.GoalsDb
import com.technolifestyle.yaad.database.NotesDb
import com.technolifestyle.yaad.database.TasksDb
import java.io.File

class AppController : Application() {
	@Volatile
	private var embedder: Embedder? = null

	val goalsDb by lazy {
		val path = File(noBackupFilesDir, "goals.db").absolutePath
		Room.databaseBuilder(this, GoalsDb::class.java, path)
			.addMigrations(GoalsDb.MIGRATION_1_2)
			.build()
	}
	
	val notesDb: NotesDb by lazy {
		Room.databaseBuilder(this, NotesDb::class.java, "notes.db")
			.fallbackToDestructiveMigration(false)
			.build()
	}

	val tasksDb: TasksDb by lazy {
		Room.databaseBuilder(this, TasksDb::class.java, "tasks.db")
			.addMigrations(TASKS_MIGRATION_1_2)
			.fallbackToDestructiveMigration(false)
			.build()
	}
	
	override fun onCreate() {
		super.onCreate()
		Firebase.initialize(this)
		installAppCheck()
		
		Yaad.init(this)
	}
	
	override fun onTerminate() {
		embedder = null
		super.onTerminate()
	}
	
	fun embeddingModelFile(): File =
		File(getExternalFilesDir(null), EMBEDDING_MODEL_FILE)
	
	fun hasEmbeddingModel(): Boolean = embeddingModelFile().isFile
	
	/** One Embedder for the whole app. Null when the .litertlm file is missing. */
	fun openEmbedder(): Embedder? {
		if (!hasEmbeddingModel()) return null
		embedder?.let { return it }
		return synchronized(this) {
			embedder?.let { return it }
			Embedder(embeddingModelFile(), cacheDir).also { embedder = it }
		}
	}
}

fun openNotesDb(context: Context): NotesDb =
	(context.applicationContext as AppController).notesDb

fun openTasksDb(context: Context): TasksDb =
	(context.applicationContext as AppController).tasksDb

fun openEmbedder(context: Context): Embedder? =
	(context.applicationContext as AppController).openEmbedder()

fun hasEmbeddingModel(context: Context): Boolean =
	(context.applicationContext as AppController).hasEmbeddingModel()

private val TASKS_MIGRATION_1_2 = object : Migration(1, 2) {
	override fun migrate(db: SupportSQLiteDatabase) {
		db.execSQL(
			"""
			CREATE TABLE IF NOT EXISTS reminders (
				id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
				message TEXT NOT NULL,
				`at` TEXT NOT NULL,
				workName TEXT NOT NULL
			)
			""".trimIndent(),
		)
		db.execSQL(
			"CREATE UNIQUE INDEX IF NOT EXISTS index_reminders_workName ON reminders(workName)",
		)
	}
}
