package com.technolifestyle.yaad

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.google.firebase.Firebase
import com.google.firebase.initialize
import com.technolifestyle.yaad.database.NotesDb
import java.io.File

class AppController : Application() {
	@Volatile
	private var embedder: Embedder? = null
	
	val notesDb: NotesDb by lazy {
		Room.databaseBuilder(this, NotesDb::class.java, "notes.db")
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

fun openEmbedder(context: Context): Embedder? =
	(context.applicationContext as AppController).openEmbedder()

fun hasEmbeddingModel(context: Context): Boolean =
	(context.applicationContext as AppController).hasEmbeddingModel()
