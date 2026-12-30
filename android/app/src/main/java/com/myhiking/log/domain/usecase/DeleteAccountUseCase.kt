package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.repository.AuthRepository
import com.myhiking.log.domain.repository.SummitRecordRepository
import javax.inject.Inject

// server first, device data only after it succeeded
class DeleteAccountUseCase @Inject constructor(
    private val repository: AuthRepository,
    private val summitRecords: SummitRecordRepository
) {
    suspend operator fun invoke() {
        repository.deleteAccount()
        summitRecords.deleteLocalData()
    }
}
