package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.RegionGroup
import com.myhiking.log.domain.model.Season
import com.myhiking.log.domain.model.SummitRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BuildSummitStatsUseCaseTest {

    private fun record(id: String, date: String, provinces: List<String> = listOf("서울"), height: Double? = 800.0) = SummitRecord(
        id = "$id-$date", mountainId = id, mountainName = id, mountainHeightMeters = height,
        isTop100 = true, provinces = provinces, climbedOn = LocalDate.parse(date), course = null,
        durationMinutes = null, weather = null, companion = null, rating = null, comment = null
    )

    private val build = BuildSummitStatsUseCase()

    @Test
    fun `same mountain counts once, records every time, height per record`() {
        val stats = build(
            listOf(record("북한산", "2026-04-01"), record("북한산", "2026-10-03"), record("관악산", "2026-05-05", height = 632.0)),
            2026
        )
        assertEquals(2, stats.mountains)
        assertEquals(3, stats.records)
        assertEquals(2232.0, stats.heightMeters, 0.001)
    }

    @Test
    fun `unknown or zero height is left out`() {
        val stats = build(listOf(record("a", "2026-01-01", height = null), record("b", "2026-01-02", height = 0.0)), 2026)
        assertEquals(0.0, stats.heightMeters, 0.001)
    }

    @Test
    fun `jan and feb are winter of the same year`() {
        val stats = build(
            listOf(record("a", "2026-01-10"), record("b", "2026-02-10"), record("c", "2026-12-10"), record("d", "2026-03-01")),
            2026
        )
        assertEquals(3, stats.seasons[Season.WINTER])
        assertEquals(1, stats.seasons[Season.SPRING])
        assertEquals(0, stats.seasons[Season.SUMMER])
    }

    @Test
    fun `border mountain counts in each region group once`() {
        val stats = build(
            listOf(
                // 서울 + 경기 -> 수도권 once
                record("북한산", "2026-04-01", listOf("서울", "경기")),
                // 충북 + 경북 -> 충청 and 경상
                record("소백산", "2026-05-01", listOf("충북", "경북")),
            ),
            2026
        )
        assertEquals(1, stats.regions[RegionGroup.CAPITAL])
        assertEquals(1, stats.regions[RegionGroup.CHUNGCHEONG])
        assertEquals(1, stats.regions[RegionGroup.GYEONGSANG])
        assertEquals(0, stats.regions[RegionGroup.JEJU])
    }

    @Test
    fun `compare with last year only when it has records`() {
        val records = listOf(record("a", "2026-04-01"), record("b", "2025-04-01"), record("b", "2025-06-01"))
        assertEquals(1, build(records, 2026).previousYearMountains)
        assertNull(build(records, 2025).previousYearMountains)
        assertNull(build(records, null).previousYearMountains)
    }

    @Test
    fun `all time takes every year, years list newest first`() {
        val records = listOf(record("a", "2024-04-01"), record("b", "2026-04-01"), record("c", "2025-04-01"))
        assertEquals(3, build(records, null).records)
        assertEquals(listOf(2026, 2025, 2024), BuildSummitStatsUseCase.years(records))
    }
}
