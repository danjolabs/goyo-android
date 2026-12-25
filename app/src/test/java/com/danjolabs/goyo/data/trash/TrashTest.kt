package com.danjolabs.goyo.data.trash

import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.lib.sampleId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashTest {
    private val store = GoyoStore.withSamples(GoyoStore.CanvasClock)

    @Test fun deleteMovesToTheTrashAndUndoPutsItBackWhereItWas() {
        val before = store.inbox.items.map { it.id }
        val id = before[1]
        val undo = store.inbox.delete(id)
        assertNull(store.inbox.get(id))
        assertNotNull(store.inbox.trash.single { it.id == id }.deletedAt)
        assertEquals(TrashEntry.Kind.Inbox, store.trash.single().kind)
        undo()
        assertEquals(before, store.inbox.items.map { it.id })
        assertTrue(store.inbox.trash.isEmpty())
        assertNull(store.inbox.get(id)!!.deletedAt)
    }

    @Test fun restoreAndPurgeFromTheTrash() {
        val task = sampleId(101)
        val memo = sampleId(203)
        store.tasks.delete(task)
        store.memos.deleteAll(listOf(memo))
        assertEquals(setOf(task, memo), store.trash.map { it.id }.toSet())

        store.restore(store.trash.single { it.id == task })
        assertNull(store.tasks.get(task)!!.deletedAt)
        store.purge(store.trash.single { it.id == memo })
        assertTrue(store.trash.isEmpty())
        assertNull(store.memos.get(memo))
    }

    @Test fun aGroupTakesItsVisitsAndRestoresOnlyThose() {
        val appts = store.appointments
        val group = sampleId(315)
        val earlier = appts.items.first { it.groupId == group }.id
        appts.deleteVisit(earlier)
        appts.deleteGroup(group)
        assertTrue(appts.items.none { it.groupId == group })
        // One entry for the group (with its two other visits), one for the visit deleted before it.
        val entries = store.trash
        assertEquals(2, entries.size)
        assertEquals("2 appointments", entries.single { it.kind == TrashEntry.Kind.Group }.detail)

        store.restore(entries.single { it.kind == TrashEntry.Kind.Group })
        assertNotNull(appts.group(group))
        assertEquals(2, appts.items.count { it.groupId == group })
        assertEquals(TrashEntry.Kind.Visit, store.trash.single().kind)
    }

    @Test fun restoringAVisitBringsBackItsGroup() {
        val appts = store.appointments
        val group = sampleId(311)
        val visit = appts.items.first { it.groupId == group }.id
        appts.deleteVisit(visit)
        appts.deleteGroup(group)
        appts.restoreVisit(visit)
        assertNotNull(appts.group(group))
        assertEquals(listOf(visit), appts.items.filter { it.groupId == group }.map { it.id })
    }

    @Test fun moveToLeavesNothingInTheTrash() {
        val item = store.inbox.items.first()
        store.inbox.moveToMemo(item.id, store.memos.draft(item.title, item.body))
        assertTrue(store.trash.isEmpty())
    }

    @Test fun theTrashIsSavedAndEmptied() {
        store.tasks.delete(sampleId(101))
        store.appointments.deleteGroup(sampleId(311))
        val restored = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(store.toData()) }
        assertEquals(store.trash, restored.trash)
        assertNull(restored.tasks.get(sampleId(101)))

        restored.emptyTrash()
        assertTrue(restored.trash.isEmpty())
        assertFalse(restored.toData().tasks.any { it.id == sampleId(101) })
    }

    @Test fun itemsOlderThan30DaysArePurged() {
        var now = java.time.Instant.parse("2026-12-03T01:00:00Z")
        val clock = object : java.time.Clock() {
            override fun getZone() = java.time.ZoneId.of("Asia/Seoul")
            override fun withZone(zone: java.time.ZoneId?) = this
            override fun instant() = now
        }
        val store = GoyoStore.withSamples(clock)
        store.tasks.delete(sampleId(101))
        now = now.plus(java.time.Duration.ofDays(10))
        store.memos.delete(sampleId(203))
        now = now.plus(java.time.Duration.ofDays(25)) // the task: 35 days, the memo: 25
        assertEquals(1, store.purgeExpiredTrash())
        assertEquals(listOf(sampleId(203)), store.trash.map { it.id })
    }

    @Test fun aMovedItemKeepsWhereItWentAndIsNotShown() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val item = store.inbox.add("Dentist")
        val undo = store.inbox.moveToTask(item.id, "Dentist", store.areas.default.id, null)
        val moved = store.inbox.trash.single()
        assertEquals(
            com.danjolabs.goyo.data.inbox.MoveTarget.Task to store.tasks.items.single().id,
            moved.movedTo to moved.movedToId,
        )
        assertTrue(store.trash.isEmpty())
        store.emptyTrash()
        assertEquals(1, store.inbox.trash.size)
        undo()
        assertEquals(listOf(item), store.inbox.items.toList())
        assertTrue(store.inbox.trash.isEmpty() && store.tasks.items.isEmpty() && store.tasks.trash.isEmpty())
    }

    @Test fun whatTheTrashDoesNotShowExpiresToo() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        store.areas.delete(store.areas.add("Old").id)
        store.inbox.moveToTask(store.inbox.add("Moved").id, "Moved", store.areas.default.id, null)
        val task = store.tasks.items.single().id
        val step = store.tasks.addSubtask(task, "Step").id
        store.tasks.update(task) { t -> t.updateSubtask(step) { it.copy(deletedAt = store.moment()) } }
        assertEquals(1, store.toData().areas.count { it.deletedAt != null })
        val later = GoyoStore(java.time.Clock.offset(GoyoStore.CanvasClock, java.time.Duration.ofDays(31))).apply {
            restore(store.toData())
        }
        assertEquals(0, later.purgeExpiredTrash())
        assertTrue(later.areas.trash.isEmpty() && later.inbox.trash.isEmpty())
        assertTrue(later.tasks.items.single().subtaskById.isEmpty())
    }
}
