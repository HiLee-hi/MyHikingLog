package com.myhiking.log.data.local.room

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SummitRecordDao {

    // same order as SummitRecordOrder
    @Query("SELECT * FROM summit_records WHERE userId = :userId AND deletedAt IS NULL ORDER BY climbedOn DESC, createdAt DESC")
    fun observe(userId: String): Flow<List<SummitRecordEntity>>

    @Query("SELECT COUNT(*) FROM summit_records WHERE userId = :userId AND pending = 1")
    fun observePendingCount(userId: String): Flow<Int>

    @Query("SELECT * FROM summit_records WHERE id = :id")
    suspend fun get(id: String): SummitRecordEntity?

    @Query("SELECT * FROM summit_records WHERE userId = :userId AND pending = 1")
    suspend fun pending(userId: String): List<SummitRecordEntity>

    @Upsert
    suspend fun upsert(entity: SummitRecordEntity)

    @Query("UPDATE summit_records SET deletedAt = :now, editedAt = :now, pending = 1 WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long): Int

    @Query("DELETE FROM summit_records WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT pulledUntil FROM summit_sync_state WHERE userId = :userId")
    suspend fun pulledUntil(userId: String): String?

    @Query("INSERT OR REPLACE INTO summit_sync_state (userId, pulledUntil) VALUES (:userId, :pulledUntil)")
    suspend fun setPulledUntil(userId: String, pulledUntil: String)

    @Query("SELECT COUNT(*) FROM summit_sync_state WHERE userId = :userId")
    suspend fun hasPulled(userId: String): Int

    @Query("DELETE FROM summit_records")
    suspend fun deleteAllRecords()

    @Query("DELETE FROM summit_sync_state")
    suspend fun deleteAllSyncState()
}
