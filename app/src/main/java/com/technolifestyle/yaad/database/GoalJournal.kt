package com.technolifestyle.yaad.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class GoalMode { AGENT, BILLS, COMPARE }
enum class EventKind { TURN, MODEL, NOTICE, RESUME, CALL, WRITE_CALL, SUCCESS, FAILURE, REVIEW, REVIEW_ERROR, ANSWER, STOPPED }

@Entity
data class GoalRun(
	@PrimaryKey(autoGenerate = true) val id: Long = 0,
	val goal: String,
	val mode: GoalMode,
)

// Only the active run keeps temporary model context. Approval grants are never serialized.
@Entity(indices = [Index("runId")])
data class GoalEvent(
	@PrimaryKey(autoGenerate = true) val id: Long = 0,
	val runId: Long,
	val number: Int,
	val kind: EventKind,
	val text: String,
	val change: String? = null,
	val tokens: Int = 0,
	val confirmed: Boolean? = null,
	val payload: String? = null,
)

data class ReviewCounts(val reviewed: Int, val flagged: Int, val confirmed: Int, val rated: Int)

@Dao
interface GoalJournal {
	@Insert
	suspend fun begin(run: GoalRun): Long

	@Insert
	suspend fun append(event: GoalEvent): Long

	@Query("UPDATE GoalEvent SET payload = NULL WHERE payload IS NOT NULL AND runId = :runId")
	suspend fun discardContext(runId: Long)

	@Transaction
	suspend fun start(run: GoalRun): Long {
		latest()?.let { discardContext(it.id) }
		return begin(run)
	}

	@Transaction
	suspend fun record(event: GoalEvent): Long {
		val id = append(event)
		if (event.kind == EventKind.ANSWER || (event.kind == EventKind.STOPPED && event.payload == null)) {
			discardContext(event.runId)
		}
		return id
	}

	@Query("SELECT * FROM GoalRun ORDER BY id DESC LIMIT 1")
	suspend fun latest(): GoalRun?

	@Query("SELECT * FROM GoalEvent WHERE runId = :runId ORDER BY id")
	suspend fun events(runId: Long): List<GoalEvent>

	@Query("UPDATE GoalEvent SET confirmed = :real WHERE id = :id AND kind = 'REVIEW' AND text != ''")
	suspend fun rate(id: Long, real: Boolean)

	@Query("""
		SELECT COUNT(*) AS reviewed, COUNT(NULLIF(text, '')) AS flagged,
		       COUNT(CASE WHEN confirmed = 1 THEN 1 END) AS confirmed, COUNT(confirmed) AS rated
		FROM GoalEvent WHERE kind = 'REVIEW'
	""")
	fun reviewCounts(): Flow<ReviewCounts>
}

@Database(entities = [GoalRun::class, GoalEvent::class], version = 2, exportSchema = false)
abstract class GoalsDb : RoomDatabase() {
	abstract fun journal(): GoalJournal

	companion object {
		val MIGRATION_1_2 = object : Migration(1, 2) {
			override fun migrate(db: SupportSQLiteDatabase) {
				db.execSQL("ALTER TABLE GoalEvent ADD COLUMN payload TEXT")
			}
		}
	}
}
