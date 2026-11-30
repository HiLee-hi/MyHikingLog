package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.repository.MountainLocationRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LocateMountainsUseCaseTest {

    private fun mountain(id: String, address: String = "", lat: Double? = null, lng: Double? = null) = Mountain(
        id = id, name = id, address = address, provinces = emptyList(), heightMeters = null,
        latitude = lat, longitude = lng, isTop100 = lat != null, hikingTime = null, difficulty = null,
        difficultyEstimated = false, selectionReason = "", overview = "", hikingPoints = "",
        courses = emptyList(), transport = ""
    )

    // records what was asked, answers from a fixed table
    private class FakeRepository(private val answers: Map<String, GeoPoint?>) : MountainLocationRepository {
        val asked = mutableListOf<String>()
        override suspend fun locate(mountains: List<Mountain>): Map<String, GeoPoint?> {
            asked += mountains.map { it.id }
            return mountains.filter { it.id in answers }.associate { it.id to answers[it.id] }
        }
    }

    @Test
    fun `top 100 coords are used as is, only others are geocoded`() = runTest {
        val repo = FakeRepository(mapOf("forest-1" to GeoPoint(37.9, 127.7)))
        val result = LocateMountainsUseCase(repo)(
            listOf(mountain("top100:설악산", lat = 38.1, lng = 128.4), mountain("forest-1", "강원도 춘천시"))
        )
        assertEquals(listOf("forest-1"), repo.asked)
        assertEquals(GeoPoint(38.1, 128.4), result["top100:설악산"])
        assertEquals(GeoPoint(37.9, 127.7), result["forest-1"])
    }

    @Test
    fun `blank address is not sent and counts as not found`() = runTest {
        val repo = FakeRepository(emptyMap())
        val result = LocateMountainsUseCase(repo)(listOf(mountain("forest-2")))
        assertEquals(emptyList<String>(), repo.asked)
        assertEquals(true, result.containsKey("forest-2"))
        assertEquals(null, result["forest-2"])
    }

    @Test
    fun `failed lookups stay out of the result so they can be retried`() = runTest {
        val repo = FakeRepository(mapOf("forest-3" to null))
        val result = LocateMountainsUseCase(repo)(listOf(mountain("forest-3", "경북 울릉군"), mountain("forest-4", "충북 괴산군")))
        // forest-3: not found (null), forest-4: request failed (missing)
        assertEquals(setOf("forest-3"), result.keys)
    }
}
