package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.StampFilter
import com.myhiking.log.domain.model.SummitRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BuildStampBoardUseCaseTest {

    private fun mountain(name: String) = Mountain(
        id = "top100:$name", name = name, address = "", provinces = listOf("서울"),
        heightMeters = 800.0, latitude = null, longitude = null, isTop100 = true, hikingTime = null,
        difficulty = null, difficultyEstimated = false, selectionReason = "", overview = "",
        hikingPoints = "", courses = emptyList(), transport = ""
    )

    private fun record(mountainId: String, name: String, date: String, top100: Boolean = true, height: Double? = 500.0) = SummitRecord(
        id = "$mountainId-$date", mountainId = mountainId, mountainName = name, mountainHeightMeters = height,
        isTop100 = top100, provinces = listOf("광주"), climbedOn = LocalDate.parse(date), course = null,
        durationMinutes = null, weather = null, companion = null, rating = null, comment = null
    )

    private val top100 = listOf(mountain("북한산"), mountain("가야산"), mountain("관악산"))
    private val build = BuildStampBoardUseCase()

    @Test
    fun `stamps follow name order with visit counts`() {
        val board = build(
            top100,
            listOf(
                record("top100:북한산", "북한산", "2026-11-15"),
                record("top100:북한산", "북한산", "2026-04-20"),
                record("top100:가야산", "가야산", "2026-11-22"),
            )
        )
        assertEquals(listOf("가야산" to 1, "관악산" to 0, "북한산" to 2), board.stamps.map { it.mountain.name to it.count })
        assertEquals(2, board.collected)
        assertEquals(listOf("가야산", "북한산"), board.filter(StampFilter.COLLECTED).map { it.mountain.name })
        assertEquals(listOf("관악산"), board.filter(StampFilter.NOT_YET).map { it.mountain.name })
    }

    @Test
    fun `mountains outside the top 100 are grouped, latest first`() {
        val board = build(
            top100,
            listOf(
                record("forest-1", "수리산", "2026-10-12", top100 = false, height = 480.0),
                record("forest-1", "수리산", "2026-10-30", top100 = false, height = 489.0),
                record("forest-2", "갈미봉", "2026-11-25", top100 = false),
                record("top100:관악산", "관악산", "2026-11-01"),
            )
        )
        assertEquals(listOf("갈미봉" to 1, "수리산" to 2), board.others.map { it.name to it.count })
        assertEquals(LocalDate.parse("2026-10-30"), board.others[1].lastClimbedOn)
        // newest snapshot wins
        assertEquals(489.0, board.others[1].heightMeters!!, 0.0)
        assertEquals(3, board.otherRecordCount)
        assertEquals(1, board.collected)
    }

    @Test
    fun `no records means nothing collected`() {
        val board = build(top100, emptyList())
        assertEquals(0, board.collected)
        assertEquals(3, board.filter(StampFilter.NOT_YET).size)
        assertEquals(0, board.others.size)
    }
}
