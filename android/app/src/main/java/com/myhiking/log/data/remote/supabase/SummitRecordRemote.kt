package com.myhiking.log.data.remote.supabase

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject

interface SummitRecordRemote {
    // signed-in user id, waits for the stored session (worker starts cold)
    suspend fun userId(): String?

    // rows changed since the cursor, deleted ones too. null -> everything
    suspend fun changedSince(updatedAt: String?): List<SummitRecordDto>

    // returns the row as stored. older edit than the server's -> server keeps its row and returns it
    suspend fun push(row: SummitRecordWriteDto): SummitRecordDto
}

class SupabaseSummitRecordRemote @Inject constructor(
    private val auth: Auth,
    private val postgrest: Postgrest
) : SummitRecordRemote {

    override suspend fun userId(): String? {
        auth.awaitInitialization()
        return auth.currentUserOrNull()?.id
    }

    // gte -> rows sharing the cursor time aren't skipped, re-applying is harmless
    // no paging: PostgREST max rows (1000) is far above one person's climbs
    override suspend fun changedSince(updatedAt: String?): List<SummitRecordDto> =
        postgrest[TABLE].select {
            if (updatedAt != null) filter { gte("updated_at", updatedAt) }
            order("updated_at", Order.ASCENDING)
        }.decodeList()

    override suspend fun push(row: SummitRecordWriteDto): SummitRecordDto =
        postgrest[TABLE].upsert(row) {
            onConflict = "id"
            select()
        }.decodeSingle()

    private companion object {
        const val TABLE = "summit_records"
    }
}
