package com.myhiking.log.domain.model

// home "다음에 오를 산" pick + why it was picked
data class NextMountain(val mountain: Mountain, val reason: Reason) {
    sealed interface Reason {
        // from = latest climbed mountain with coords
        data class Near(val fromName: String, val km: Int) : Reason
        // keyword found in 선정 이유 / 개요
        data class InSeason(val season: Season, val keyword: String) : Reason
    }
}
