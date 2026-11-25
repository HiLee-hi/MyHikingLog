package com.myhiking.log.domain.model

// first page only, totalCount can be bigger
// fetchedCount = raw API rows, before dedupe / top 100 merge
data class MountainSearchPage(
    val mountains: List<Mountain>,
    val totalCount: Int,
    val fetchedCount: Int = mountains.size
) {
    val truncated: Boolean get() = fetchedCount in 1 until totalCount
}
