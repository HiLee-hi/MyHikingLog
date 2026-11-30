package com.myhiking.log.presentation.stamp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.StampBoard
import com.myhiking.log.domain.model.StampFilter
import com.myhiking.log.domain.usecase.BuildStampBoardUseCase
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StampsUiState(
    val loading: Boolean = true,
    // top 100 asset failed
    val failed: Boolean = false,
    val recordStatus: LoadStatus = LoadStatus.IDLE,
    val board: StampBoard = StampBoard(),
    val filter: StampFilter = StampFilter.ALL
) {
    val ready: Boolean get() = !loading && !failed
    val shown get() = board.filter(filter)
}

// shared by the board and the other mountains list (one per back stack entry)
@HiltViewModel
class StampsViewModel @Inject constructor(
    private val getTop100Mountains: GetTop100MountainsUseCase,
    observeSummitRecords: ObserveSummitRecordsUseCase,
    private val syncSummitRecords: SyncSummitRecordsUseCase,
    private val buildStampBoard: BuildStampBoardUseCase
) : ViewModel() {

    private val top100 = MutableStateFlow<List<Mountain>?>(null)
    private val failed = MutableStateFlow(false)
    private val filter = MutableStateFlow(StampFilter.ALL)

    val uiState: StateFlow<StampsUiState> =
        combine(top100, failed, observeSummitRecords(), filter) { mountains, failed, records, filter ->
            StampsUiState(
                loading = mountains == null && !failed,
                failed = failed,
                recordStatus = records.status,
                // no top 100 yet -> every record would look like another mountain
                board = mountains?.let { buildStampBoard(it, records.items) } ?: StampBoard(),
                filter = filter
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StampsUiState())

    init {
        load()
    }

    fun load() {
        failed.value = false
        viewModelScope.launch {
            runCatching { getTop100Mountains() }
                .onSuccess { top100.value = it }
                .onFailure {
                    AppLogger.e("VM_STAMPS", "Loading top 100 failed: ${it.message}", it)
                    failed.value = true
                }
        }
    }

    fun retryRecords() {
        viewModelScope.launch {
            runCatching { syncSummitRecords(signedIn = true) }
                .onFailure { AppLogger.w("VM_STAMPS", "Summit retry failed: ${it.message}") }
        }
    }

    fun onFilterChange(value: StampFilter) = filter.update { value }
}
