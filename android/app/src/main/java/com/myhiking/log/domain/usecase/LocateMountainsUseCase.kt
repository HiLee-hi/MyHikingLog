package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.point
import com.myhiking.log.domain.repository.MountainLocationRepository
import javax.inject.Inject

// top 100: bundled coords. others: geocoded from the address (approximate)
class LocateMountainsUseCase @Inject constructor(
    private val repository: MountainLocationRepository
) {
    suspend operator fun invoke(mountains: List<Mountain>): Map<String, GeoPoint?> {
        val (known, unknown) = mountains.partition { it.point != null }
        val located = unknown.filter { it.address.isNotBlank() }
            .takeIf { it.isNotEmpty() }
            ?.let { repository.locate(it) }
            .orEmpty()
        // blank address -> nothing to geocode, same as not found
        val blank = unknown.filter { it.address.isBlank() }.associate { it.id to null }
        return known.associate { it.id to it.point } + blank + located
    }
}
