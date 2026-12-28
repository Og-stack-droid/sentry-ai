package com.sentryai.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** The settings a session ran with. */
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sensitivity: String,
    val confidenceThreshold: Float,
    val zone: String,
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = UserSettingsEntity::class,
            parentColumns = ["id"],
            childColumns = ["settingsId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("settingsId")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val settingsId: Long,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
)

@Entity(
    tableName = "scenes",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("timeMs")],
)
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val timeMs: Long,
    val summary: String,
)

@Entity(
    tableName = "detections",
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sceneId")],
)
data class DetectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sceneId: Long,
    val trackId: Int,
    val label: String,
    val score: Float,
    val boxLeft: Float,
    val boxTop: Float,
    val boxRight: Float,
    val boxBottom: Float,
)

@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sceneId"), Index("timeMs"), Index("type")],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sceneId: Long,
    val type: String,
    val label: String?,
    val message: String,
    val timeMs: Long,
    val notified: Boolean,
)

@Entity(tableName = "conversation")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromUser: Boolean,
    val text: String,
    val timeMs: Long,
)

@Entity(tableName = "taught_objects")
class TaughtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val vector: ByteArray,
)

@Dao
interface TaughtDao {
    @Insert
    suspend fun insert(sample: TaughtEntity)

    @Query("SELECT * FROM taught_objects ORDER BY name, id")
    fun all(): Flow<List<TaughtEntity>>

    @Query("UPDATE taught_objects SET name = :newName WHERE name = :name")
    suspend fun rename(name: String, newName: String)

    @Query("DELETE FROM taught_objects WHERE name = :name")
    suspend fun delete(name: String)
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `taught_objects` " +
                "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `vector` BLOB NOT NULL)",
        )
    }
}

data class EventWithSession(@Embedded val event: EventEntity, val sessionId: Long)

@Dao
interface HistoryDao {
    @Insert
    suspend fun insertSettings(settings: UserSettingsEntity): Long

    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Insert
    suspend fun insertScene(scene: SceneEntity): Long

    @Insert
    suspend fun insertDetections(detections: List<DetectionEntity>)

    @Insert
    suspend fun insertEvents(events: List<EventEntity>)

    @Transaction
    suspend fun insertSceneWithContents(
        scene: SceneEntity,
        detections: List<DetectionEntity>,
        events: List<EventEntity>,
    ) {
        val sceneId = insertScene(scene)
        insertDetections(detections.map { it.copy(sceneId = sceneId) })
        insertEvents(events.map { it.copy(sceneId = sceneId) })
    }

    @Query("UPDATE sessions SET endedAtMs = :timeMs WHERE id = :id")
    suspend fun endSession(id: Long, timeMs: Long)

    @Query(
        "SELECT events.*, scenes.sessionId AS sessionId FROM events " +
            "INNER JOIN scenes ON scenes.id = events.sceneId " +
            "ORDER BY events.timeMs DESC, events.id DESC LIMIT 500",
    )
    fun events(): Flow<List<EventWithSession>>

    @Query("SELECT COUNT(*) FROM events WHERE type = 'ENTERED'")
    fun totalDetections(): Flow<Int>

    @Query("SELECT * FROM scenes ORDER BY timeMs DESC, id DESC LIMIT :limit")
    suspend fun latestScenes(limit: Int): List<SceneEntity>

    @Query("SELECT label FROM detections WHERE sceneId = :sceneId ORDER BY trackId")
    suspend fun labels(sceneId: Long): List<String>

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    /** Their detections and events are removed with them. */
    @Query("DELETE FROM scenes WHERE timeMs < :timeMs")
    suspend fun deleteScenesBefore(timeMs: Long)

    /** Sessions, scenes, detections and events go with their settings row. */
    @Query("DELETE FROM user_settings")
    suspend fun clear()
}

@Dao
interface ConversationDao {
    @Insert
    suspend fun insert(message: ConversationEntity)

    @Query("SELECT * FROM conversation ORDER BY id")
    fun messages(): Flow<List<ConversationEntity>>

    @Query("DELETE FROM conversation")
    suspend fun clear()
}

@Database(
    entities = [
        DetectionEntity::class, SceneEntity::class, EventEntity::class,
        SessionEntity::class, UserSettingsEntity::class, ConversationEntity::class,
        TaughtEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class SentryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun conversationDao(): ConversationDao
    abstract fun taughtDao(): TaughtDao
}
