package com.myhiking.log.domain.model

import java.time.Month

// 3~5 spring, 6~8 summer, 9~11 autumn, 12~2 winter (jan/feb count in the same year)
enum class Season {
    SPRING, SUMMER, AUTUMN, WINTER;

    companion object {
        fun of(month: Month): Season = when (month) {
            Month.MARCH, Month.APRIL, Month.MAY -> SPRING
            Month.JUNE, Month.JULY, Month.AUGUST -> SUMMER
            Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER -> AUTUMN
            Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> WINTER
        }
    }
}

// year null = all time
data class SummitStats(
    val year: Int?,
    // same mountain once
    val mountains: Int,
    val records: Int,
    // per record, unknown heights left out
    val heightMeters: Double,
    // records per season, every season present
    val seasons: Map<Season, Int>,
    // mountains per region group, every group present. a mountain on a border counts in each group
    val regions: Map<RegionGroup, Int>,
    // mountains the year before, null when there's nothing to compare
    val previousYearMountains: Int?
) {
    val everestTimes: Double get() = heightMeters / EVEREST_METERS

    companion object {
        const val EVEREST_METERS = 8849.0
    }
}
