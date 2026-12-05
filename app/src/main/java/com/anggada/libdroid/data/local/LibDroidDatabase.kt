package com.anggada.libdroid.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** One Android version; the full record is kept as JSON so the schema can grow without migrations. */
@Entity(tableName = "versions")
data class VersionEntity(
    @PrimaryKey val id: String,
    val section: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    val json: String,
)

/** One topic card (headline, pointers, persona explanations, scenarios, source). */
@Entity(tableName = "topics")
data class TopicEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "version_id") val versionId: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    val json: String,
)

/** Small key/value store for the radar, eras and sync timestamps. */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val name: String,
    val value: String,
)

@Dao
abstract class BulletinDao {
    @Query("SELECT * FROM versions ORDER BY sort_order ASC")
    abstract fun observeVersions(): Flow<List<VersionEntity>>

    @Query("SELECT * FROM topics ORDER BY sort_order ASC")
    abstract fun observeTopics(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM meta")
    abstract fun observeMeta(): Flow<List<MetaEntity>>

    @Query("SELECT value FROM meta WHERE name = :name LIMIT 1")
    abstract suspend fun getMeta(name: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putMeta(items: List<MetaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertVersions(items: List<VersionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTopics(items: List<TopicEntity>)

    @Query("DELETE FROM versions")
    abstract suspend fun clearVersions()

    @Query("DELETE FROM topics")
    abstract suspend fun clearTopics()

    /** Atomically swaps the whole knowledge base so the UI never sees a half-written state. */
    @Transaction
    open suspend fun replaceAll(
        versions: List<VersionEntity>,
        topics: List<TopicEntity>,
        meta: List<MetaEntity>,
    ) {
        clearVersions()
        clearTopics()
        insertVersions(versions)
        insertTopics(topics)
        putMeta(meta)
    }
}

@Database(
    entities = [VersionEntity::class, TopicEntity::class, MetaEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LibDroidDatabase : RoomDatabase() {
    abstract fun bulletinDao(): BulletinDao
}
