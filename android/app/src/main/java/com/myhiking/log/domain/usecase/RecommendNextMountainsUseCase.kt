package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.NextMountain
import com.myhiking.log.domain.model.Season
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.point
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// latest climbed mountain + where it is. other mountains: geocoded point
data class RecommendAnchor(val mountainId: String, val name: String, val point: GeoPoint)

// unclimbed top 100: 2 near the anchor (latest climb) + 2 for this season
// all 100 climbed -> visited ones allowed, only the anchor is skipped
// no anchor (no records / location not known yet) -> season picks only
class RecommendNextMountainsUseCase @Inject constructor() {

    operator fun invoke(
        top100: List<Mountain>,
        records: List<SummitRecord>,
        anchor: RecommendAnchor?,
        today: LocalDate = LocalDate.now()
    ): List<NextMountain> {
        val visited = records.mapTo(HashSet()) { it.mountainId }
        val unclimbed = top100.filter { it.id !in visited }
        val candidates = unclimbed.ifEmpty { top100.filter { it.id != anchor?.mountainId } }

        val picks = mutableListOf<NextMountain>()
        if (anchor != null) {
            candidates
                .mapNotNull { m -> m.point?.let { m to distanceKm(anchor.point, it) } }
                .sortedBy { it.second }
                .take(NEAR_COUNT)
                .forEach { (m, km) -> picks += NextMountain(m, NextMountain.Reason.Near(anchor.name, km.roundToInt())) }
        }
        val season = Season.of(today.month)
        val taken = picks.mapTo(HashSet()) { it.mountain.id }
        val seasonCount = if (picks.isEmpty()) TOTAL else TOTAL - picks.size
        candidates
            .filter { it.id !in taken }
            .mapNotNull { m -> seasonKeyword(m, season)?.let { m to it } }
            // summer words (계곡 / 폭포) are everywhere -> shorter course first. else keyword order, then name
            .sortedWith(
                compareBy<Pair<Mountain, String>> { (m, _) -> if (season == Season.SUMMER) m.recommendedCourse?.minutes ?: Int.MAX_VALUE else 0 }
                    .thenBy { (_, word) -> Keywords.getValue(season).indexOf(word) }
                    .thenBy { (m, _) -> m.name }
            )
            .take(seasonCount)
            .forEach { (m, word) -> picks += NextMountain(m, NextMountain.Reason.InSeason(season, word)) }
        return picks
    }

    private fun seasonKeyword(mountain: Mountain, season: Season): String? {
        val text = mountain.selectionReason + " " + mountain.overview
        return Keywords.getValue(season).firstOrNull { it in text }
    }

    companion object {
        const val NEAR_COUNT = 2

        // records come newest first (same day -> saved later first)
        fun latest(records: List<SummitRecord>): SummitRecord? = records.firstOrNull()

        // latest top 100 climb, fallback when the latest one can't be placed
        fun latestTop100Anchor(top100: List<Mountain>, records: List<SummitRecord>): RecommendAnchor? {
            val byId = top100.associateBy { it.id }
            return records.firstNotNullOfOrNull { r -> byId[r.mountainId]?.let { m -> m.point?.let { RecommendAnchor(m.id, m.name, it) } } }
        }

        const val TOTAL = 4

        // first match is shown on the chip, so the most telling word goes first
        val Keywords: Map<Season, List<String>> = mapOf(
            Season.SPRING to listOf("철쭉", "진달래", "벚꽃"),
            Season.SUMMER to listOf("계곡", "폭포"),
            Season.AUTUMN to listOf("단풍", "억새"),
            Season.WINTER to listOf("상고대", "눈꽃", "설경"),
        )

        // haversine
        fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
            val r = 6371.0
            val dLat = Math.toRadians(b.latitude - a.latitude)
            val dLng = Math.toRadians(b.longitude - a.longitude)
            val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLng / 2).pow(2)
            return 2 * r * asin(sqrt(h))
        }
    }
}
