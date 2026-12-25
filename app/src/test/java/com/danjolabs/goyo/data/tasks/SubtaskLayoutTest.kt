package com.danjolabs.goyo.data.tasks

import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.backup.GoyoJson
import com.danjolabs.goyo.data.backup.GoyoMigrations
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtaskLayoutTest {
    private val at = ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, ZoneId.of("Asia/Seoul"))
    private fun s(id: String) = Subtask(id, id.uppercase(), at)
    private val task = Task("t", "T", areaId = "p", createdAt = at)
        .withTree(listOf(listOf(s("a")), listOf(s("b"), s("c"))))

    @Test fun treeJoinsDataAndStructure() {
        assertEquals(listOf(listOf("a"), listOf("b", "c")), task.layout)
        assertEquals(listOf("A", "B", "C"), task.subtasks.map { it.title })
    }

    @Test fun editingASubtaskLeavesTheStructureAlone() {
        val done = task.updateSubtask("b") { it.copy(doneAt = at) }
        assertEquals(task.layout, done.layout)
        assertEquals(1, done.doneCount)
    }

    @Test fun treeRepairsWhatSyncCouldLeave() {
        // "x" has no subtask, "a" is named twice, "d" isn't in the layout.
        val odd = task.copy(
            subtaskById = task.subtaskById + ("d" to s("d")),
            layout = listOf(listOf("x", "a"), listOf("b", "a", "c")),
        )
        assertEquals(listOf(listOf("a"), listOf("b", "c"), listOf("d")), odd.tree.map { g -> g.map { it.id } })
    }

    @Test fun aDeletedSubtaskIsOnlyShownWithTheTaskItWasDeletedWith() {
        val before = task.updateSubtask("a") { it.copy(deletedAt = at) }
        assertEquals(listOf("b", "c"), before.subtasks.map { it.id })
        val deleted = before.withDeletedAt(at.plusHours(1))
        assertEquals(listOf("b", "c"), deleted.subtasks.map { it.id })
        assertEquals(at.plusHours(1), deleted.subtaskById.getValue("b").deletedAt)
        assertEquals(before, deleted.withDeletedAt(null))
    }

    @Test fun version5TreesSplitIntoDataAndLayout() {
        val v5 = GoyoJson.format.parseToJsonElement(
            """{"version": 5, "tasks": [{"id": "t", "title": "T", "areaId": "p",
                "createdAt": "2026-12-01T09:00+09:00[Asia/Seoul]", "position": "1",
                "tree": [[{"id": "a", "title": "A", "done": true}], [{"id": "b", "title": "B"}, {"id": "c", "title": "C"}]]}]}""",
        ).jsonObject
        val t = GoyoJson.format.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v5)).tasks.single()
        assertEquals(listOf(listOf("a"), listOf("b", "c")), t.layout)
        assertEquals(setOf("a", "b", "c"), t.subtaskById.keys)
        assertEquals("1/3", t.progress)
    }
}
