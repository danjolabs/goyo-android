package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.Ids
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SavedTimesTest {
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)
    private val now = store.moment()

    @Test fun everythingAddedKeepsWhenItWasMade() {
        val area = store.tasks.addArea("Work")
        val task = store.tasks.add("Task", deadline = null)
        val category = store.appointments.addCategory("Health", area.id)
        val group = store.appointments.addGroup(category.id, "Dentist")
        val made = listOf(
            store.tasks.defaultArea.createdAt, area.createdAt, task.createdAt,
            store.tasks.addSubtask(task.id, "Step").createdAt,
            store.memos.addFromText("Memo", "").createdAt,
            category.createdAt, group.createdAt,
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

    @Test fun version10FilesLoadWithTheTimesUnknown() {
        val id = Ids.new()
        val json = """{"version": 10, "settings": {"defaultAreaId": "$id"},
            "areas": [{"id": "$id", "name": "Personal", "color": "#2563eb"}], "inbox": [],
            "tasks": [{"id": "t", "title": "Task", "areaId": "$id", "createdAt": "2026-12-03T10:00+09:00[Asia/Seoul]",
              "subtaskById": {"s": {"id": "s", "title": "Step", "done": true}}, "layout": [["s"]]}]}"""
        val data = (GoyoBackup.read(json) as GoyoBackup.Import.Ready).data
        val step = data.tasks.single().subtaskById.getValue("s")
        assertTrue(step.done)
        assertNull(step.doneAt)
        assertNull(data.areas.single().createdAt)
        assertEquals(data, (GoyoBackup.read(GoyoBackup.export(data)) as GoyoBackup.Import.Ready).data)
    }
}
