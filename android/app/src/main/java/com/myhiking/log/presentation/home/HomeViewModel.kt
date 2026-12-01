package com.myhiking.log.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.NextMountain
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.SummitRecords
import com.myhiking.log.domain.model.point
import com.myhiking.log.domain.usecase.BuildSummitStatsUseCase
import com.myhiking.log.domain.usecase.FindMountainUseCase
import com.myhiking.log.domain.usecase.GetTop100MountainsUseCase
import com.myhiking.log.domain.usecase.LocateMountainsUseCase
import com.myhiking.log.domain.usecase.ObserveSummitRecordsUseCase
import com.myhiking.log.domain.usecase.RecommendAnchor
import com.myhiking.log.domain.usecase.RecommendNextMountainsUseCase
import com.myhiking.log.domain.usecase.SyncSummitRecordsUseCase
import com.myhiking.log.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val records: SummitRecords = SummitRecords(),
    val yearMountains: Int = 0,
    val yearRecords: Int = 0,
    // top 100 stamps, all time
    val collected: Int = 0,
    val top100Total: Int = 0,
    // newest first, home row
    val recent: List<SummitRecord> = emptyList(),
    val next: List<NextMountain> = emptyList(),
    val allCollected: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeSummitRecords: ObserveSummitRecordsUseCase,
    private val syncSummitRecords: SyncSummitRecordsUseCase,
    private val getTop100Mountains: GetTop100MountainsUseCase,
    private val findMountain: FindMountainUseCase,
    private val locateMountains: LocateMountainsUseCase,
    private val buildStats: BuildSummitStatsUseCase,
    private val recommend: RecommendNextMountainsUseCase
) : ViewModel() {

    private val top100 = MutableStateFlow<List<Mountain>>(emptyList())
    // signed out -> records are empty, picks still work (season only)
    private val signedIn = MutableStateFlow(false)
    // other (non top 100) mountain id -> geocoded point, null = couldn't place it
    private val otherPoints = MutableStateFlow<Map<String, GeoPoint?>>(emptyMap())
    private val records = observeSummitRecords()

    val uiState: StateFlow<HomeUiState> =
        combine(records, top100, signedIn, otherPoints) { records, mountains, signed, points ->
            val items = if (signed) records.items else emptyList()
            val stats = buildStats(items, LocalDate.now().year)
            val collected = items.filter { it.isTop100 }.distinctBy { it.mountainId }.size
            HomeUiState(
                records = if (signed) records else SummitRecords(),
                yearMountains = stats.mountains,
                yearRecords = stats.records,
                collected = collected,
                top100Total = mountains.size,
                recent = items.take(RECENT_COUNT),
                next = if (mountains.isEmpty()) emptyList() else recommend(mountains, items, anchor(mountains, items, points)),
                allCollected = mountains.isNotEmpty() && collected >= mountains.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        viewModelScope.launch {
            runCatching { getTop100Mountains() }
                .onSuccess { top100.value = it }
                .onFailure { AppLogger.e("VM_HOME", "Loading top 100 failed: ${it.message}", it) }
        }
        viewModelScope.launch { placeLatestOther() }
    }

    // latest climb decides "near". top 100 -> bundled coords, other -> geocoded (approximate)
    // other not placed yet -> null (season picks only for now), couldn't place -> latest top 100 climb
    private fun anchor(top100: List<Mountain>, items: List<SummitRecord>, points: Map<String, GeoPoint?>): RecommendAnchor? {
        val latest = RecommendNextMountainsUseCase.latest(items) ?: return null
        top100.firstOrNull { it.id == latest.mountainId }?.let { m ->
            return m.point?.let { RecommendAnchor(m.id, m.name, it) }
        }
        if (latest.mountainId !in points) return null
        return points[latest.mountainId]?.let { RecommendAnchor(latest.mountainId, latest.mountainName, it) }
            ?: RecommendNextMountainsUseCase.latestTop100Anchor(top100, items)
    }

    // latest record is another mountain -> look it up by name for the address, then geocode
    private suspend fun placeLatestOther() {
        combine(records, signedIn) { r, signed -> if (signed) r.items.firstOrNull() else null }
            .map { it?.takeIf { r -> !r.isTop100 } }
            .distinctUntilChanged { a, b -> a?.mountainId == b?.mountainId }
            .collectLatest { latest ->
                if (latest == null || latest.mountainId in otherPoints.value) return@collectLatest
                val mountain = runCatching { findMountain(latest.mountainId, latest.mountainName) }.getOrNull()
                val point = mountain?.let { m ->
                    runCatching { locateMountains(listOf(m)) }.getOrNull()?.let { found ->
                        // missing = request failed -> try again on the next visit
                        if (m.id !in found) return@collectLatest
                        found[m.id]
                    }
                }
                otherPoints.update { it + (latest.mountainId to point) }
                AppLogger.i("VM_HOME", "Latest climb ${latest.mountainName} placed=${point != null}")
            }
    }

    fun onSignedIn(value: Boolean) {
        signedIn.value = value
    }

    fun retry() {
        viewModelScope.launch {
            runCatching { syncSummitRecords(signedIn = true) }
                .onFailure { AppLogger.w("VM_HOME", "Summit retry failed: ${it.message}") }
        }
    }

    private companion object {
        const val RECENT_COUNT = 10
    }
}
