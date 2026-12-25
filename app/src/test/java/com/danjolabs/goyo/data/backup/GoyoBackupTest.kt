package com.danjolabs.goyo.data.backup

import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.GoyoStore
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoyoBackupTest {
    private fun ready(text: String) = (GoyoBackup.read(text) as GoyoBackup.Import.Ready).data

    @Test fun anotherDeviceEndsUpWithTheSameData() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        store.memos.delete(store.memos.items.first().id)
        val other = GoyoStore.withSamples(GoyoStore.CanvasClock)
        other.inbox.add("Only on the other phone")

        other.import(ready(GoyoBackup.export(store.toData())))

        assertEquals(store.toData(), other.toData())
        assertEquals(1, other.memos.trash.size)
    }

    @Test fun undoPutsTheOldDataBack() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        val before = store.toData()
        val undo = store.import(GoyoStore.empty(GoyoStore.CanvasClock).toData())
        assertTrue(store.tasks.items.isEmpty())
        undo()
        assertEquals(before, store.toData())
    }

    @Test fun aFileFromAnOlderAppIsBroughtUpToDate() {
        val v8 = """{"version": 8, "settings": {"defaultPersonaId": "p"},
            "personas": [{"id": "p", "name": "Personal", "color": "Blue", "position": "a"}], "tasks": [], "inbox": []}"""
        val data = ready("\uFEFF$v8")
        assertEquals("Personal", data.areas.single().name)
        assertEquals("p", data.settings.defaultAreaId)
    }

    @Test fun otherFilesAreTurnedDownInsteadOfReadAsEmpty() {
        listOf(
            "",
            "not json",
            "[]",
            "{}",
            """{"version": 9}""",
            """{"version": "x", "areas": [], "tasks": [], "inbox": []}""",
            """{"version": 9, "areas": [{"id": 1}], "tasks": [], "inbox": []}""",
        )
            .forEach { assertEquals(it, GoyoBackup.Import.NotABackup, GoyoBackup.read(it)) }
        val newer = GoyoBackup.export(
            GoyoStore.empty().toData(),
        ).replace("\"version\": ${GoyoData.VERSION}", "\"version\": ${GoyoData.VERSION + 1}")
        assertEquals(GoyoBackup.Import.TooNew, GoyoBackup.read(newer))
    }

    @Test fun describesWhatIsNotInTheTrash() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        store.tasks.add("One", deadline = null)
        repeat(2) { store.inbox.add("Item $it") }
        store.inbox.delete(store.inbox.items.first().id)
        assertEquals("1 task, 0 memos, 0 appointments and 1 inbox item", GoyoBackup.describe(store.toData()))
        assertEquals("goyo-2026-12-03.json", GoyoBackup.fileName(LocalDate.of(2026, 12, 3)))
    }
}
