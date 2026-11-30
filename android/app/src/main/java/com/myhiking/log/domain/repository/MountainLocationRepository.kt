package com.myhiking.log.domain.repository

import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain

interface MountainLocationRepository {
    // address -> point via geocode edge function. id -> null = address not found
    // ids missing from the result = request failed, try again later
    suspend fun locate(mountains: List<Mountain>): Map<String, GeoPoint?>
}
