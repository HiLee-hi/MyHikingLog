package com.myhiking.log.presentation.summit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.usecase.ObserveSummitRecordsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface SummitRecordUiState {
    data object Loading : SummitRecordUiState
    data class Shown(val record: SummitRecord) : SummitRecordUiState
    // deleted (editor) or never loaded
    data object Missing : SummitRecordUiState
}

// read-only record. follows the session cache -> edits show up on return
@HiltViewModel
class SummitRecordViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeSummitRecords: ObserveSummitRecordsUseCase
) : ViewModel() {

    private val recordId: String = checkNotNull(savedStateHandle[ARG_RECORD_ID])

    val uiState: StateFlow<SummitRecordUiState> = observeSummitRecords()
        .map { records ->
            val record = records.items.firstOrNull { it.id == recordId }
            when {
                record != null -> SummitRecordUiState.Shown(record)
                records.status == LoadStatus.LOADING || records.status == LoadStatus.IDLE -> SummitRecordUiState.Loading
                else -> SummitRecordUiState.Missing
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SummitRecordUiState.Loading)

    val id: String get() = recordId

    companion object {
        const val ARG_RECORD_ID = "recordId"
    }
}
