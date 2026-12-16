package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.repository.SummitRecordRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

// records saved on the device but not on the server yet
class ObservePendingSummitRecordsUseCase @Inject constructor(
    private val repository: SummitRecordRepository
) {
    operator fun invoke(): Flow<Int> = repository.pendingCount
}
