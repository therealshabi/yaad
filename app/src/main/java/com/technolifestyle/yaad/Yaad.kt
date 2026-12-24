package com.technolifestyle.yaad

import android.annotation.SuppressLint
import android.content.Context
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.technolifestyle.yaad.agent.AnswerCache
import com.technolifestyle.yaad.budgeting.CostMeter
import com.technolifestyle.yaad.database.IndexDb
import java.io.File

@SuppressLint("StaticFieldLeak")
object Yaad {
	private lateinit var app: Context
	
	fun init(context: Context) {
		app = context.applicationContext
		YaadAppContext.set(app)
	}
	
	val notes by lazy { openNotesDb(app).notes() }
	val meter = CostMeter()
	private val answersLazy = lazy { AnswerCache(embed = { embedder.forQuery(it) }) }
	val answers: AnswerCache get() = answersLazy.value
	val answerHits: Int get() = if (answersLazy.isInitialized()) answers.hits else 0
	val embedder by lazy {
		Embedder(
			File(app.getExternalFilesDir(null), "embeddinggemma-2-text-270m.litertlm"),
			app.cacheDir
		)
	}
	val index by lazy {
		val db = Room.databaseBuilder(app, IndexDb::class.java, "index.db").build()
		NoteIndex(notes, db.chunks(), embedder)
	}
}

class IndexWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
	override suspend fun doWork(): Result {
		Yaad.init(applicationContext) // the worker can run when no screen is open
		Yaad.index.catchUp()
		return Result.success()
	}
}

fun indexSoon(context: Context) {
	WorkManager.getInstance(context).enqueueUniqueWork(
		"index",
		ExistingWorkPolicy.APPEND_OR_REPLACE,
		OneTimeWorkRequestBuilder<IndexWorker>().build()
	)
}