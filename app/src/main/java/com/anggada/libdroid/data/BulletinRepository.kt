package com.anggada.libdroid.data

import android.content.Context
import com.anggada.libdroid.BuildConfig
import com.anggada.libdroid.data.local.BulletinDao
import com.anggada.libdroid.data.local.MetaEntity
import com.anggada.libdroid.data.local.TopicEntity
import com.anggada.libdroid.data.local.VersionEntity
import com.anggada.libdroid.data.model.AndroidVersion
import com.anggada.libdroid.data.model.Bulletin
import com.anggada.libdroid.data.model.BulletinSnapshot
import com.anggada.libdroid.data.model.Era
import com.anggada.libdroid.data.model.Radar
import com.anggada.libdroid.data.model.Topic
import com.anggada.libdroid.data.remote.BulletinApi
import com.anggada.libdroid.sync.SyncScheduler
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Outcome of one auto-pilot sync. STALE means GitHub's 07:00 WIB pipeline hasn't
 * published today's check yet (scheduled Actions can run late), so the worker
 * quietly retries with backoff instead of waiting a whole day.
 */
enum class SyncOutcome { UPDATED, UNCHANGED, STALE }

/**
 * Single source of truth: the bundled seed fills Room on first launch, and the
 * daily worker replaces it whenever the GitHub bulletin has newer content.
 */
class BulletinRepository(
    private val context: Context,
    private val dao: BulletinDao,
    private val api: BulletinApi,
    private val json: Json,
) {
    private val writeLock = Mutex()

    val snapshot: Flow<BulletinSnapshot> = combine(
        dao.observeVersions(),
        dao.observeTopics(),
        dao.observeMeta(),
    ) { versionRows, topicRows, metaRows ->
        val meta = metaRows.associate { it.name to it.value }
        BulletinSnapshot(
            versions = versionRows.mapNotNull { row ->
                runCatching { json.decodeFromString(AndroidVersion.serializer(), row.json) }.getOrNull()
            },
            topics = topicRows.mapNotNull { row ->
                runCatching { json.decodeFromString(Topic.serializer(), row.json) }.getOrNull()
            },
            eras = meta[KEY_ERAS]?.let { raw ->
                runCatching { json.decodeFromString(ListSerializer(Era.serializer()), raw) }.getOrNull()
            } ?: emptyList(),
            radar = meta[KEY_RADAR]?.let { raw ->
                runCatching { json.decodeFromString(Radar.serializer(), raw) }.getOrNull()
            },
            lastCheckedWib = meta[KEY_LAST_CHECKED],
            lastContentUpdatedWib = meta[KEY_CONTENT_UPDATED],
            lastSyncEpochMs = meta[KEY_LAST_SYNC_MS]?.toLongOrNull(),
        )
    }.flowOn(Dispatchers.Default)

    /**
     * Loads the bundled seed on first launch, and again after an app update if the
     * new APK ships fresher content than what's cached.
     */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        writeLock.withLock {
            val seededFor = dao.getMeta(KEY_SEEDED_VERSION_CODE)?.toIntOrNull()
            if (seededFor == BuildConfig.VERSION_CODE) return@withLock
            val seed = readSeed()
            val stored = dao.getMeta(KEY_CONTENT_UPDATED)
            if (stored == null || isNewer(seed.lastContentUpdatedWib, stored)) {
                store(seed, extraMeta = emptyList())
            }
            dao.putMeta(listOf(MetaEntity(KEY_SEEDED_VERSION_CODE, BuildConfig.VERSION_CODE.toString())))
        }
    }

    /** Downloads the daily bulletin and swaps it in when its content is newer. */
    suspend fun sync(): SyncOutcome = withContext(Dispatchers.IO) {
        val raw = api.fetchBulletinJson()
        val remote = json.decodeFromString(Bulletin.serializer(), raw)
        require(remote.versions.isNotEmpty() && remote.topics.isNotEmpty()) {
            "Remote bulletin is empty; keeping cached content."
        }
        writeLock.withLock {
            val nowMs = System.currentTimeMillis().toString()
            val stored = dao.getMeta(KEY_CONTENT_UPDATED)
            val publishedToday = isCheckedSinceTodaysRun(remote.lastCheckedWib)
            if (stored == null || isNewer(remote.lastContentUpdatedWib, stored)) {
                store(remote, extraMeta = listOf(MetaEntity(KEY_LAST_SYNC_MS, nowMs)))
                if (publishedToday) SyncOutcome.UPDATED else SyncOutcome.STALE
            } else if (!publishedToday) {
                SyncOutcome.STALE
            } else {
                dao.putMeta(
                    listOf(
                        MetaEntity(KEY_LAST_CHECKED, remote.lastCheckedWib),
                        MetaEntity(KEY_RADAR, json.encodeToString(Radar.serializer(), remote.radar)),
                        MetaEntity(KEY_LAST_SYNC_MS, nowMs),
                    )
                )
                SyncOutcome.UNCHANGED
            }
        }
    }

    suspend fun lastSyncEpochMs(): Long? = withContext(Dispatchers.IO) {
        dao.getMeta(KEY_LAST_SYNC_MS)?.toLongOrNull()
    }

    private fun readSeed(): Bulletin {
        val text = context.assets.open(SEED_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return json.decodeFromString(Bulletin.serializer(), text)
    }

    private suspend fun store(bulletin: Bulletin, extraMeta: List<MetaEntity>) {
        val versions = bulletin.versions.map { v ->
            VersionEntity(
                id = v.id,
                section = v.section,
                sortOrder = v.order,
                json = json.encodeToString(AndroidVersion.serializer(), v),
            )
        }
        val topics = bulletin.topics.map { t ->
            TopicEntity(
                id = t.id,
                versionId = t.versionId,
                sortOrder = t.order,
                json = json.encodeToString(Topic.serializer(), t),
            )
        }
        val meta = listOf(
            MetaEntity(KEY_RADAR, json.encodeToString(Radar.serializer(), bulletin.radar)),
            MetaEntity(KEY_ERAS, json.encodeToString(ListSerializer(Era.serializer()), bulletin.eras)),
            MetaEntity(KEY_LAST_CHECKED, bulletin.lastCheckedWib),
            MetaEntity(KEY_CONTENT_UPDATED, bulletin.lastContentUpdatedWib),
        ) + extraMeta
        dao.replaceAll(versions, topics, meta)
    }

    /** True when the pipeline's last check happened at/after today's 07:00 WIB slot. */
    private fun isCheckedSinceTodaysRun(lastCheckedWib: String): Boolean {
        val checked = runCatching { OffsetDateTime.parse(lastCheckedWib) }.getOrNull() ?: return true
        val now = ZonedDateTime.now(SyncScheduler.JAKARTA)
        var pipelineSlot = now.withHour(7).withMinute(0).withSecond(0).withNano(0)
        if (pipelineSlot.isAfter(now)) pipelineSlot = pipelineSlot.minusDays(1)
        return !checked.toInstant().isBefore(pipelineSlot.toInstant())
    }

    private fun isNewer(candidate: String, stored: String): Boolean {
        val a = runCatching { OffsetDateTime.parse(candidate) }.getOrNull()
        val b = runCatching { OffsetDateTime.parse(stored) }.getOrNull()
        return if (a != null && b != null) a.isAfter(b) else candidate > stored
    }

    companion object {
        const val SEED_ASSET = "bulletin_seed.json"
        private const val KEY_RADAR = "radar"
        private const val KEY_ERAS = "eras"
        private const val KEY_LAST_CHECKED = "last_checked_wib"
        private const val KEY_CONTENT_UPDATED = "last_content_updated_wib"
        private const val KEY_LAST_SYNC_MS = "last_sync_epoch_ms"
        private const val KEY_SEEDED_VERSION_CODE = "seeded_version_code"
    }
}
