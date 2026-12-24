package com.danjolabs.goyo.data.sync

import android.content.Context
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.samples.addSamples
import com.danjolabs.goyo.data.storage.GoyoDatabase
import com.danjolabs.goyo.data.storage.GoyoStorage
import com.danjolabs.goyo.data.storage.Rows
import com.danjolabs.goyo.lib.Ids
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OutboxTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val db = GoyoDatabase.open(context)
    private val storage = GoyoStorage(db)
    private val outbox = Outbox(db)
    private var store = GoyoStore.empty(GoyoStore.CanvasClock)

    private val sent = mutableListOf<Transaction>()

    @After fun close() = db.close()

    /** Takes everything, one version per transaction, as the server does when no other device writes. */
    private suspend fun accept(batch: List<Transaction>) = batch.map { t ->
        sent += t
        Outcome.Applied(sent.size.toLong(), t.mutations.mapNotNull { it["id"]?.jsonPrimitive?.content }.toSet())
    }

    private suspend fun save() = storage.save(store.toData())

    /** The mutations of what [change] did, as sent. */
    private suspend fun sentFor(change: () -> Unit): List<JsonObject> {
        change()
        save()
        val before = sent.size
        outbox.send(::accept)
        return sent.drop(before).flatMap { it.mutations }
    }

    private suspend fun connect() {
        save()
        storage.connect(Ids.new())
        outbox.send(::accept)
    }

    private val JsonObject.set get() = getValue("set").jsonObject
    private val JsonObject.base get() = getValue("base").jsonObject
    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    @Test fun withoutAnAccountNothingIsQueued() = runBlocking {
        store.inbox.add("Captured")
        save()
        assertEquals(0, outbox.count.first())
    }

    @Test fun connectingQueuesWhatIsThereAlready() = runBlocking {
        store.addSamples()
        store.tasks.delete(store.tasks.items.first().id)
        connect()

        val data = store.toData()
        val rows = sent.flatMap { it.mutations }.filter { "id" in it }
        val ids = data.run {
            areas.map {
                it.id
            } + tasks.flatMap { t -> t.subtaskById.keys + t.id } + memos.map { it.id } + inbox.map { it.id } +
                appointmentCategories.map { it.id } + appointmentGroups.map { it.id } + appointments.map { it.id }
        }
        assertEquals(ids.sorted(), rows.map { it.text("id") }.sorted())
        assertTrue(rows.all { it["baseSeq"] == JsonNull && it.base.isEmpty() })
        assertTrue(sent.all { it.mutations.size <= Outbox.MAX_MUTATIONS })
        assertEquals(0, outbox.count.first())
    }

    @Test fun anEditSendsOnlyWhatChangedAndWhatItWas() = runBlocking {
        val item = store.inbox.add("Milk")
        connect()
        val edit = sentFor { store.inbox.update(item.copy(title = "Oat milk")) }.single()

        assertEquals("inboxItem", edit.text("entity"))
        assertEquals(setOf("title"), edit.set.keys)
        assertEquals("Oat milk", edit.set.text("title"))
        assertEquals("Milk", edit.base.text("title"))
        assertEquals(1L, edit.getValue("baseSeq").jsonPrimitive.long)
    }

    @Test fun aDueTimeGoesWithItsDeadline() = runBlocking {
        val task = store.tasks.add("Rent", deadline = LocalDate.of(2026, 12, 4))
        connect()
        val edit = sentFor { store.tasks.setDueTime(task.id, LocalTime.of(9, 0)) }.single()
        assertEquals(setOf("deadline", "dueTime", "deadlineZone"), edit.set.keys)
        assertEquals(edit.set.keys, edit.base.keys)
    }

    @Test fun aMovedItemIsSentAfterWhatItBecameAndUndoTakesThatBack() = runBlocking {
        val item = store.inbox.add("Dentist")
        connect()
        var undo = {}
        val move = sentFor { undo = store.inbox.moveToTask(item.id, "Dentist", store.areas.default.id, null) }
        assertEquals(listOf("task", "inboxItem"), move.map { it.text("entity") })
        assertEquals("task", move.last().set.text("movedTo"))

        val back = sentFor { undo() }
        assertEquals(JsonNull, back.single { it.text("entity") == "inboxItem" }.set["deletedAt"])
        assertEquals("true", back.single { it.text("entity") == "task" }.text("purge"))
    }

    @Test fun emptyingTheTrashSaysThatTheRowsWereDeleted() = runBlocking {
        val memo = store.memos.addFromText("Wi-Fi", "pw: 1234")
        store.memos.delete(memo.id)
        connect()
        val purge = sentFor { store.emptyTrash() }.single()
        assertEquals("true", purge.text("purge"))
        assertEquals(setOf("deletedAt"), purge.base.keys)
        assertTrue(purge.set.isEmpty())
    }

    @Test fun anAreaIsEmptyAndNotTheDefaultBeforeItGoes() = runBlocking {
        val first = store.areas.default
        store.tasks.add("Rent", deadline = null)
        connect()
        val changes = sentFor {
            store.areas.setDefault(store.areas.add("Home").id)
            store.areas.delete(first.id)
        }
        assertEquals(listOf("area", "task", "setting", "area"), changes.map { it.text("entity") })
        assertEquals(first.id, changes.last().text("id"))
        assertTrue("baseSeq" in changes[2])
    }

    @Test fun aLostAnswerLeavesTheSameTransactionsForTheNextTime() = runBlocking {
        connect()
        store.inbox.add("One")
        save()
        store.inbox.add("Two")
        save()
        val tried = mutableListOf<Transaction>()
        assertThrows(IOException::class.java) {
            runBlocking {
                outbox.send {
                    tried += it
                    throw IOException("no network")
                }
            }
        }
        assertEquals(2, outbox.count.first())

        sent.clear()
        outbox.send(::accept)
        assertEquals(tried, sent)
        assertEquals(0, outbox.count.first())
    }

    @Test fun twoChangesToOneRowAreNotSentTogether() = runBlocking {
        val item = store.inbox.add("Milk")
        connect()
        store.inbox.update(item.copy(title = "Oat milk"))
        save()
        store.inbox.update(item.copy(title = "Soy milk"))
        save()
        val sizes = mutableListOf<Int>()
        outbox.send {
            sizes += it.size
            accept(it)
        }
        assertEquals(listOf(1, 1), sizes)
        assertEquals(
            listOf(1L, 2L),
            sent.takeLast(2).map {
                it.mutations.single().getValue("baseSeq").jsonPrimitive.long
            },
        )
    }

    @Test fun aRefusedChangeStaysAndLetsTheOthersThrough() = runBlocking {
        connect()
        store.inbox.add("Refused")
        save()
        store.inbox.add("Fine")
        save()
        outbox.send { batch ->
            batch.mapIndexed { i, _ ->
                if (i == 0) Outcome.Refused("title: too long") else Outcome.Applied(9, emptySet())
            }
        }
        assertEquals(1, outbox.count.first())
        outbox.send { error("it was sent again") }
    }

    @Test fun aFailedSaveQueuesNothing() = runBlocking {
        connect()
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER full BEFORE INSERT ON outbox BEGIN SELECT RAISE(ABORT, 'full'); END",
        )
        store.inbox.add("Captured")
        assertThrows(Exception::class.java) { runBlocking { save() } }
        assertTrue(GoyoStorage(db).load()!!.inbox.isEmpty())

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER full")
        save()
        assertEquals(1, outbox.count.first())
    }

    @Test fun offsetsWithoutARegionBecomeZonesTheServerKnows() = runBlocking {
        fun zones(id: String) = runBlocking {
            store = GoyoStore.empty(Clock.fixed(GoyoStore.CanvasClock.instant(), ZoneId.of(id)))
            val task = store.tasks.add("Rent", deadline = LocalDate.of(2026, 12, 4))
            store.tasks.setDueTime(task.id, LocalTime.of(9, 0))
            val row = Changes.between(
                Rows.Empty,
                Rows.of(store.toData()),
            ).single { it.text("entity") == "task" }.set
            row.text("deadlineZone") to row.text("createdAt")
        }
        assertEquals("Asia/Seoul" to "2026-12-03T10:00+09:00[Asia/Seoul]", zones("Asia/Seoul"))
        assertEquals("Etc/GMT-9" to "2026-12-03T10:00+09:00[Etc/GMT-9]", zones("GMT+09:00"))
        assertEquals("+05:30" to "2026-12-03T01:00Z[UTC]", zones("GMT+05:30"))
        assertEquals("UTC" to "2026-12-03T01:00Z[UTC]", zones("Z"))
    }
}
