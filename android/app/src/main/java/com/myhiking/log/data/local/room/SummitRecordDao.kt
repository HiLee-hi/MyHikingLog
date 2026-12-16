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

    // photos

    @Query("SELECT * FROM summit_photos WHERE userId = :userId")
    fun observePhotos(userId: String): Flow<List<SummitPhotoEntity>>

    @Query("SELECT * FROM summit_photos WHERE recordId = :recordId")
    suspend fun photosOf(recordId: String): List<SummitPhotoEntity>

    @Query("SELECT id FROM summit_photos")
    suspend fun allPhotoIds(): List<String>

    @Query("SELECT id FROM summit_photos WHERE id IN (:ids)")
    suspend fun knownPhotoIds(ids: List<String>): List<String>

    @Upsert
    suspend fun upsertPhoto(entity: SummitPhotoEntity)

    @Query("UPDATE summit_photos SET removed = 1 WHERE recordId = :recordId")
    suspend fun markPhotosRemoved(recordId: String)

    @Query("UPDATE summit_photos SET uploaded = 1 WHERE id = :id")
    suspend fun markPhotoUploaded(id: String)

    @Query("SELECT * FROM summit_photos WHERE recordId = :recordId AND uploaded = 0 AND removed = 0")
    suspend fun photosToUpload(recordId: String): List<SummitPhotoEntity>

    @Query("SELECT * FROM summit_photos WHERE userId = :userId AND removed = 1")
    suspend fun removedPhotos(userId: String): List<SummitPhotoEntity>

    // file may still be missing on this device
    @Query("SELECT * FROM summit_photos WHERE userId = :userId AND uploaded = 1 AND removed = 0")
    suspend fun uploadedPhotos(userId: String): List<SummitPhotoEntity>

    @Query("DELETE FROM summit_photos WHERE id IN (:ids)")
    suspend fun deletePhotos(ids: List<String>)

    @Query("DELETE FROM summit_photos")
    suspend fun deleteAllPhotos()

    @Query("DELETE FROM summit_sync_state")
    suspend fun deleteAllSyncState()
}
