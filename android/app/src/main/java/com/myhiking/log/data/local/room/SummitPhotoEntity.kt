package com.myhiking.log.data.local.room

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// upload state per photo. file: SummitPhotoStore, order: SummitRecordEntity.photoIds
@Entity(tableName = "summit_photos", indices = [Index("recordId")])
data class SummitPhotoEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val recordId: String,
    // in storage
    val uploaded: Boolean,
    // dropped from its record -> storage + local file deleted on the next sync
    val removed: Boolean
)
