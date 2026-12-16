package com.myhiking.log.data.local.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.myhiking.log.data.remote.supabase.SummitRecordDto
import com.myhiking.log.data.remote.supabase.SummitRecordWriteDto
import com.myhiking.log.data.remote.supabase.companionOf
import com.myhiking.log.data.remote.supabase.dbValue
import com.myhiking.log.data.remote.supabase.parseTimestamp
import com.myhiking.log.data.remote.supabase.weatherOf
import com.myhiking.log.domain.model.SummitPhoto
import com.myhiking.log.domain.model.SummitRecord
import java.time.Instant
import java.time.LocalDate

// local copy of summit_records. times in epoch millis
@Entity(tableName = "summit_records", indices = [Index("userId")])
data class SummitRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val mountainId: String,
    val mountainName: String,
    val mountainHeightMeters: Double?,
    val isTop100: Boolean,
    // "서울,경기"
    val provinces: String,
    // ISO date -> sorts as text
    val climbedOn: String,
    val course: String?,
    val durationMinutes: Int?,
    val weather: String?,
    val companion: String?,
    val rating: Int?,
    val comment: String?,
    // "id1,id2", first = cover
    @ColumnInfo(defaultValue = "")
    val photoIds: String,
    val createdAt: Long,
    // last edit on any device, newer one wins
    val editedAt: Long,
    // deleted here, not sent yet. pushed -> row removed
    val deletedAt: Long?,
    // changed here, not sent yet
    val pending: Boolean
)

val SummitRecordEntity.photoIdList: List<String> get() = photoIds.split(',').filter { it.isNotEmpty() }

fun SummitRecordEntity.toDomain(photos: List<SummitPhoto> = emptyList()) = SummitRecord(
    id = id,
    mountainId = mountainId,
    mountainName = mountainName,
    mountainHeightMeters = mountainHeightMeters,
    isTop100 = isTop100,
    provinces = provinces.split(',').filter { it.isNotEmpty() },
    climbedOn = LocalDate.parse(climbedOn),
    course = course,
    durationMinutes = durationMinutes,
    weather = weatherOf(weather),
    companion = companionOf(companion),
    rating = rating,
    comment = comment,
    photos = photos,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(editedAt),
    pending = pending
)

fun SummitRecord.toEntity(userId: String, createdAt: Long, editedAt: Long) = SummitRecordEntity(
    id = id,
    userId = userId,
    mountainId = mountainId,
    mountainName = mountainName,
    mountainHeightMeters = mountainHeightMeters,
    isTop100 = isTop100,
    provinces = provinces.joinToString(","),
    climbedOn = climbedOn.toString(),
    course = course,
    durationMinutes = durationMinutes,
    weather = weather?.dbValue,
    companion = companion?.dbValue,
    rating = rating,
    comment = comment,
    photoIds = photos.joinToString(",") { it.id },
    createdAt = createdAt,
    editedAt = editedAt,
    deletedAt = null,
    pending = true
)

// server row -> clean local row. missing times (old rows) -> 0, any local edit wins
fun SummitRecordDto.toEntity() = SummitRecordEntity(
    id = id,
    userId = userId,
    mountainId = mountainId,
    mountainName = mountainName,
    mountainHeightMeters = mountainHeightMeters,
    isTop100 = isTop100,
    provinces = provinces.joinToString(","),
    climbedOn = climbedOn,
    course = course,
    durationMinutes = durationMinutes,
    weather = weather,
    companion = companion,
    rating = rating,
    comment = comment,
    photoIds = photoIds.joinToString(","),
    createdAt = createdAt.millis(),
    editedAt = editedAt.millis(),
    deletedAt = deletedAt?.let { it.millis() },
    pending = false
)

fun SummitRecordEntity.toWriteDto() = SummitRecordWriteDto(
    id = id,
    userId = userId,
    mountainId = mountainId,
    mountainName = mountainName,
    mountainHeightMeters = mountainHeightMeters,
    isTop100 = isTop100,
    provinces = provinces.split(',').filter { it.isNotEmpty() },
    climbedOn = climbedOn,
    course = course,
    durationMinutes = durationMinutes,
    weather = weather,
    companion = companion,
    rating = rating,
    comment = comment,
    photoIds = photoIdList,
    createdAt = Instant.ofEpochMilli(createdAt).toString(),
    editedAt = Instant.ofEpochMilli(editedAt).toString(),
    deletedAt = deletedAt?.let { Instant.ofEpochMilli(it).toString() }
)

private fun String?.millis(): Long = this?.let(::parseTimestamp)?.toEpochMilli() ?: 0L
