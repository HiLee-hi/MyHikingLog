package com.myhiking.log.domain.usecase

import com.myhiking.log.domain.model.SummitPhoto
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.SummitRecords
import com.myhiking.log.domain.model.UserProfile
import com.myhiking.log.domain.repository.AuthRepository
import com.myhiking.log.domain.repository.SummitRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DeleteAccountUseCaseTest {

    private class FakeAuth(private val fail: Boolean) : AuthRepository {
        var deleted = false
        override val currentUser: Flow<UserProfile?> = flowOf(null)
        override suspend fun signInWithEmail(email: String, password: String) = Unit
        override suspend fun signUpWithEmail(email: String, password: String) = Unit
        override suspend fun signInWithGoogle() = Unit
        override suspend fun signOut() = Unit
        override fun isLoggedIn() = true
        override suspend fun deleteAccount() {
            if (fail) throw IOException("offline")
            deleted = true
        }
    }

    private class FakeRecords : SummitRecordRepository {
        var wiped = false
        override val records: StateFlow<SummitRecords> = MutableStateFlow(SummitRecords())
        override val pendingCount: Flow<Int> = flowOf(0)
        override suspend fun refresh() = Unit
        override suspend fun save(record: SummitRecord) = record
        override suspend fun delete(id: String) = Unit
        override suspend fun importPhoto(source: String) = SummitPhoto(id = source, uri = null)
        override suspend fun discardPhotos(ids: List<String>) = Unit
        override fun clear() = Unit
        override suspend fun deleteLocalData() { wiped = true }
    }

    @Test
    fun `server deletion first, then device data`() = runTest {
        val auth = FakeAuth(fail = false)
        val records = FakeRecords()
        DeleteAccountUseCase(auth, records)()
        assertTrue(auth.deleted)
        assertTrue(records.wiped)
    }

    @Test
    fun `server failure keeps device data`() = runTest {
        val records = FakeRecords()
        val error = runCatching { DeleteAccountUseCase(FakeAuth(fail = true), records)() }.exceptionOrNull()
        assertEquals("offline", error?.message)
        assertFalse(records.wiped)
    }
}
