package com.raulalvarado.nakama.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import java.time.OffsetDateTime

@Entity(tableName = "progress", primaryKeys = ["profileSlug", "episodeKey"])
data class ProgressEntity(
    val profileSlug: String,
    val episodeKey: String,
    val positionMs: Long,
    val durationMs: Long,
    val watched: Boolean,
    val updatedAt: Long,
    val dirty: Boolean,
)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM progress WHERE profileSlug = :profile")
    fun observe(profile: String): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM progress WHERE profileSlug = :profile AND episodeKey = :episodeKey LIMIT 1")
    suspend fun find(profile: String, episodeKey: String): ProgressEntity?

    @Query("SELECT * FROM progress WHERE profileSlug = :profile AND dirty = 1")
    suspend fun dirty(profile: String): List<ProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProgressEntity)

    @Query("UPDATE progress SET dirty = 0 WHERE profileSlug = :profile AND episodeKey = :episodeKey")
    suspend fun markClean(profile: String, episodeKey: String)

    @Query("DELETE FROM progress WHERE profileSlug = :profile")
    suspend fun clearProfile(profile: String)
}

@Database(entities = [ProgressEntity::class], version = 1, exportSchema = false)
abstract class NakamaDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao

    companion object {
        @Volatile
        private var instance: NakamaDatabase? = null

        fun get(context: Context): NakamaDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                NakamaDatabase::class.java,
                "nakama.db",
            ).fallbackToDestructiveMigration().build().also { instance = it }
        }
    }
}

class ProgressRepository(
    private val dao: ProgressDao,
    private val api: NakamaApi = ApiClient.api,
) {
    fun observe(profile: String): Flow<List<ProgressEntity>> = dao.observe(profile)

    suspend fun find(profile: String, episodeKey: String): ProgressEntity? = dao.find(profile, episodeKey)

    suspend fun save(
        profile: String,
        episodeKey: String,
        positionMs: Long,
        durationMs: Long,
        watched: Boolean,
    ) {
        val safeDuration = durationMs.coerceAtLeast(0)
        val safePosition = if (safeDuration > 0) positionMs.coerceIn(0, safeDuration) else positionMs.coerceAtLeast(0)
        val finalWatched = watched || (safeDuration > 0 && safePosition >= safeDuration * 0.9)
        dao.upsert(
            ProgressEntity(
                profileSlug = profile,
                episodeKey = episodeKey,
                positionMs = safePosition,
                durationMs = safeDuration,
                watched = finalWatched,
                updatedAt = System.currentTimeMillis(),
                dirty = true,
            )
        )
    }

    suspend fun toggleWatched(profile: String, episodeKey: String, watched: Boolean) {
        val current = dao.find(profile, episodeKey)
        val duration = current?.durationMs ?: 0L
        dao.upsert(
            ProgressEntity(
                profileSlug = profile,
                episodeKey = episodeKey,
                positionMs = if (watched) duration else 0,
                durationMs = duration,
                watched = watched,
                updatedAt = System.currentTimeMillis(),
                dirty = true,
            )
        )
    }

    suspend fun pull(profile: String) {
        val remote = api.progress(profile)
        for (item in remote.items) {
            val local = dao.find(profile, item.episodeKey)
            val remoteUpdated = parseIso(item.updatedAt)
            if (local == null || (!local.dirty && remoteUpdated > local.updatedAt)) {
                dao.upsert(
                    ProgressEntity(
                        profileSlug = profile,
                        episodeKey = item.episodeKey,
                        positionMs = item.positionMs,
                        durationMs = item.durationMs,
                        watched = item.watched,
                        updatedAt = if (remoteUpdated > 0) remoteUpdated else System.currentTimeMillis(),
                        dirty = false,
                    )
                )
            }
        }
    }

    suspend fun push(profile: String) {
        val pending = dao.dirty(profile)
        if (pending.isEmpty()) return
        val request = SaveProgressRequest(
            pending.map { item ->
                ProgressItem(
                    episodeKey = item.episodeKey,
                    positionMs = item.positionMs,
                    durationMs = item.durationMs,
                    watched = item.watched,
                    updatedAt = null,
                )
            }
        )
        api.saveProgress(profile, request)
        pending.forEach { dao.markClean(profile, it.episodeKey) }
    }

    suspend fun sync(profile: String): Boolean {
        val pushed = runCatching { push(profile) }.isSuccess
        val pulled = runCatching { pull(profile) }.isSuccess
        return pushed && pulled
    }

    suspend fun clear(profile: String) {
        api.clearProgress(profile)
        dao.clearProfile(profile)
    }

    suspend fun clearLocal(profile: String) {
        dao.clearProfile(profile)
    }

    private fun parseIso(value: String?): Long {
        if (value.isNullOrBlank()) return 0
        return runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrDefault(0)
    }
}
