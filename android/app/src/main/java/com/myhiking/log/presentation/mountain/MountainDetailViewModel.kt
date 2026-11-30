package com.myhiking.log.presentation.mountain

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.SummitRecords
import com.myhiking.log.domain.usecase.FindMountainUseCase
import com.myhiking.log.domain.usecase.GetMountainPhotosUseCase
import com.myhiking.log.domain.usecase.ObserveSummitRecordsUseCase
import com.myhiking.log.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MountainDetailUiState(
    val loading: Boolean = true,
    val failed: Boolean = false,
    val mountain: Mountain? = null,
    val photos: List<String> = emptyList()
)

// detail opened outside the mountains tab (stamp board). nav args: mountainId, name
@HiltViewModel
class MountainDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val findMountain: FindMountainUseCase,
    private val getMountainPhotos: GetMountainPhotosUseCase,
    observeSummitRecords: ObserveSummitRecordsUseCase
) : ViewModel() {

    private val mountainId: String = checkNotNull(savedStateHandle[ARG_MOUNTAIN_ID])
    // API mountain not seen this session -> search by name
    private val name: String? = savedStateHandle[ARG_NAME]

    private val _uiState = MutableStateFlow(MountainDetailUiState())
    val uiState: StateFlow<MountainDetailUiState> = _uiState.asStateFlow()

    val records: StateFlow<SummitRecords> = observeSummitRecords()

    init {
        load()
    }

    fun load() {
        _uiState.value = MountainDetailUiState()
        viewModelScope.launch {
            val mountain = runCatching { findMountain(mountainId, name) }
                .onFailure { AppLogger.e("VM_MOUNTAIN_DETAIL", "Find failed: ${it.message}", it) }
                .getOrNull()
            if (mountain == null) {
                AppLogger.w("VM_MOUNTAIN_DETAIL", "Mountain not found: $mountainId")
                _uiState.value = MountainDetailUiState(loading = false, failed = true)
                return@launch
            }
            _uiState.value = MountainDetailUiState(loading = false, mountain = mountain)
            runCatching { getMountainPhotos(mountain) }
                .onSuccess { urls -> _uiState.update { it.copy(photos = urls) } }
                .onFailure { AppLogger.e("VM_MOUNTAIN_DETAIL", "Photos for ${mountain.name} failed: ${it.message}", it) }
        }
    }

    companion object {
        const val ARG_MOUNTAIN_ID = "mountainId"
        const val ARG_NAME = "name"
    }
}
