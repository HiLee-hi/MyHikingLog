package com.myhiking.log.data.remote.supabase

import io.github.jan.supabase.storage.Storage
import io.ktor.http.ContentType
import javax.inject.Inject

// bucket summit-photos, path <user_id>/<photo_id>.jpg (RLS: own folder only)
interface SummitPhotoRemote {
    suspend fun upload(userId: String, id: String, bytes: ByteArray)

    suspend fun download(userId: String, id: String): ByteArray

    // missing files are fine
    suspend fun delete(userId: String, ids: List<String>)
}

class SupabaseSummitPhotoRemote @Inject constructor(
    private val storage: Storage
) : SummitPhotoRemote {

    private val bucket get() = storage.from(BUCKET)

    // upsert -> a retry after a lost response doesn't fail on "already exists"
    override suspend fun upload(userId: String, id: String, bytes: ByteArray) {
        bucket.upload(path(userId, id), bytes) {
            upsert = true
            // bucket only accepts image/jpeg
            contentType = ContentType.Image.JPEG
        }
    }

    override suspend fun download(userId: String, id: String): ByteArray =
        bucket.downloadAuthenticated(path(userId, id))

    override suspend fun delete(userId: String, ids: List<String>) {
        if (ids.isNotEmpty()) bucket.delete(ids.map { path(userId, it) })
    }

    private fun path(userId: String, id: String) = "$userId/$id.jpg"

    private companion object {
        const val BUCKET = "summit-photos"
    }
}
