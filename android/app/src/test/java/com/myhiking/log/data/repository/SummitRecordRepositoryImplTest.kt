package com.myhiking.log.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.myhiking.log.data.local.room.AppDatabase
import com.myhiking.log.data.local.room.SummitRecordEntity
import com.myhiking.log.data.remote.supabase.SummitRecordDto
import com.myhiking.log.data.remote.supabase.SummitRecordRemote
import com.myhiking.log.data.remote.supabase.SummitRecordWriteDto
import com.myhiking.log.data.sync.SummitSyncScheduler
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.SummitRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SummitRecordRepositoryImplTest {

    // server stand-in: keeps the newer edited_at like the SQL trigger, updated_at = write counter
    private class FakeRemote : SummitRecordRemote {
        var user: String? = "u1"
        var online = true
        val rows = linkedMapOf<String, SummitRecordDto>()
        private var tick = 0
        val pushed = mutableListOf<String>()
        // runs during a push, before the row is stored
        var duringPush: (suspend () -> Unit)? = null

        override suspend fun userId() = user

        override suspend fun changedSince(updatedAt: String?): List<SummitRecordDto> {
            if (!online) throw IOException("offline")
            return rows.values.filter { updatedAt == null || it.updatedAt!! >= updatedAt }.sortedBy { it.updatedAt }
        }

        override suspend fun push(row: SummitRecordWriteDto): SummitRecordDto {
            if (!online) throw IOException("offline")
            duringPush?.invoke()?.also { duringPush = null }
            pushed += row.id
            val old = rows[row.id]
            if (old != null && Instant.parse(row.editedAt) < Instant.parse(old.editedAt!!.replace("+00:00", "Z"))) return old
            return put(row.toRead())
        }

        fun put(row: SummitRecordDto): SummitRecordDto {
            val stored = row.copy(updatedAt = "2026-12-01T00:00:%02d+00:00".format(++tick))
            rows[row.id] = stored
            return stored
        }

        private fun SummitRecordWriteDto.toRead() = SummitRecordDto(
            id = id, userId = userId, mountainId = mountainId, mountainName = mountainName,
            mountainHeightMeters = mountainHeightMeters, isTop100 = isTop100, provinces = provinces,
            climbedOn = climbedOn, course = course, durationMinutes = durationMinutes, weather = weather,
            companion = companion, rating = rating, comment = comment,
            createdAt = createdAt, editedAt = editedAt, deletedAt = deletedAt
        )
    }

    private class FakeScheduler : SummitSyncScheduler {
        var scheduled = 0
        var cancelled = 0
        override fun schedule() { scheduled++ }
        override fun cancel() { cancelled++ }
    }

    private class MutableClock(var now: Instant) : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?) = this
        override fun instant() = now
        fun advance(seconds: Long) { now = now.plusSeconds(seconds) }
    }

    private lateinit var db: AppDatabase
    private val remote = FakeRemote()
    private val scheduler = FakeScheduler()
    private val clock = MutableClock(Instant.parse("2026-12-01T03:00:00Z"))

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    // records flow lives in the test's background scope
    private fun TestScope.repo() = SummitRecordRepositoryImpl(db, remote, scheduler, clock, backgroundScope)

    @After
    fun tearDown() = db.close()

    private val dao get() = db.summitRecordDao()

    private fun record(id: String, comment: String? = null) = SummitRecord(
        id = id, mountainId = "top100:북한산", mountainName = "북한산", mountainHeightMeters = 835.6,
        isTop100 = true, provinces = listOf("서울", "경기"), climbedOn = LocalDate.of(2026, 11, 30),
        course = null, durationMinutes = 240, weather = null, companion = null, rating = 4, comment = comment
    )

    private fun serverRow(id: String, comment: String?, editedAt: String, deletedAt: String? = null) = SummitRecordDto(
        id = id, userId = "u1", mountainId = "top100:북한산", mountainName = "북한산", climbedOn = "2026-11-30",
        comment = comment, createdAt = "2026-11-30T09:00:00+00:00", editedAt = editedAt, deletedAt = deletedAt
    )

    @Test
    fun `offline save stays on the device and is sent later`() = runTest {
        val repository = repo()
        remote.online = false
        repository.save(record("r1", "정상 바람"))

        val local = dao.get("r1")!!
        assertTrue(local.pending)
        assertEquals("u1", local.userId)
        assertEquals(1, scheduler.scheduled)

        remote.online = true
        assertTrue(repository.syncSignedInUser())
        assertFalse(dao.get("r1")!!.pending)
        assertEquals("정상 바람", remote.rows["r1"]?.comment)
    }

    @Test
    fun `failed first load shows FAILED, later failures keep the local list`() = runTest {
        val repository = repo()
        remote.online = false
        runCatching { repository.refresh() }
        assertEquals(LoadStatus.FAILED, repository.records.first { it.status != LoadStatus.LOADING }.status)

        remote.online = true
        repository.refresh()
        remote.online = false
        runCatching { repository.refresh() }
        assertEquals(LoadStatus.LOADED, repository.records.value.status)
        // retry once connected
        assertTrue(scheduler.scheduled >= 2)
    }

    @Test
    fun `pull brings rows from another device`() = runTest {
        val repository = repo()
        remote.put(serverRow("r2", "다른 기기", "2026-11-30T10:00:00+00:00"))
        repository.refresh()

        val items = repository.records.first { it.items.isNotEmpty() }.items
        assertEquals(listOf("r2"), items.map { it.id })
        assertEquals("다른 기기", items.single().comment)
    }

    @Test
    fun `unsent local edit newer than the server row wins`() = runTest {
        val repository = repo()
        remote.put(serverRow("r1", "서버", "2026-12-01T02:00:00+00:00"))
        remote.online = false
        repository.save(record("r1", "내 기기"))  // edited 03:00

        remote.online = true
        repository.refresh()
        assertEquals("내 기기", dao.get("r1")!!.comment)
        assertEquals("내 기기", remote.rows["r1"]?.comment)
    }

    @Test
    fun `newer server edit beats an older unsent local edit`() = runTest {
        val repository = repo()
        remote.online = false
        repository.save(record("r1", "오래된 수정"))  // edited 03:00
        remote.put(serverRow("r1", "새 수정", "2026-12-01T05:00:00+00:00"))

        remote.online = true
        repository.refresh()
        val local = dao.get("r1")!!
        assertEquals("새 수정", local.comment)
        assertFalse(local.pending)
        assertEquals("새 수정", remote.rows["r1"]?.comment)
    }

    @Test
    fun `delete is sent as a soft delete and the row goes away`() = runTest {
        val repository = repo()
        repository.save(record("r1"))
        repository.refresh()
        clock.advance(60)

        remote.online = false
        repository.delete("r1")
        assertTrue(repository.records.first { it.items.isEmpty() }.items.isEmpty())
        assertTrue(dao.get("r1")!!.pending)

        remote.online = true
        repository.refresh()
        assertNull(dao.get("r1"))
        assertTrue(remote.rows["r1"]?.deletedAt != null)
    }

    @Test
    fun `server delete removes the local row`() = runTest {
        val repository = repo()
        remote.put(serverRow("r1", null, "2026-11-30T10:00:00+00:00"))
        repository.refresh()
        remote.put(serverRow("r1", null, "2026-12-01T05:00:00+00:00", deletedAt = "2026-12-01T05:00:00+00:00"))

        repository.refresh()
        assertNull(dao.get("r1"))
    }

    @Test
    fun `edit made during a push stays pending`() = runTest {
        val repository = repo()
        repository.save(record("r1", "첫 번째"))
        remote.duringPush = {
            clock.advance(10)
            dao.upsert(dao.get("r1")!!.copy(comment = "두 번째", editedAt = clock.millis()))
        }

        repository.syncSignedInUser()
        val local: SummitRecordEntity = dao.get("r1")!!
        assertEquals("두 번째", local.comment)
        assertTrue(local.pending)
    }

    @Test
    fun `sign-out wipes local rows and cancels sync`() = runTest {
        val repository = repo()
        remote.online = false
        repository.save(record("r1"))
        assertEquals(1, repository.pendingCount.first())

        repository.deleteLocalData()
        assertNull(dao.get("r1"))
        assertEquals(1, scheduler.cancelled)
        assertEquals(LoadStatus.IDLE, repository.records.value.status)
    }

    @Test
    fun `signed out worker run does nothing`() = runTest {
        val repository = repo()
        remote.user = null
        assertFalse(repository.syncSignedInUser())
    }
}
