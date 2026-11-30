package com.myhiking.log.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.SummitStats
import com.myhiking.log.domain.usecase.BuildSummitStatsUseCase
import com.myhiking.log.domain.usecase.GetTop100MountainsUseCase
import com.myhiking.log.domain.usecase.ObserveSummitRecordsUseCase
import com.myhiking.log.domain.usecase.SyncSummitRecordsUseCase
import com.myhiking.log.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

// what the year chip points at. Default -> this year if it has records, else the latest
sealed interface StatsPeriod {
    data object Default : StatsPeriod
    data object All : StatsPeriod
    data class Year(val year: Int) : StatsPeriod
}

data class StatsUiState(
    val recordStatus: LoadStatus = LoadStatus.IDLE,
    // newest first, only years with records
    val years: List<Int> = emptyList(),
    // per year record counts for the menu
    val yearRecords: Map<Int, Int> = emptyMap(),
    val totalRecords: Int = 0,
    val stats: SummitStats? = null,
    // all time, top 100 only
    val collected: Int = 0,
    val top100Total: Int = 0
) {
    val empty: Boolean get() = recordStatus == LoadStatus.LOADED && totalRecords == 0
}

@HiltViewModel
class StatsViewModel @Inject constructor(
    observeSummitRecords: ObserveSummitRecordsUseCase,
    private val syncSummitRecords: SyncSummitRecordsUseCase,
    private val getTop100Mountains: GetTop100MountainsUseCase,
    private val buildStats: BuildSummitStatsUseCase
) : ViewModel() {

    private val period = MutableStateFlow<StatsPeriod>(StatsPeriod.Default)
    private val top100Total = MutableStateFlow(TOP100_FALLBACK)

    val uiState: StateFlow<StatsUiState> =
        combine(observeSummitRecords(), period, top100Total) { records, period, total ->
            val items = records.items
            val years = BuildSummitStatsUseCase.years(items)
            val year = when (period) {
                StatsPeriod.All -> null
                is StatsPeriod.Year -> period.year
                StatsPeriod.Default -> LocalDate.now().year.takeIf { it in years } ?: years.firstOrNull()
            }
            StatsUiState(
                recordStatus = records.status,
                years = years,
                yearRecords = items.groupingBy { it.climbedOn.year }.eachCount(),
                totalRecords = items.size,
                stats = if (items.isEmpty()) null else buildStats(items, year),
                collected = items.filter { it.isTop100 }.distinctBy { it.mountainId }.size,
                top100Total = total
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    init {
        viewModelScope.launch {
            runCatching { getTop100Mountains().size }
                .onSuccess { top100Total.value = it }
                .onFailure { AppLogger.w("VM_STATS", "Top 100 count failed: ${it.message}") }
        }
    }

    fun onPeriodChange(value: StatsPeriod) {
        period.value = value
    }

    fun retry() {
        viewModelScope.launch {
            runCatching { syncSummitRecords(signedIn = true) }
                .onFailure { AppLogger.w("VM_STATS", "Summit retry failed: ${it.message}") }
        }
    }

    private companion object {
        const val TOP100_FALLBACK = 100
    }
}
