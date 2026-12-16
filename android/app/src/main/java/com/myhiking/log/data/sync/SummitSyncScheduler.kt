package com.myhiking.log.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

interface SummitSyncScheduler {
    fun schedule()
    fun cancel()
}

class WorkManagerSummitSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : SummitSyncScheduler {

    // APPEND_OR_REPLACE -> an edit made while a run is going gets its own run after it
    override fun schedule() {
        val request = OneTimeWorkRequestBuilder<SummitSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private companion object {
        const val WORK_NAME = "summit-sync"
    }
}
