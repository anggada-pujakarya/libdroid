package com.anggada.libdroid.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Auto-pilot scheduling. There is deliberately no manual refresh anywhere:
 * the bulletin is pulled once a day at 07:05 Asia/Jakarta (WIB), five minutes
 * after the GitHub Actions pipeline publishes at 07:00 WIB.
 */
object SyncScheduler {

    val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")
    const val SYNC_HOUR = 7
    const val SYNC_MINUTE = 5

    private const val DAILY_WORK = "libdroid-daily-sync-0705-wib"
    private const val CATCH_UP_WORK = "libdroid-missed-sync-catch-up"

    private val networkConstraint: Constraints
        get() = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    /** Next 07:05 WIB strictly after [now]. */
    fun nextRun(now: ZonedDateTime = ZonedDateTime.now(JAKARTA)): ZonedDateTime {
        val local = now.withZoneSameInstant(JAKARTA)
        val today = local.withHour(SYNC_HOUR).withMinute(SYNC_MINUTE).withSecond(0).withNano(0)
        return if (today.isAfter(local)) today else today.plusDays(1)
    }

    /** Most recent 07:05 WIB at or before [now]. */
    fun previousRun(now: ZonedDateTime = ZonedDateTime.now(JAKARTA)): ZonedDateTime =
        nextRun(now).minusDays(1)

    fun delayUntilNextRun(now: ZonedDateTime = ZonedDateTime.now(JAKARTA)): Duration =
        Duration.between(now, nextRun(now))

    fun scheduleDaily(context: Context) {
        val request = PeriodicWorkRequestBuilder<DailySyncWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntilNextRun().toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .addTag(DAILY_WORK)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(DAILY_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /**
     * Silent safety net (still no button): if the phone was off or offline at
     * 07:05 WIB, run that day's single sync as soon as a network is available.
     */
    fun catchUpIfMissed(context: Context, lastSyncEpochMs: Long?) {
        val boundary = previousRun().toInstant()
        val missed = lastSyncEpochMs == null || Instant.ofEpochMilli(lastSyncEpochMs).isBefore(boundary)
        if (!missed) return
        val request = OneTimeWorkRequestBuilder<DailySyncWorker>()
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .addTag(CATCH_UP_WORK)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(CATCH_UP_WORK, ExistingWorkPolicy.KEEP, request)
    }
}
