package com.myhiking.log.presentation.stamp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.StampBoard
import com.myhiking.log.domain.model.point
import com.myhiking.log.domain.usecase.BuildStampBoardUseCase
import com.myhiking.log.domain.usecase.FindMountainUseCase
import com.myhiking.log.domain.usecase.GetTop100MountainsUseCase
import com.myhiking.log.domain.usecase.LocateMountainsUseCase
import com.myhiking.log.domain.usecase.ObserveSummitRecordsUseCase
import com.myhiking.log.presentation.map.MapPin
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

// what the bottom card shows for a pin
data class StampMapEntry(
    val id: String,
    val name: String,
    val provinces: List<String>,
    val heightMeters: Double?,
    val count: Int,
    val lastClimbedOn: LocalDate?,
    val isOther: Boolean
)

data class StampsMapUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val pins: List<MapPin> = emptyList(),
    val entries: Map<String, StampMapEntry> = emptyMap(),
    val collected: Int = 0,
    val top100Total: Int = 0,
    val others: Int = 0,
    val notYet: Int = 0,
    val locating: Boolean = false,
    // other mountains with no location
    val missing: Int = 0
) {
    val visited: Int get() = collected + others
}

// top 100 (bundled coords) + other mountains from records (geocoded by address)
@HiltViewModel
class StampsMapViewModel @Inject constructor(
    private val getTop100Mountains: GetTop100MountainsUseCase,
    observeSummitRecords: ObserveSummitRecordsUseCase,
    private val buildStampBoard: BuildStampBoardUseCase,
    private val findMountain: FindMountainUseCase,
    private val locateMountains: LocateMountainsUseCase
) : ViewModel() {

    private val top100 = MutableStateFlow<List<Mountain>?>(null)
    private val failed = MutableStateFlow(false)
    // other mountain id -> point, null = not found
    private val otherPoints = MutableStateFlow<Map<String, GeoPoint?>>(emptyMap())
    private val locating = MutableStateFlow(false)
    private val records = observeSummitRecords()

    private val board = combine(top100, records) { mountains, r ->
        mountains?.let { buildStampBoard(it, r.items) }
    }

    val uiState: StateFlow<StampsMapUiState> =
        combine(board, failed, otherPoints, locating, records) { board, failed, points, locating, r ->
            if (board == null) return@combine StampsMapUiState(loading = !failed, failed = failed)
            val lastClimbed = r.items.groupBy { it.mountainId }.mapValues { (_, list) -> list.maxOf { it.climbedOn } }
            build(board, points, lastClimbed, locating)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StampsMapUiState())

    init {
        load()
        viewModelScope.launch { locateOthers() }
    }

    fun load() {
        failed.value = false
        viewModelScope.launch {
            runCatching { getTop100Mountains() }
                .onSuccess { top100.value = it }
                .onFailure {
                    AppLogger.e("VM_STAMPS_MAP", "Loading top 100 failed: ${it.message}", it)
                    failed.value = true
                }
        }
    }

    // records only keep a snapshot -> look the mountain up by name for its address, then geocode
    private suspend fun locateOthers() {
        board.map { b -> b?.others.orEmpty().map { it.mountainId to it.name } }
            .distinctUntilChanged()
            .collectLatest { others ->
                val need = others.filter { (id, _) -> id !in otherPoints.value }
                if (need.isEmpty()) return@collectLatest
                locating.value = true
                try {
                    val mountains = need.mapNotNull { (id, name) ->
                        runCatching { findMountain(id, name) }.getOrNull()
                    }
                    val found = runCatching { locateMountains(mountains) }
                        .onFailure { AppLogger.e("VM_STAMPS_MAP", "Locate failed: ${it.message}", it) }
                        .getOrDefault(emptyMap())
                    // not found by name either -> nothing to place
                    val unknown = need.map { it.first }.filter { id -> mountains.none { it.id == id } }
                    otherPoints.update { it + found + unknown.associateWith { null } }
                    AppLogger.i("VM_STAMPS_MAP", "Other mountains placed ${found.count { it.value != null }} of ${need.size}")
                } finally {
                    locating.value = false
                }
            }
    }

    private fun build(
        board: StampBoard,
        points: Map<String, GeoPoint?>,
        lastClimbed: Map<String, LocalDate>,
        locating: Boolean
    ): StampsMapUiState {
        val stampPins = board.stamps.mapNotNull { stamp ->
            stamp.mountain.point?.let { MapPin(stamp.mountain.id, stamp.mountain.name, it, visited = stamp.collected) }
        }
        val otherPins = board.others.mapNotNull { other ->
            points[other.mountainId]?.let { MapPin(other.mountainId, other.name, it, visited = true) }
        }
        val entries = board.stamps.associate { s ->
            s.mountain.id to StampMapEntry(
                s.mountain.id, s.mountain.name, s.mountain.provinces, s.mountain.heightMeters,
                s.count, lastClimbed[s.mountain.id], isOther = false
            )
        } + board.others.associate { o ->
            o.mountainId to StampMapEntry(o.mountainId, o.name, o.provinces, o.heightMeters, o.count, o.lastClimbedOn, isOther = true)
        }
        return StampsMapUiState(
            loading = false,
            // not-yet pins first -> visited drawn on top
            pins = stampPins.sortedBy { it.visited } + otherPins,
            entries = entries,
            collected = board.collected,
            top100Total = board.stamps.size,
            others = board.others.size,
            notYet = board.stamps.size - board.collected,
            locating = locating,
            missing = board.others.count { it.mountainId in points && points[it.mountainId] == null }
        )
    }
}
