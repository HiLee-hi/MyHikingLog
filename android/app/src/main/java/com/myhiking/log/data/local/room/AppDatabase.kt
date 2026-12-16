package com.myhiking.log.data.local.room

import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase

// per user: server updated_at of the last pulled row ("" = pulled once, nothing yet)
@Entity(tableName = "summit_sync_state")
data class SummitSyncStateEntity(
    @PrimaryKey val userId: String,
    val pulledUntil: String
)

@Database(
    entities = [SummitRecordEntity::class, SummitSyncStateEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun summitRecordDao(): SummitRecordDao

    companion object {
        const val NAME = "acorn_log.db"
    }
}
