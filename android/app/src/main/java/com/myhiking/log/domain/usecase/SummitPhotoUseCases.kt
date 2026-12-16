package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.SummitPhoto
import com.myhiking.log.domain.repository.SummitRecordRepository
import javax.inject.Inject

class ImportSummitPhotoUseCase @Inject constructor(
    private val repository: SummitRecordRepository
) {
    suspend operator fun invoke(source: String): SummitPhoto = repository.importPhoto(source)
}

class DiscardSummitPhotosUseCase @Inject constructor(
    private val repository: SummitRecordRepository
) {
    suspend operator fun invoke(ids: List<String>) {
        if (ids.isNotEmpty()) repository.discardPhotos(ids)
    }
}
