package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.backup.GoyoBackup
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedTimesTest {
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)
    private val now = store.moment()

    @Test fun everythingAddedKeepsWhenItWasMade() {
        val area = store.areas.add("Work")
        val task = store.tasks.add("Task", deadline = null)
        val category = store.appointments.addCategory("Health", area.id)
        val group = store.appointments.addGroup(category.id, "Dentist")
        val made = listOf(
            store.areas.default.createdAt,
            area.createdAt,
            task.createdAt,
            store.tasks.addSubtask(task.id, "Step").createdAt,
            store.memos.addFromText("Memo", "").createdAt,
            category.createdAt,
            group.createdAt,
            store.appointments.addVisit(group.id, LocalDate.of(2026, 12, 4)).createdAt,
        )
        assertEquals(List(made.size) { now }, made)
    }

    @Test fun tickingASubtaskKeepsWhenAndUntickingForgetsIt() {
        val task = store.tasks.add("Task", deadline = null).id
        val step = store.tasks.addSubtask(task, "Step").id
        fun saved() = store.tasks.get(task)!!.subtaskById.getValue(step)
        val undo = store.tasks.toggleSubtask(task, step)
        assertEquals(true to now, saved().done to saved().doneAt)
        store.tasks.toggleSubtask(task, step)
        assertEquals(false to null, saved().done to saved().doneAt)
        undo()
        assertNull(saved().doneAt)
    }

    @Test fun version11FilesTakeTheServersNamesAndMissingTimes() {
        val id = "019b0000-0000-7000-8000-000000000000"
        val made = java.time.Instant.ofEpochMilli(0x019b00000000)
        val at = "2026-12-03T10:00+09:00[Asia/Seoul]"
        val json = """{"version": 11, "settings": {"defaultAreaId": "$id"},
            "areas": [{"id": "$id", "name": "Personal", "color": "#2563eb"}, {"id": "w", "name": "Work", "color": "#737373", "createdAt": "$at"}],
            "tasks": [{"id": "t", "title": "Task", "description": "Note", "areaId": "$id", "createdAt": "$at", "zone": "Asia/Seoul",
              "completedAt": "$at", "layout": [["s", "u"]], "subtaskById": {
                "s": {"id": "s", "title": "Step", "done": true, "createdAt": null, "doneAt": null},
                "u": {"id": "u", "title": "Step", "done": false}}}],
            "memos": [{"id": "$id", "title": "Memo", "lastUsed": "$at"}],
            "appointments": [{"id": "v", "groupId": "g", "date": "2026-12-03", "time": "15:00", "end": "2026-12-03T16:00", "zone": "Asia/Seoul"},
              {"id": "d", "groupId": "g", "date": "2026-12-03", "zone": "Asia/Seoul"}],
            "inbox": [{"id": "i", "title": "Item", "body": "", "capturedAt": "$at"}]}"""
        val data = (GoyoBackup.read(json) as GoyoBackup.Import.Ready).data
        val moment = java.time.ZonedDateTime.parse(at)
        assertEquals(made, data.areas.first().createdAt.toInstant())
        assertEquals(listOf("1", "2"), data.areas.map { it.position })
        val task = data.tasks.single()
        assertEquals("Note" to null, task.note to task.deadlineZone)
        assertEquals(listOf(moment, null), task.subtasks.map { it.doneAt })
        assertEquals(made to moment, data.memos.single().createdAt.toInstant() to data.memos.single().lastUsedAt)
        assertEquals(listOf("Asia/Seoul", null), data.appointments.map { it.zone })
        assertEquals(java.time.LocalDateTime.of(2026, 12, 3, 16, 0), data.appointments.first().endAt)
        assertEquals(moment, data.inbox.single().createdAt)
        assertEquals(data, (GoyoBackup.read(GoyoBackup.export(data)) as GoyoBackup.Import.Ready).data)
    }

    @Test fun aZoneIsKeptOnlyWithTheDateOrTimeItIsFor() {
        val task = store.tasks.add("Task", deadline = null)
        fun zone() = store.tasks.get(task.id)!!.deadlineZone
        assertNull(task.deadlineZone)
        store.tasks.setDeadline(task.id, LocalDate.of(2026, 12, 4))
        assertEquals("Asia/Seoul", zone())
        store.tasks.setDeadline(task.id, null)
        assertNull(zone())
        val group = store.appointments.addGroup(null, "Dentist").id
        val visit = store.appointments.addVisit(group, LocalDate.of(2026, 12, 4))
        assertNull(visit.zone)
        store.appointments.updateVisit(visit.copy(time = java.time.LocalTime.of(15, 0)))
        assertEquals("Asia/Seoul", store.appointments.get(visit.id)!!.zone)
    }
}
