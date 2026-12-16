package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.repository.AuthRepository
import com.myhiking.log.domain.repository.SummitRecordRepository
import javax.inject.Inject

// signed out -> this device's records go too (unsent ones were confirmed in profile)
class SignOutUseCase @Inject constructor(
    private val repository: AuthRepository,
    private val summitRecords: SummitRecordRepository
) {
    suspend operator fun invoke() {
        repository.signOut()
        summitRecords.deleteLocalData()
    }
}
