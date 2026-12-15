package com.technolifestyle.yaad

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.google.firebase.Firebase
import com.google.firebase.initialize
import com.technolifestyle.yaad.database.NotesDb

class AppController : Application() {
	val notesDb: NotesDb by lazy {
		Room.databaseBuilder(this, NotesDb::class.java, "notes.db").build()
	}

	override fun onCreate() {
		super.onCreate()
		Firebase.initialize(this)
		installAppCheck()
	}
}

fun openNotesDb(context: Context): NotesDb =
	(context.applicationContext as AppController).notesDb