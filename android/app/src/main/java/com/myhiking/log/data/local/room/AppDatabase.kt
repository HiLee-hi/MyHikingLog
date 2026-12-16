package com.myhiking.log.data.local.room

import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// per user: server updated_at of the last pulled row ("" = pulled once, nothing yet)
@Entity(tableName = "summit_sync_state")
data class SummitSyncStateEntity(
    @PrimaryKey val userId: String,
    val pulledUntil: String
)

@Database(
    entities = [SummitRecordEntity::class, SummitSyncStateEntity::class, SummitPhotoEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun summitRecordDao(): SummitRecordDao

    companion object {
        const val NAME = "acorn_log.db"

        // step 7: photos
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE summit_records ADD COLUMN photoIds TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS summit_photos (id TEXT NOT NULL, userId TEXT NOT NULL, recordId TEXT NOT NULL, " +
                        "uploaded INTEGER NOT NULL, removed INTEGER NOT NULL, PRIMARY KEY(id))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_summit_photos_recordId ON summit_photos (recordId)")
            }
        }
    }
}
