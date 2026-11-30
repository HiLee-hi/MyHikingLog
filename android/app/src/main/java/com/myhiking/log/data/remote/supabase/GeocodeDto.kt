package com.myhiking.log.data.remote.supabase

import kotlinx.serialization.Serializable

// supabase/functions/geocode
@Serializable
data class GeocodeRequest(val mountains: List<GeocodeItem>)

@Serializable
data class GeocodeItem(val id: String, val address: String)

@Serializable
data class GeocodeResponse(val results: List<GeocodeResult> = emptyList())

// lat/lng null = address not found (cached on the server too)
@Serializable
data class GeocodeResult(val id: String, val lat: Double? = null, val lng: Double? = null)
