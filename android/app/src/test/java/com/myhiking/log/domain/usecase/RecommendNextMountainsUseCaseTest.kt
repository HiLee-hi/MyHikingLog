package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.NextMountain.Reason
import com.myhiking.log.domain.model.Season
import com.myhiking.log.domain.model.SummitRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecommendNextMountainsUseCaseTest {

    private fun mountain(name: String, lat: Double, lng: Double, reason: String = "") = Mountain(
        id = "top100:$name", name = name, address = "", provinces = listOf("강원"), heightMeters = 800.0,
        latitude = lat, longitude = lng, isTop100 = true, hikingTime = null, difficulty = null,
        difficultyEstimated = false, selectionReason = reason, overview = "", hikingPoints = "",
        courses = emptyList(), transport = ""
    )

    private fun record(m: Mountain, date: String) = SummitRecord(
        id = "${m.id}-$date", mountainId = m.id, mountainName = m.name, mountainHeightMeters = m.heightMeters,
        isTop100 = true, provinces = m.provinces, climbedOn = LocalDate.parse(date), course = null,
        durationMinutes = null, weather = null, companion = null, rating = null, comment = null
    )

    private val garisan = mountain("가리산", 37.87, 127.96)
    private val yonghwa = mountain("용화산", 38.00, 127.75)
    private val samak = mountain("삼악산", 37.84, 127.67)
    private val jiri = mountain("지리산", 35.34, 127.73)
    private val naejang = mountain("내장산", 35.48, 126.89, "단풍이 아름다운 산")
    private val myeongseong = mountain("명성산", 38.11, 127.33, "억새 군락")
    private val top100 = listOf(garisan, yonghwa, samak, jiri, naejang, myeongseong)
    private val recommend = RecommendNextMountainsUseCase()
    private fun anchorOf(m: Mountain) = RecommendAnchor(m.id, m.name, GeoPoint(m.latitude!!, m.longitude!!))
    private val autumn = LocalDate.parse("2026-11-30")

    @Test
    fun `two nearest unclimbed from the latest climb, then season picks`() {
        val picks = recommend(top100, listOf(record(garisan, "2026-11-25")), anchorOf(garisan), autumn)
        val near = picks.filter { it.reason is Reason.Near }.map { it.mountain.name }
        assertEquals(listOf("용화산", "삼악산"), near)
        assertEquals("가리산", (picks.first().reason as Reason.Near).fromName)
        val season = picks.filter { it.reason is Reason.InSeason }
        assertEquals(listOf("내장산" to "단풍", "명성산" to "억새"), season.map { it.mountain.name to (it.reason as Reason.InSeason).keyword })
        assertTrue(season.all { (it.reason as Reason.InSeason).season == Season.AUTUMN })
    }

    @Test
    fun `climbed mountains are not recommended`() {
        val picks = recommend(top100, listOf(record(garisan, "2026-11-25"), record(yonghwa, "2026-10-01")), anchorOf(garisan), autumn)
        assertTrue(picks.none { it.mountain.name in setOf("가리산", "용화산") })
    }

    @Test
    fun `no records - season picks only`() {
        val picks = recommend(top100, emptyList(), anchor = null, today = autumn)
        assertTrue(picks.all { it.reason is Reason.InSeason })
        assertEquals(setOf("내장산", "명성산"), picks.map { it.mountain.name }.toSet())
    }

    @Test
    fun `all climbed - visited allowed except the latest one`() {
        val records = top100.mapIndexed { i, m -> record(m, "2026-0${(i % 9) + 1}-01") } + record(garisan, "2026-11-25")
        val picks = recommend(top100, records, anchorOf(garisan), autumn)
        assertTrue(picks.isNotEmpty())
        assertTrue(picks.none { it.mountain.name == "가리산" })
    }

    @Test
    fun `no duplicate between near and season picks`() {
        // 명성산 is both near-ish and in season
        val picks = recommend(top100, listOf(record(garisan, "2026-11-25")), anchorOf(garisan), autumn)
        assertEquals(picks.size, picks.map { it.mountain.id }.distinct().size)
    }

    @Test
    fun `other mountain as anchor - distance from its geocoded point and name`() {
        // 청계산 (과천), latest climb, not in the top 100
        val anchor = RecommendAnchor("forest-1", "청계산", GeoPoint(37.43, 127.03))
        val picks = recommend(top100, listOf(record(garisan, "2026-11-25")), anchor, autumn)
        val near = picks.filter { it.reason is Reason.Near }
        assertEquals("청계산", (near.first().reason as Reason.Near).fromName)
        // 삼악산 is the closest unclimbed one to 과천 here
        assertEquals("삼악산", near.first().mountain.name)
    }

    @Test
    fun `latest top 100 anchor is the fallback`() {
        val records = listOf(record(garisan, "2026-11-25"), record(jiri, "2026-10-01"))
        assertEquals("가리산", RecommendNextMountainsUseCase.latestTop100Anchor(top100, records)?.name)
    }
}
