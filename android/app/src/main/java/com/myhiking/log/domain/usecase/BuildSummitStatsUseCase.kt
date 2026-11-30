package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.RegionGroup
import com.myhiking.log.domain.model.Season
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.SummitStats
import javax.inject.Inject

// stats tab. other mountains count too (record snapshots have provinces / height)
class BuildSummitStatsUseCase @Inject constructor() {

    operator fun invoke(records: List<SummitRecord>, year: Int?): SummitStats {
        val inPeriod = if (year == null) records else records.filter { it.climbedOn.year == year }
        // newest snapshot per mountain for regions
        val mountains = inPeriod.groupBy { it.mountainId }.mapValues { (_, list) -> list.maxBy { it.climbedOn } }
        val previous = year?.let { y -> records.filter { it.climbedOn.year == y - 1 } }
        return SummitStats(
            year = year,
            mountains = mountains.size,
            records = inPeriod.size,
            heightMeters = inPeriod.sumOf { it.mountainHeightMeters?.takeIf { h -> h > 0 } ?: 0.0 },
            seasons = Season.entries.associateWith { season -> inPeriod.count { Season.of(it.climbedOn.month) == season } },
            regions = RegionGroup.entries.associateWith { group ->
                mountains.values.count { r -> r.provinces.any { it in group.provinces } }
            },
            previousYearMountains = previous?.takeIf { it.isNotEmpty() }?.distinctBy { it.mountainId }?.size
        )
    }

    companion object {
        // newest first
        fun years(records: List<SummitRecord>): List<Int> =
            records.map { it.climbedOn.year }.distinct().sortedDescending()
    }
}
