package com.myhiking.log.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.myhiking.log.data.repository.SummitRecordRepositoryImpl
import com.myhiking.log.util.AppLogger
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class SummitSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: SummitRecordRepositoryImpl
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result =
        try {
            val synced = repository.syncSignedInUser()
            AppLogger.i("WORK_SYNC", "Summit sync done: signedIn=$synced, attempt=$runAttemptCount")
            Result.success()
        } catch (e: CancellationException) {
            // work stopped (constraints lost), WorkManager reruns it
            throw e
        } catch (e: Exception) {
            AppLogger.w("WORK_SYNC", "Summit sync failed, retry later: ${e.message}")
            Result.retry()
        }
}
