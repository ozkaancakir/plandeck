package com.ozkancakir.plandeck.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "session")
data class SessionEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val finishedAt: Long)

@Entity(
    tableName = "story",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class StoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val position: Int,
    val title: String,
    val estimate: String?
)

data class SessionWithStories(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val stories: List<StoryEntity>
)

@Dao
abstract class SessionDao {
    @Transaction
    @Query("SELECT * FROM session ORDER BY finishedAt DESC, id DESC")
    abstract fun sessions(): Flow<List<SessionWithStories>>

    @Transaction
    @Query("SELECT * FROM session WHERE id = :id")
    abstract fun session(id: Long): Flow<SessionWithStories?>

    /** Replaces the session with the same id. Its old stories are deleted with it, see the foreign key. */
    @Transaction
    open suspend fun save(session: SessionEntity, stories: (sessionId: Long) -> List<StoryEntity>): Long {
        delete(session.id)
        val id = insertSession(session)
        insertStories(stories(id))
        return id
    }

    @Query("DELETE FROM session WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Insert
    protected abstract suspend fun insertSession(session: SessionEntity): Long

    @Insert
    protected abstract suspend fun insertStories(stories: List<StoryEntity>)
}

@Database(entities = [SessionEntity::class, StoryEntity::class], version = 1)
abstract class SessionDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        const val NAME = "sessions.db"
    }
}
