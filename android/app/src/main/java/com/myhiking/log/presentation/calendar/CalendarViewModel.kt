package com.myhiking.log.presentation.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.usecase.ObserveSummitRecordsUseCase
import com.myhiking.log.domain.usecase.SyncSummitRecordsUseCase
import com.myhiking.log.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val recordStatus: LoadStatus = LoadStatus.IDLE,
    // days of this month with records, newest first per day
    val days: Map<LocalDate, List<SummitRecord>> = emptyMap(),
    val selected: LocalDate? = null
) {
    val canGoNext: Boolean get() = month < YearMonth.now()
    val selectedRecords: List<SummitRecord> get() = selected?.let { days[it] }.orEmpty()
}

// month + picked day kept in SavedStateHandle (back from a record keeps the view)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    observeSummitRecords: ObserveSummitRecordsUseCase,
    private val syncSummitRecords: SyncSummitRecordsUseCase,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val month = savedState.getStateFlow(KEY_MONTH, YearMonth.now().toString())
    // "" = not picked -> latest climbed day of the month
    private val picked = savedState.getStateFlow(KEY_PICKED, "")

    val uiState: StateFlow<CalendarUiState> =
        combine(observeSummitRecords(), month, picked) { records, monthText, pickedText ->
            val shown = YearMonth.parse(monthText)
            val days = records.items
                .filter { YearMonth.from(it.climbedOn) == shown }
                .groupBy { it.climbedOn }
            val pickedDay = pickedText.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)?.takeIf { YearMonth.from(it) == shown }
            CalendarUiState(
                month = shown,
                recordStatus = records.status,
                days = days,
                selected = pickedDay ?: days.keys.maxOrNull()
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun onMonthChange(delta: Long) {
        val next = YearMonth.parse(month.value).plusMonths(delta)
        if (next > YearMonth.now()) return
        savedState[KEY_MONTH] = next.toString()
        savedState[KEY_PICKED] = ""
    }

    fun onDayClick(day: LocalDate) {
        savedState[KEY_PICKED] = day.toString()
    }

    fun retry() {
        viewModelScope.launch {
            runCatching { syncSummitRecords(signedIn = true) }
                .onFailure { AppLogger.w("VM_CALENDAR", "Summit retry failed: ${it.message}") }
        }
    }

    private companion object {
        const val KEY_MONTH = "month"
        const val KEY_PICKED = "picked"
    }
}
