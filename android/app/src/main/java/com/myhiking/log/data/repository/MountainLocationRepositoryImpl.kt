package com.myhiking.log.data.repository

import com.myhiking.log.data.remote.supabase.GeocodeItem
import com.myhiking.log.data.remote.supabase.GeocodeRequest
import com.myhiking.log.data.remote.supabase.GeocodeResponse
import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.repository.MountainLocationRepository
import com.myhiking.log.util.AppLogger
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.functions.Functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

// server caches in mountain_coords, app caches for the session
class MountainLocationRepositoryImpl @Inject constructor(
    private val functions: Functions,
    private val auth: Auth
) : MountainLocationRepository {

    // Optional: ConcurrentHashMap can't hold null
    private val cache = ConcurrentHashMap<String, Optional>()
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun locate(mountains: List<Mountain>): Map<String, GeoPoint?> {
        // function is for signed-in users only, don't spend a 401 round trip
        if (auth.currentSessionOrNull() == null) return emptyMap()
        val result = mutableMapOf<String, GeoPoint?>()
        val missing = mutableListOf<Mountain>()
        mountains.forEach { m ->
            val hit = cache[m.id]
            if (hit != null) result[m.id] = hit.point else missing += m
        }
        // one call per chunk, function caps the batch size
        missing.distinctBy { it.id }.chunked(BATCH).forEach { chunk ->
            runCatching {
                val response = functions.invoke(
                    function = FUNCTION,
                    body = GeocodeRequest(chunk.map { GeocodeItem(it.id, it.address) })
                )
                json.decodeFromString<GeocodeResponse>(response.bodyAsText())
            }.onSuccess { body ->
                body.results.forEach { r ->
                    val point = if (r.lat != null && r.lng != null) GeoPoint(r.lat, r.lng) else null
                    cache[r.id] = Optional(point)
                    result[r.id] = point
                }
                AppLogger.i("REPO_LOCATION", "Geocoded ${body.results.size} of ${chunk.size}, found ${body.results.count { it.lat != null }}")
            }.onFailure {
                // left out of the result -> caller can retry
                AppLogger.e("REPO_LOCATION", "Geocode failed: ${it.message}", it)
            }
        }
        return result
    }

    private class Optional(val point: GeoPoint?)

    private companion object {
        const val FUNCTION = "geocode"
        const val BATCH = 50
    }
}
