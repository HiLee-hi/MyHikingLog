package com.myhiking.log.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myhiking.log.R
import com.myhiking.log.domain.model.UserProfile
import com.myhiking.log.domain.usecase.ObserveCurrentUserUseCase
import com.myhiking.log.domain.usecase.ObservePendingSummitRecordsUseCase
import com.myhiking.log.domain.usecase.SignInWithEmailUseCase
import com.myhiking.log.domain.usecase.SignInWithGoogleUseCase
import com.myhiking.log.domain.usecase.SignOutUseCase
import com.myhiking.log.domain.usecase.SignUpWithEmailUseCase
import com.myhiking.log.presentation.ui.UiText
import com.myhiking.log.presentation.ui.toUiText
import com.myhiking.log.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class EmailAuthUiState {
    object Idle : EmailAuthUiState()
    object Loading : EmailAuthUiState()
    object Success : EmailAuthUiState()                  // signed in
    object EmailVerificationRequired : EmailAuthUiState() // signed up, email not verified
    data class Error(val message: UiText) : EmailAuthUiState()
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val signInWithEmailUseCase: SignInWithEmailUseCase,
    private val signUpWithEmailUseCase: SignUpWithEmailUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val signOutUseCase: SignOutUseCase,
    observePendingSummitRecords: ObservePendingSummitRecordsUseCase
) : ViewModel() {

    private val pendingRecords = observePendingSummitRecords()

    val pendingCount: StateFlow<Int> = pendingRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // unsent records at sign-out -> ask first. null = no dialog
    private val _signOutWarning = MutableStateFlow<Int?>(null)
    val signOutWarning: StateFlow<Int?> = _signOutWarning.asStateFlow()

    val currentUser: StateFlow<UserProfile?> = observeCurrentUserUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _emailAuthUiState = MutableStateFlow<EmailAuthUiState>(EmailAuthUiState.Idle)
    val emailAuthUiState: StateFlow<EmailAuthUiState> = _emailAuthUiState.asStateFlow()

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _emailAuthUiState.value = EmailAuthUiState.Loading
            AppLogger.i("VM_PROFILE", "Email sign-in requested: ${AppLogger.maskEmail(email)}")
            runCatching { signInWithEmailUseCase(email, password) }
                .onSuccess {
                    AppLogger.i("VM_PROFILE", "Email sign-in success")
                    _emailAuthUiState.value = EmailAuthUiState.Success
                }
                .onFailure { e ->
                    AppLogger.e("VM_PROFILE", "Email sign-in failed: ${e.message}", e)
                    _emailAuthUiState.value = EmailAuthUiState.Error(
                        e.toUiText(R.string.error_sign_in_failed)
                    )
                }
        }
    }

    fun signUpWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _emailAuthUiState.value = EmailAuthUiState.Loading
            AppLogger.i("VM_PROFILE", "Email sign-up requested: ${AppLogger.maskEmail(email)}")
            runCatching { signUpWithEmailUseCase(email, password) }
                .onSuccess {
                    AppLogger.i("VM_PROFILE", "Email sign-up success — verification required")
                    // not Success yet, email not verified
                    _emailAuthUiState.value = EmailAuthUiState.EmailVerificationRequired
                }
                .onFailure { e ->
                    AppLogger.e("VM_PROFILE", "Email sign-up failed: ${e.message}", e)
                    _emailAuthUiState.value = EmailAuthUiState.Error(
                        e.toUiText(R.string.error_sign_up_failed)
                    )
                }
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            AppLogger.i("VM_PROFILE", "Google sign-in requested")
            runCatching { signInWithGoogleUseCase() }
                .onSuccess { AppLogger.i("VM_PROFILE", "Google sign-in success") }
                .onFailure { AppLogger.e("VM_PROFILE", "Google sign-in failed: ${it.message}", it) }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            val pending = pendingRecords.first()
            if (pending > 0) {
                AppLogger.i("VM_PROFILE", "Sign-out with $pending unsent records -> confirm")
                _signOutWarning.value = pending
            } else {
                doSignOut()
            }
        }
    }

    fun confirmSignOut() {
        _signOutWarning.value = null
        doSignOut()
    }

    fun dismissSignOutWarning() {
        _signOutWarning.value = null
    }

    private fun doSignOut() {
        viewModelScope.launch {
            AppLogger.i("VM_PROFILE", "Sign-out requested")
            runCatching { signOutUseCase() }
                .onSuccess { AppLogger.i("VM_PROFILE", "Sign-out success") }
                .onFailure { AppLogger.e("VM_PROFILE", "Sign-out failed: ${it.message}", it) }
        }
    }

    fun resetEmailAuthState() {
        _emailAuthUiState.value = EmailAuthUiState.Idle
    }
}
