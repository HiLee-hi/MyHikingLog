package com.myhiking.log.data.repository

import androidx.room.withTransaction
import com.myhiking.log.data.local.photo.SummitPhotoStore
import com.myhiking.log.data.local.room.AppDatabase
import com.myhiking.log.data.local.room.SummitPhotoEntity
import com.myhiking.log.data.local.room.SummitRecordEntity
import com.myhiking.log.data.local.room.photoIdList
import com.myhiking.log.data.local.room.toDomain
import com.myhiking.log.data.local.room.toEntity
import com.myhiking.log.data.local.room.toWriteDto
import com.myhiking.log.data.remote.supabase.SummitPhotoRemote
import com.myhiking.log.data.remote.supabase.SummitRecordDto
import com.myhiking.log.data.remote.supabase.SummitRecordRemote
import com.myhiking.log.data.sync.SummitSyncScheduler
import com.myhiking.log.di.ApplicationScope
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.SummitPhoto
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.domain.model.SummitRecords
import com.myhiking.log.domain.repository.SummitRecordRepository
import com.myhiking.log.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

// Room first, Supabase later (SummitSyncWorker). last edit wins (edited_at)
// photos: files on the device, uploaded before their record is pushed
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class SummitRecordRepositoryImpl @Inject constructor(
    private val db: AppDatabase,
    private val remote: SummitRecordRemote,
    private val photoRemote: SummitPhotoRemote,
    private val photoStore: SummitPhotoStore,
    private val scheduler: SummitSyncScheduler,
    private val clock: Clock,
    @ApplicationScope scope: CoroutineScope
) : SummitRecordRepository {

    private val dao = db.summitRecordDao()

    // set by refresh / clear (AppViewModel follows the session)
    private val shownUser = MutableStateFlow<String?>(null)
    private val status = MutableStateFlow(LoadStatus.IDLE)
    // files aren't observed -> bumped after downloads
    private val photoFiles = MutableStateFlow(0)
    // worker and screens may sync at the same time
    private val syncLock = Mutex()

    override val records: StateFlow<SummitRecords> =
        shownUser.flatMapLatest { id ->
            if (id == null) {
                flowOf(emptyList<SummitRecord>())
            } else {
                combine(dao.observe(id), dao.observePhotos(id), photoFiles) { rows, photos, _ ->
                    val uploaded = photos.associate { it.id to it.uploaded }
                    rows.map { row -> row.toDomain(row.photoIdList.map { photo(it, uploaded[it] ?: false) }) }
                }
            }
        }
            .combine(status) { items, status -> SummitRecords(status, items) }
            .stateIn(scope, SharingStarted.Eagerly, SummitRecords())

    override val pendingCount: Flow<Int> =
        shownUser.flatMapLatest { id -> if (id == null) flowOf(0) else dao.observePendingCount(id) }

    private fun photo(id: String, uploaded: Boolean) = SummitPhoto(id = id, uri = photoStore.uri(id), pending = !uploaded)

    override suspend fun refresh() {
        val userId = remote.userId() ?: throw IllegalStateException("not signed in")
        shownUser.value = userId
        // pulled before -> local copy is the list, network only adds to it
        val pulledBefore = dao.hasPulled(userId) > 0
        if (!pulledBefore) status.value = LoadStatus.LOADING
        try {
            sync(userId)
            status.value = LoadStatus.LOADED
        } catch (e: CancellationException) {
            // account switch / sign-out, not a failure
            throw e
        } catch (e: Exception) {
            AppLogger.w("REPO_SUMMIT", "Sync failed, local copy kept: ${e.message}")
            status.value = if (pulledBefore) LoadStatus.LOADED else LoadStatus.FAILED
            // offline -> worker retries once connected
            scheduler.schedule()
            throw e
        }
    }

    override suspend fun save(record: SummitRecord): SummitRecord {
        val userId = shownUser.value ?: remote.userId()?.also { shownUser.value = it } ?: throw IllegalStateException("not signed in")
        val now = clock.millis()
        val entity = db.withTransaction {
            val createdAt = dao.get(record.id)?.createdAt ?: now
            val entity = record.toEntity(userId, createdAt = createdAt, editedAt = now)
            dao.upsert(entity)
            attachPhotos(userId, record.id, record.photos.map { it.id })
            entity
        }
        AppLogger.i("REPO_SUMMIT", "Saved locally: id=${AppLogger.shortId(record.id)}, mountain=${record.mountainId}, photos=${record.photos.size}")
        scheduler.schedule()
        return entity.toDomain(record.photos)
    }

    // new ids -> to upload, dropped ids -> removed
    private suspend fun attachPhotos(userId: String, recordId: String, ids: List<String>) {
        val known = dao.photosOf(recordId)
        known.filter { it.id !in ids && !it.removed }.forEach { dao.upsertPhoto(it.copy(removed = true)) }
        ids.filter { id -> known.none { it.id == id } }.forEach { id ->
            dao.upsertPhoto(SummitPhotoEntity(id = id, userId = userId, recordId = recordId, uploaded = false, removed = false))
        }
    }

    override suspend fun delete(id: String) {
        db.withTransaction {
            dao.markDeleted(id, clock.millis())
            dao.markPhotosRemoved(id)
        }
        AppLogger.i("REPO_SUMMIT", "Deleted locally: id=${AppLogger.shortId(id)}")
        scheduler.schedule()
    }

    override suspend fun importPhoto(source: String): SummitPhoto {
        val id = photoStore.import(source)
        AppLogger.i("REPO_SUMMIT", "Photo imported: id=${AppLogger.shortId(id)}")
        return SummitPhoto(id = id, uri = photoStore.uri(id), pending = true)
    }

    // only files no record knows about (saved ones stay)
    override suspend fun discardPhotos(ids: List<String>) {
        val known = dao.knownPhotoIds(ids).toSet()
        ids.filter { it !in known }.forEach { photoStore.delete(it) }
    }

    override fun clear() {
        shownUser.value = null
        status.value = LoadStatus.IDLE
    }

    override suspend fun deleteLocalData() {
        clear()
        scheduler.cancel()
        db.withTransaction {
            dao.deleteAllRecords()
            dao.deleteAllSyncState()
            dao.deleteAllPhotos()
        }
        photoStore.deleteAll()
        AppLogger.i("REPO_SUMMIT", "Local summit records deleted")
    }

    // worker entry. signed out -> nothing to do
    suspend fun syncSignedInUser(): Boolean {
        val userId = remote.userId() ?: return false
        sync(userId)
        return true
    }

    // push local changes (photos first), pull everything newer than the cursor, then photo cleanup / downloads
    private suspend fun sync(userId: String) = syncLock.withLock {
        val pending = dao.pending(userId)
        for (row in pending) {
            if (row.deletedAt == null) uploadPhotos(userId, row.id)
            val stored = remote.push(row.toWriteDto())
            applyPushed(row, stored)
        }
        val cursor = dao.pulledUntil(userId)
        val changed = remote.changedSince(cursor?.ifEmpty { null })
        db.withTransaction {
            changed.forEach { applyPulled(it) }
            dao.setPulledUntil(userId, changed.lastOrNull()?.updatedAt ?: cursor.orEmpty())
        }
        val removed = deleteRemovedPhotos(userId)
        val downloaded = downloadMissingPhotos(userId)
        deleteOrphanFiles()
        AppLogger.i("REPO_SUMMIT", "Synced: pushed=${pending.size}, pulled=${changed.size}, photos removed=$removed, downloaded=$downloaded")
    }

    // before the record push -> other devices never see an id without a file
    private suspend fun uploadPhotos(userId: String, recordId: String) {
        for (photo in dao.photosToUpload(recordId)) {
            val bytes = photoStore.read(photo.id)
            if (bytes == null) {
                AppLogger.w("REPO_SUMMIT", "Photo file missing, not uploaded: id=${AppLogger.shortId(photo.id)}")
                continue
            }
            photoRemote.upload(userId, photo.id, bytes)
            dao.markPhotoUploaded(photo.id)
        }
    }

    // after pushes + pull -> no live record points at them anymore
    private suspend fun deleteRemovedPhotos(userId: String): Int {
        val removed = dao.removedPhotos(userId).map { it.id }
        if (removed.isEmpty()) return 0
        photoRemote.delete(userId, removed)
        dao.deletePhotos(removed)
        removed.forEach { photoStore.delete(it) }
        return removed.size
    }

    // another device's photos. failures wait for the next sync, the record list is already fine
    private suspend fun downloadMissingPhotos(userId: String): Int {
        var count = 0
        for (photo in dao.uploadedPhotos(userId)) {
            if (photoStore.uri(photo.id) != null) continue
            try {
                photoStore.write(photo.id, photoRemote.download(userId, photo.id))
                count++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.w("REPO_SUMMIT", "Photo download failed: id=${AppLogger.shortId(photo.id)}, ${e.message}")
            }
        }
        if (count > 0) photoFiles.update { it + 1 }
        return count
    }

    // editor killed before onCleared (process death) -> imported files nobody saved
    // a day old -> not an editor that's still open
    private suspend fun deleteOrphanFiles() {
        val known = dao.allPhotoIds().toSet()
        val cutoff = clock.millis() - ORPHAN_AGE_MILLIS
        val orphans = photoStore.list().filter { (id, modified) -> id !in known && modified < cutoff }.keys
        orphans.forEach { photoStore.delete(it) }
        if (orphans.isNotEmpty()) AppLogger.i("REPO_SUMMIT", "Orphan photo files deleted: ${orphans.size}")
    }

    // edited again while pushing -> stays pending for the next run
    private suspend fun applyPushed(sent: SummitRecordEntity, stored: SummitRecordDto) = db.withTransaction {
        val local = dao.get(sent.id)
        if (local != null && local.editedAt != sent.editedAt) return@withTransaction
        store(stored)
    }

    // unsent local edit newer than the server row -> keep it, the push decides
    private suspend fun applyPulled(row: SummitRecordDto) {
        val local = dao.get(row.id)
        val remoteRow = row.toEntity()
        if (local != null && local.pending && local.editedAt >= remoteRow.editedAt) return
        store(row)
    }

    // server row wins: its photo list too. deleted -> photos removed, cleaned up after the pull
    private suspend fun store(row: SummitRecordDto) {
        val entity = row.toEntity()
        if (entity.deletedAt != null) {
            dao.delete(entity.id)
            dao.markPhotosRemoved(entity.id)
            return
        }
        dao.upsert(entity)
        val known = dao.photosOf(entity.id).associateBy { it.id }
        known.values.filter { it.id !in row.photoIds && !it.removed }.forEach { dao.upsertPhoto(it.copy(removed = true)) }
        row.photoIds.forEach { id ->
            val photo = known[id]
            if (photo == null || photo.removed || !photo.uploaded) {
                dao.upsertPhoto(SummitPhotoEntity(id = id, userId = entity.userId, recordId = entity.id, uploaded = true, removed = false))
            }
        }
    }

    private companion object {
        const val ORPHAN_AGE_MILLIS = 24 * 60 * 60 * 1000L
    }
}
