package com.technolifestyle.yaad

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.technolifestyle.yaad.database.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalJournalTest {
	@Test
	fun reopensInOrderAndRatingsDoNotDoubleCount() = runBlocking {
		val context = InstrumentationRegistry.getInstrumentation().targetContext
		val file = File(context.noBackupFilesDir, "test-${UUID.randomUUID()}.db")
		suspend fun withJournal(block: suspend (GoalJournal) -> Unit) {
			val database = Room.databaseBuilder(context, GoalsDb::class.java, file.absolutePath)
				.addMigrations(GoalsDb.MIGRATION_1_2)
				.build()
			try {
				block(database.journal())
			} finally {
				database.close()
			}
		}
		try {
			withJournal { journal ->
				val id = journal.start(GoalRun(goal = "Bills", mode = GoalMode.AGENT))
				journal.record(GoalEvent(runId = id, number = 1, kind = EventKind.SUCCESS, text = "Read bills", payload = "context"))
				journal.append(GoalEvent(runId = id, number = 2, kind = EventKind.WRITE_CALL, text = "Schedule"))
			}
			withJournal { journal ->
				val run = checkNotNull(journal.latest())
				assertEquals(listOf("Read bills", "Schedule"), journal.events(run.id).map { it.text })
				assertEquals("context", journal.events(run.id).first().payload)
				val review = GoalEvent(runId = run.id, number = 3, kind = EventKind.REVIEW, text = "Missing bill")
				val flag = journal.append(review)
				journal.append(review.copy(text = ""))
				journal.append(review.copy(kind = EventKind.REVIEW_ERROR))
				assertEquals(ReviewCounts(2, 1, 0, 0), journal.reviewCounts().first())
				journal.rate(flag, true)
				journal.rate(flag, true)
				assertEquals(ReviewCounts(2, 1, 1, 1), journal.reviewCounts().first())
				journal.rate(flag, false)
				assertEquals(ReviewCounts(2, 1, 0, 1), journal.reviewCounts().first())
				journal.record(GoalEvent(runId = run.id, number = 3, kind = EventKind.ANSWER, text = "Done"))
				assertEquals(null, journal.events(run.id).first().payload)
			}
		} finally {
			context.deleteDatabase(file.absolutePath)
		}
	}
}
