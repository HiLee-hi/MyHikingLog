package com.myhiking.log.domain.model

data class GeoPoint(val latitude: Double, val longitude: Double)

// top 100 only. API mountains go through LocateMountainsUseCase
val Mountain.point: GeoPoint?
    get() = if (latitude != null && longitude != null) GeoPoint(latitude, longitude) else null
