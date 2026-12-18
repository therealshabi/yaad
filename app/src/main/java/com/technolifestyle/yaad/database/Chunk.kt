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
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Entity(tableName = "chunks", indices = [Index("noteId")])
class Chunk(
	@PrimaryKey(autoGenerate = true)
	val id: Long = 0,
	val noteId: Long,
	val text: String,
	val vector: ByteArray,
	val modelId: String,
)

@Dao
interface ChunkDao {
	@Insert
	suspend fun insert(chunks: List<Chunk>)
	
	@Query("DELETE FROM chunks WHERE noteId = :noteId")
	suspend fun deleteNote(noteId: Long)
	
	@Query("DELETE FROM chunks WHERE modelId != :modelId")
	suspend fun deleteOtherModels(modelId: String)

	@Query("DELETE FROM chunks")
	suspend fun deleteAll()
	
	@Query("SELECT DISTINCT noteId FROM chunks")
	suspend fun indexedNotes(): List<Long>
	
	@Query("SELECT * FROM chunks")
	suspend fun all(): List<Chunk>
	
	@Transaction
	suspend fun replace(noteId: Long, chunks: List<Chunk>) {
		deleteNote(noteId)
		insert(chunks)
	}
}

// Its own file: the index is a copy you can always rebuild from the notes.
@Database(entities = [Chunk::class], version = 1, exportSchema = false)
abstract class IndexDb : RoomDatabase() {
	abstract fun chunks(): ChunkDao
}

fun FloatArray.toBytes(): ByteArray =
	ByteBuffer.allocate(size * 4).order(ByteOrder.LITTLE_ENDIAN)
		.also { it.asFloatBuffer().put(this) }.array()

fun ByteArray.toFloats(): FloatArray =
	FloatArray(size / 4).also {
		ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it)
	}
