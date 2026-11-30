package com.myhiking.log.domain.model

import java.time.LocalDate

// one stamp per top 100 mountain, count = summit records
data class Stamp(val mountain: Mountain, val count: Int) {
    val collected: Boolean get() = count > 0
}

// mountain outside the top 100, from record snapshots
data class VisitedMountain(
    val mountainId: String,
    val name: String,
    val provinces: List<String>,
    val heightMeters: Double?,
    val count: Int,
    val lastClimbedOn: LocalDate
)

data class StampBoard(
    val stamps: List<Stamp> = emptyList(),
    // latest climb first
    val others: List<VisitedMountain> = emptyList()
) {
    val collected: Int get() = stamps.count { it.collected }
    val otherRecordCount: Int get() = others.sumOf { it.count }

    fun filter(filter: StampFilter): List<Stamp> = when (filter) {
        StampFilter.ALL -> stamps
        StampFilter.COLLECTED -> stamps.filter { it.collected }
        StampFilter.NOT_YET -> stamps.filterNot { it.collected }
    }
}

enum class StampFilter { ALL, COLLECTED, NOT_YET }
