package com.danjolabs.goyo.data.storage

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.appointments.GroupView
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GoyoStorageTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val file = context.getDatabasePath(GoyoDatabase.FILE_NAME)
    private val opened = mutableListOf<GoyoDatabase>()

    /** As after a restart: another connection, and nothing remembered. */
    private fun storage() = GoyoStorage(GoyoDatabase.open(context).also { opened += it })

    @After fun close() = opened.forEach { it.close() }

    @Test fun nothingSavedLoadsNull() = runBlocking { assertNull(storage().load()) }

    @Test fun samplesSurviveASaveAndLoad() = runBlocking {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock).apply {
            appointments.view = GroupView.Timeline
            tasks.add("Timed", deadline = LocalDate.of(2026, 12, 4)).let { t ->
                tasks.update(t.id) { it.copy(dueTime = LocalTime.of(9, 30)) }
            }
            tasks.delete(tasks.items.first { it.subtasks.isNotEmpty() }.id)
            appointments.deleteGroup(appointments.groups.first().id)
        }
        assertTrue(storage().save(store.toData()))

        val loaded = storage().load()!!
        val restored = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(loaded) }
        assertEquals(store.toData(), restored.toData())
        // The group view is the device's (DevicePrefs), not part of the data.
        assertEquals(GroupView.Summary, restored.appointments.view)
    }

    @Test fun laterSavesAddChangeAndRemoveRows() = runBlocking {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        val storage = storage()
        storage.save(store.toData())
        val task = store.tasks.items.first { it.subtasks.size > 1 }
        store.tasks.update(task.id) { t -> t.withTree(t.tree.drop(1)).copy(title = "Changed") }
        store.areas.reorder(store.areas.items.last().id, store.areas.items.first().id)
        store.inbox.add("New")
        store.memos.items.removeAt(0)
        assertTrue(storage.save(store.toData()))
        assertFalse(storage.save(store.toData()))

        assertEquals(
            store.toData(),
            GoyoStore.empty(GoyoStore.CanvasClock).apply {
                restore(storage().load()!!)
            }.toData(),
        )
    }

    @Test fun aSaveWritesOnlyWhatChanged() = runBlocking {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        val storage = storage()
        storage.save(store.toData())
        val db = opened.single().openHelper.writableDatabase
        db.execSQL("UPDATE tasks SET title = 'Untouched'")
        val changed = store.tasks.items.first()
        store.tasks.update(changed.id) { it.copy(title = "Changed") }
        storage.save(store.toData())

        val titles = storage().load()!!.tasks.associate { it.id to it.title }
        assertEquals("Changed", titles[changed.id])
        assertEquals(setOf("Untouched"), (titles - changed.id).values.toSet())
    }

    @Test fun aFailedSaveWritesNothingAndTheNextOneWritesItAll() = runBlocking {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val storage = storage()
        storage.save(store.toData())
        val db = opened.single().openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER full BEFORE INSERT ON memos BEGIN SELECT RAISE(ABORT, 'full'); END")
        store.inbox.add("Captured")
        store.memos.addFromText("Wi-Fi", "pw: 1234")
        assertThrows(Exception::class.java) { runBlocking { storage.save(store.toData()) } }
        assertTrue(storage().load()!!.inbox.isEmpty())

        db.execSQL("DROP TRIGGER full")
        storage.save(store.toData())
        assertEquals(store.toData(), storage().load())
    }

    @Test fun whatExpiredInTheTrashAtLaunchGoesFromTheDatabase() = runBlocking {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        store.tasks.delete(store.tasks.addFromText("Old").id)
        storage().save(store.toData())

        val storage = storage()
        val later = GoyoStore.empty(Clock.offset(GoyoStore.CanvasClock, Duration.ofDays(31)))
        later.restore(storage.load()!!)
        assertEquals(1, later.purgeExpiredTrash())
        storage.save(later.toData())
        assertTrue(storage().load()!!.tasks.isEmpty())
    }

    @Test fun theSecondVersionsDataIsKept() = runBlocking {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        storage().save(store.toData())
        close()
        opened.clear()
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            for (table in listOf("sync_account", "outbox", "sent_rows")) it.execSQL("DROP TABLE $table")
            it.version = 2
        }
        assertEquals(
            store.toData(),
            GoyoStore.empty(GoyoStore.CanvasClock).apply {
                restore(storage().load()!!)
            }.toData(),
        )
    }

    @Test fun theFirstVersionsTablesAreReplaced() = runBlocking {
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL("CREATE TABLE areas (id TEXT NOT NULL PRIMARY KEY, place INTEGER NOT NULL)")
            it.version = 1
        }
        assertNull(storage().load())
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        storage().save(store.toData())
        assertEquals(store.toData(), storage().load())
    }

    @Test fun aDamagedFileIsKeptAndTheAppStartsEmpty() = runBlocking {
        file.parentFile!!.mkdirs()
        file.writeText("not a database ".repeat(500))
        val storage = storage()
        assertNull(storage.load())
        val copies = file.parentFile!!.listFiles()!!.filter {
            it.name.startsWith("corrupt-") && it.name.endsWith(file.name)
        }
        assertEquals("not a database ".repeat(500), copies.single().readText())

        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        store.inbox.add("After")
        storage.save(store.toData())
        assertNotNull(storage().load()!!.inbox.single())
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).close()
    }
}
