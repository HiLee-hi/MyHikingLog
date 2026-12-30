package com.myhiking.log.domain.repository

import com.myhiking.log.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUser: Flow<UserProfile?>
    suspend fun signInWithEmail(email: String, password: String)
    suspend fun signUpWithEmail(email: String, password: String)
    suspend fun signInWithGoogle()
    suspend fun signOut()
    // server deletes photos, records and the user; session cleared here
    suspend fun deleteAccount()
    fun isLoggedIn(): Boolean
}
