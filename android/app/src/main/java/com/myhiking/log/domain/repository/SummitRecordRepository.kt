package com.myhiking.log.domain.repository

import com.myhiking.log.domain.model.SummitPhoto
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.SummitRecords
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

// saved on the device first, sent to Supabase in the background
interface SummitRecordRepository {
    // signed-in user's records
    val records: StateFlow<SummitRecords>

    // records not on the server yet
    val pendingCount: Flow<Int>

    // send local changes + get the server's. throws on failure, local copy stays
    suspend fun refresh()

    // insert or update by id, local. returns the saved row
    suspend fun save(record: SummitRecord): SummitRecord

    // soft delete, local
    suspend fun delete(id: String)

    // gallery / camera uri -> resized copy on the device, attached on save
    suspend fun importPhoto(source: String): SummitPhoto

    // editor closed without saving: drop imported files no record uses
    suspend fun discardPhotos(ids: List<String>)

    // signed out: stop showing, rows stay on the device
    fun clear()

    // sign-out from profile: drop every local row, unsent ones too
    suspend fun deleteLocalData()
}
