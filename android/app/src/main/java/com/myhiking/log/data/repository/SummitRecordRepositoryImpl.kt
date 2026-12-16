package com.myhiking.log.data.repository

import androidx.room.withTransaction
import com.myhiking.log.data.local.room.AppDatabase
import com.myhiking.log.data.local.room.SummitRecordEntity
import com.myhiking.log.data.local.room.toDomain
import com.myhiking.log.data.local.room.toEntity
import com.myhiking.log.data.local.room.toWriteDto
import com.myhiking.log.data.remote.supabase.SummitRecordDto
import com.myhiking.log.data.remote.supabase.SummitRecordRemote
import com.myhiking.log.data.sync.SummitSyncScheduler
import com.myhiking.log.di.ApplicationScope
import com.myhiking.log.domain.model.LoadStatus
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

// Room first, Supabase later (SummitSyncWorker). last edit wins (edited_at)
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class SummitRecordRepositoryImpl @Inject constructor(
    private val db: AppDatabase,
    private val remote: SummitRecordRemote,
    private val scheduler: SummitSyncScheduler,
    private val clock: Clock,
    @ApplicationScope scope: CoroutineScope
) : SummitRecordRepository {

    private val dao = db.summitRecordDao()

    // set by refresh / clear (AppViewModel follows the session)
    private val shownUser = MutableStateFlow<String?>(null)
    private val status = MutableStateFlow(LoadStatus.IDLE)
    // worker and screens may sync at the same time
    private val syncLock = Mutex()

    override val records: StateFlow<SummitRecords> =
        combine(
            shownUser.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.observe(id) },
            status
        ) { rows, status -> SummitRecords(status, rows.map { it.toDomain() }) }
            .stateIn(scope, SharingStarted.Eagerly, SummitRecords())

    override val pendingCount: Flow<Int> =
        shownUser.flatMapLatest { id -> if (id == null) flowOf(0) else dao.observePendingCount(id) }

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
        val createdAt = dao.get(record.id)?.createdAt ?: now
        val entity = record.toEntity(userId, createdAt = createdAt, editedAt = now)
        dao.upsert(entity)
        AppLogger.i("REPO_SUMMIT", "Saved locally: id=${AppLogger.shortId(record.id)}, mountain=${record.mountainId}")
        scheduler.schedule()
        return entity.toDomain()
    }

    override suspend fun delete(id: String) {
        dao.markDeleted(id, clock.millis())
        AppLogger.i("REPO_SUMMIT", "Deleted locally: id=${AppLogger.shortId(id)}")
        scheduler.schedule()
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
        }
        AppLogger.i("REPO_SUMMIT", "Local summit records deleted")
    }

    // worker entry. signed out -> nothing to do
    suspend fun syncSignedInUser(): Boolean {
        val userId = remote.userId() ?: return false
        sync(userId)
        return true
    }

    // push local changes, then pull everything newer than the cursor
    private suspend fun sync(userId: String) = syncLock.withLock {
        val pending = dao.pending(userId)
        for (row in pending) {
            val stored = remote.push(row.toWriteDto())
            applyPushed(row, stored)
        }
        val cursor = dao.pulledUntil(userId)
        val changed = remote.changedSince(cursor?.ifEmpty { null })
        db.withTransaction {
            changed.forEach { applyPulled(it) }
            dao.setPulledUntil(userId, changed.lastOrNull()?.updatedAt ?: cursor.orEmpty())
        }
        AppLogger.i("REPO_SUMMIT", "Synced: pushed=${pending.size}, pulled=${changed.size}")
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

    private suspend fun store(row: SummitRecordDto) {
        val entity = row.toEntity()
        if (entity.deletedAt != null) dao.delete(entity.id) else dao.upsert(entity)
    }
}
