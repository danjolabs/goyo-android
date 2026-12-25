package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.areas.AreaStore
import com.danjolabs.goyo.data.backup.GoyoJson
import com.danjolabs.goyo.data.backup.GoyoMigrations
import com.danjolabs.goyo.data.samples.addSamples
import com.danjolabs.goyo.data.tasks.TaskStore
import com.danjolabs.goyo.lib.Ids
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The data as JSON, and what older exports become when they are read. */
class GoyoDataTest {
    private fun read(text: String): GoyoData = GoyoJson.decode(GoyoJson.format.parseToJsonElement(text).jsonObject)

    @Test fun aTaskNoteLoadsAsItsDescription() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val id = store.tasks.addFromText("From the inbox", "Bring the forms").id
        val saved = GoyoJson.encode(store.toData())
        assertTrue(saved.contains("\"note\": \"Bring the forms\""))
        assertEquals("Bring the forms", read(saved).tasks.single { it.id == id }.note)
    }

    @Test fun newIdsAreUniqueUuidV7s() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val ids = List(200) { store.inbox.add("Item $it").id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { Ids.isValid(it) && it[14] == '7' })
    }

    @Test fun version2NumericIdsBecomeUuidsAndKeepTheirReferences() {
        val v2 = """{"version": 2, "lastId": 12,
            "personas": [{"id": 1, "name": "Personal", "color": "Blue", "isDefault": true}],
            "tasks": [{"id": 5, "title": "T", "personaId": 1, "createdAt": "2026-12-01T09:00",
                       "tree": [[{"id": 6, "title": "a"}, {"id": 7, "title": "b"}]]}],
            "appointmentCategories": [{"id": 8, "name": "병원", "personaId": 1}],
            "appointmentGroups": [{"id": 9, "title": "치과", "categoryId": 8}],
            "appointments": [{"id": 10, "groupId": 9, "date": "2026-12-15"}],
            "inbox": [{"id": 11, "title": "i", "body": "", "capturedAt": "2026-12-01T09:00"}]}"""
        val data = read(v2)
        val area = data.areas.single().id
        assertTrue(Ids.isValid(area))
        assertEquals(area, data.tasks.single().areaId)
        assertEquals(area, data.appointmentCategories.single().areaId)
        assertEquals(data.appointmentCategories.single().id, data.appointmentGroups.single().categoryId)
        assertEquals(data.appointmentGroups.single().id, data.appointments.single().groupId)
        val all = listOf(area, data.tasks.single().id, data.inbox.single().id) + data.tasks.single().subtasks.map {
            it.id
        }
        assertEquals(all.size, all.toSet().size)
        assertEquals(GoyoData.VERSION, data.version)
    }

    @Test fun appointmentsSavedBeforeEndTimesLoadWithNone() {
        // A file from before Appointment ends existed (version 1, no endTime).
        val data = read(
            """
            {"version":1,"lastId":2,"appointmentCategories":[{"id":1,"name":"병원","personaId":0}],
             "appointmentGroups":[{"id":2,"title":"치과 - AAA 치과","categoryId":1}],
             "appointments":[{"id":3,"groupId":2,"date":"2026-12-08","time":"11:00","note":"Scaling"}]}
            """.trimIndent(),
        )
        val a = data.appointments.single()
        assertEquals(LocalTime.of(11, 0), a.time)
        assertNull(a.endAt)
        assertEquals(GoyoData.VERSION, data.version)
        // And an end, on a later day too, round-trips.
        val withEnd = a.copy(endAt = LocalDateTime.of(2026, 12, 9, 1, 30))
        val saved = GoyoJson.encode(GoyoData(appointments = listOf(withEnd)))
        assertTrue(saved.contains("\"endAt\": \"2026-12-09T01:30\""))
        assertEquals(withEnd, read(saved).appointments.single())
    }

    @Test fun version1EndTimesBecomeEndsOnTheSameDay() {
        // Version 1 saved an end as a time on the appointment's own day.
        val data = read(
            """
            {"version":1,"lastId":5,"appointmentCategories":[{"id":1,"name":"병원","personaId":0}],
             "appointmentGroups":[{"id":2,"title":"치과 - AAA 치과","categoryId":1}],
             "appointments":[
              {"id":3,"groupId":2,"date":"2026-12-15","time":"15:00","note":"Scaling","endTime":"16:00"},
              {"id":4,"groupId":2,"date":"2026-12-16","time":"10:00","note":"","endTime":null},
              {"id":5,"groupId":2,"date":"2026-12-17","note":"Date only"}]}
            """.trimIndent(),
        )
        assertEquals(GoyoData.VERSION, data.version)
        val (scaling, noEnd, dateOnly) = data.appointments
        assertEquals(LocalDateTime.of(2026, 12, 15, 16, 0), scaling.endAt)
        assertEquals(LocalTime.of(15, 0), scaling.time)
        assertEquals("Scaling", scaling.note)
        assertNull(noEnd.endAt)
        assertNull(dateOnly.endAt)
        // The store keeps it, and saves it in the new form.
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }
        assertEquals(
            LocalDateTime.of(2026, 12, 15, 16, 0),
            store.appointments.items.first {
                it.note == "Scaling"
            }.validEnd,
        )
        val saved = GoyoJson.encode(store.toData())
        assertFalse(saved.contains("endTime"))
        assertEquals(data.appointments, read(saved).appointments)
    }

    @Test fun version3MomentsGetTheDevicesZone() {
        val seoul = java.time.ZoneId.of("Asia/Seoul")
        val v3 = GoyoJson.format.parseToJsonElement(
            """{"version": 3,
            "tasks": [{"id": "t", "title": "T", "personaId": "p", "createdAt": "2026-12-01T09:00",
                       "completedAt": "2026-12-02T18:30", "deadline": "2026-12-02"}],
            "memos": [{"id": "m", "title": "M", "lastUsed": "2026-12-03T08:00"}],
            "appointments": [{"id": "a", "groupId": "g", "date": "2026-12-15", "time": "15:00"}],
            "inbox": [{"id": "i", "title": "i", "body": "", "capturedAt": "2026-12-01T09:41"}]}""",
        ).jsonObject
        val data = GoyoJson.format.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v3, seoul))
        val task = data.tasks.single()
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, seoul), task.createdAt)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 2, 18, 30, 0, 0, seoul), task.completedAt)
        assertNull(task.archivedAt)
        assertEquals("Asia/Seoul", task.deadlineZone)
        assertEquals("Asia/Seoul", data.appointments.single().zone)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 3, 8, 0, 0, 0, seoul), data.memos.single().lastUsedAt)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 1, 9, 41, 0, 0, seoul), data.inbox.single().createdAt)
        assertEquals(GoyoData.VERSION, data.version)
    }

    @Test fun version4OrderBecomesPositions() {
        val v4 = GoyoJson.format.parseToJsonElement(
            """{"version": 4,
            "tasks": [
              {"id": "a", "title": "A", "personaId": "p", "createdAt": "2026-12-01T09:00+09:00[Asia/Seoul]", "order": 3},
              {"id": "b", "title": "B", "personaId": "p", "createdAt": "2026-12-01T09:00+09:00[Asia/Seoul]", "order": 1},
              {"id": "c", "title": "C", "personaId": "p", "createdAt": "2026-12-01T09:00+09:00[Asia/Seoul]", "order": 2}],
            "memos": [
              {"id": "m1", "title": "M1", "pinned": false, "lastUsed": "2026-12-01T09:00+09:00[Asia/Seoul]"},
              {"id": "m2", "title": "M2", "pinned": true, "lastUsed": "2026-12-01T09:00+09:00[Asia/Seoul]"},
              {"id": "m3", "title": "M3", "pinned": false, "lastUsed": "2026-12-01T09:00+09:00[Asia/Seoul]"}]}""",
        ).jsonObject
        val data = GoyoJson.format.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v4))
        assertEquals(listOf("b", "c", "a"), data.tasks.sortedBy { it.position }.map { it.id })
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }
        assertEquals(listOf("m2"), store.memos.pinned.map { it.id })
        assertEquals(listOf("m1", "m3"), store.memos.others.map { it.id })
    }

    @Test fun migrationLeavesNewerFilesAlone() {
        val json = GoyoJson.format.parseToJsonElement(
            """{"version":${GoyoData.VERSION},"appointments":[{"id":"a","groupId":"g","date":"2026-12-15","endAt":"2026-12-16T01:00"}]}""",
        ).jsonObject
        assertEquals(json, GoyoMigrations.migrate(json))
        // A file with no version is version 1.
        val old = GoyoJson.format.parseToJsonElement(
            """{"appointments":[{"id":3,"groupId":2,"date":"2026-12-15","time":"09:00","endTime":"09:30"}]}""",
        ).jsonObject
        val migrated = GoyoMigrations.migrate(old)
        assertEquals(GoyoData.VERSION.toString(), migrated["version"].toString())
        assertEquals("\"2026-12-15T09:30\"", migrated["appointments"]!!.jsonArray[0].jsonObject["endAt"].toString())
    }

    @Test fun newerVersionIsNotRead() {
        assertThrows(IllegalArgumentException::class.java) {
            read(GoyoJson.encode(GoyoData(version = GoyoData.VERSION + 1)))
        }
    }

    @Test fun emptyStoreHasOnlyTheDefaultArea() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        assertEquals(listOf(AreaStore.DEFAULT_NAME), store.areas.items.map { it.name })
        assertEquals(Ids.DEFAULT_AREA, store.areas.default.id) // the same on every device
        // Adds and Move to need the default area.
        val task = store.tasks.addFromText("First task")
        assertEquals(store.areas.default.id, task.areaId)
        store.inbox.add("Dentist")
        store.inbox.moveToTask(store.inbox.items.single().id, "Dentist", store.areas.default.id, null)
        assertEquals(2, store.tasks.items.size)
    }

    @Test fun samplesAreAddedToExistingData() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val mine = store.tasks.addFromText("Mine")
        store.inbox.add("Captured now")
        store.addSamples()
        val samples = GoyoStore.withSamples(GoyoStore.CanvasClock)

        assertEquals(samples.tasks.items.size + 1, store.tasks.items.size)
        assertEquals(mine, store.tasks.items.first())
        assertEquals(samples.memos.items.size, store.memos.items.size)
        assertEquals(samples.inbox.items.size + 1, store.inbox.items.size)
        assertEquals("Captured now", store.inbox.items.last().title)
        assertEquals(samples.appointments.items.size, store.appointments.items.size)
        // Personal joins the existing default; the rest are added. One default.
        assertEquals(samples.areas.items.map { it.name }.toSet(), store.areas.items.map { it.name }.toSet())
        assertEquals(1, store.areas.items.count(store.areas::isDefault))
        // Every id is unique and every reference resolves.
        val d = store.toData()
        val ids = d.areas.map { it.id } + d.tasks.flatMap { t -> listOf(t.id) + t.subtasks.map { it.id } } +
            d.memos.map { it.id } + d.appointmentCategories.map { it.id } + d.appointmentGroups.map { it.id } +
            d.appointments.map { it.id } + d.inbox.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(d.tasks.all { t -> store.areas.get(t.areaId) != null })
        assertTrue(d.appointmentCategories.all { store.areas.get(it.areaId) != null })
        assertTrue(d.appointmentGroups.all { store.appointments.category(it.categoryId) != null })
        assertTrue(d.appointments.all { store.appointments.group(it.groupId) != null })
        assertTrue(store.tasks.items.drop(1).all { it.position > mine.position })
        assertEquals(store.inbox.items.sortedBy { it.createdAt }, store.inbox.items.toList())
    }

    @Test fun clearAllLeavesTheDefaultArea() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        store.clearAll()
        val d = store.toData()
        assertTrue(
            d.tasks.isEmpty() &&
                d.memos.isEmpty() &&
                d.inbox.isEmpty() &&
                d.appointments.isEmpty() &&
                d.appointmentGroups.isEmpty(),
        )
        assertEquals(1, d.areas.size)
        assertEquals(d.settings.defaultAreaId, d.areas.single().id)
    }

    @Test fun version7DefaultFlagBecomesASetting() {
        val v7 = GoyoJson.format.parseToJsonElement(
            """{"version": 7, "personas": [
              {"id": "a", "name": "Work", "color": "Gray"},
              {"id": "b", "name": "Personal", "color": "Blue", "isDefault": true}]}""",
        ).jsonObject
        val data = GoyoJson.format.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v7))
        assertEquals("b", data.settings.defaultAreaId)
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }
        assertEquals("Personal", store.areas.default.name)
    }

    @Test fun version8PersonasBecomeAreas() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        val work = store.areas.items.first { !store.areas.isDefault(it) }
        val data = store.toData().let { it.copy(settings = it.settings.copy(defaultAreaId = work.id)) }
        val v8 = GoyoJson.encode(data)
            .replace("\"version\": ${GoyoData.VERSION}", "\"version\": 8")
            .replace("\"areas\":", "\"personas\":")
            .replace("\"areaId\":", "\"personaId\":")
            .replace("\"defaultAreaId\":", "\"defaultPersonaId\":")
        assertFalse(v8.contains("rea\":") || v8.contains("reaId\":") || v8.contains("reas\":"))
        assertEquals(data, read(v8))
    }

    @Test fun version9ColourNamesBecomeCodes() {
        val v9 = """{"version": 9, "settings": {"defaultAreaId": "a"}, "areas": [
              {"id": "a", "name": "Personal", "color": "Blue"}, {"id": "b", "name": "Health", "color": "Green"}]}"""
        val data = read(v9)
        assertEquals(listOf("#2563eb", "#16a34a"), data.areas.map { it.color.toString() })
        val saved = GoyoJson.encode(data)
        assertTrue(saved.contains("\"color\": \"#2563eb\""))
        assertEquals(data, read(saved))
    }
}
