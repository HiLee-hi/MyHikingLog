package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.Stamp
import com.myhiking.log.domain.model.StampBoard
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.VisitedMountain
import javax.inject.Inject

// top 100 -> stamps (가나다), the rest -> others. matched by mountain id
class BuildStampBoardUseCase @Inject constructor() {

    operator fun invoke(top100: List<Mountain>, records: List<SummitRecord>): StampBoard {
        val byMountain = records.groupBy { it.mountainId }
        val stamps = top100
            .sortedBy { it.name }
            .map { Stamp(it, byMountain[it.id]?.size ?: 0) }
        val top100Ids = top100.mapTo(HashSet()) { it.id }
        val others = byMountain
            .filterKeys { it !in top100Ids }
            .map { (id, list) ->
                // newest record has the freshest snapshot
                val latest = list.maxWith(compareBy({ it.climbedOn }, { it.createdAt }))
                VisitedMountain(
                    mountainId = id,
                    name = latest.mountainName,
                    provinces = latest.provinces,
                    heightMeters = latest.mountainHeightMeters,
                    count = list.size,
                    lastClimbedOn = latest.climbedOn
                )
            }
            .sortedWith(compareByDescending<VisitedMountain> { it.lastClimbedOn }.thenBy { it.name })
        return StampBoard(stamps, others)
    }
}
