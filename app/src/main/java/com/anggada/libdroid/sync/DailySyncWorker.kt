package com.anggada.libdroid.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.anggada.libdroid.LibDroidApplication
import com.anggada.libdroid.data.SyncOutcome
import kotlin.coroutines.cancellation.CancellationException

/** Pulls data/bulletin.json from GitHub into Room. Runs only from WorkManager. */
class DailySyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as LibDroidApplication).container.repository
        return try {
            repository.ensureSeeded()
            val outcome = repository.sync()
            Log.i(TAG, "Auto-pilot sync finished: $outcome")
            if (outcome == SyncOutcome.STALE && runAttemptCount < MAX_RETRIES) {
                // Today's GitHub pipeline run is late; back off (15 → 30 → 60 → 120 → 240 min) and try again.
                Result.retry()
            } else {
                Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Auto-pilot sync failed (attempt ${runAttemptCount + 1})", e)
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val TAG = "LibDroidSync"
        const val MAX_RETRIES = 5
    }
}
