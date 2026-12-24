package com.danjolabs.goyo.data

import com.danjolabs.goyo.data.model.GroupView
import com.danjolabs.goyo.data.model.Ids
import com.danjolabs.goyo.data.model.sampleId
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class GoyoPersistenceTest {
    @get:Rule val tmp = TemporaryFolder()

    private val logged = mutableListOf<String>()
    private fun persistence() = GoyoPersistence(tmp.root.resolve(GoyoPersistence.FILE_NAME)) { msg, _ -> logged += msg }

    @Test fun samplesSurviveASaveAndLoad() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock).apply {
            appointments.view = GroupView.Timeline
            tasks.add("Timed", deadline = LocalDate.of(2026, 12, 4)).let { t -> tasks.update(t.id) { it.copy(dueTime = java.time.LocalTime.of(9, 30)) } }
        }
        val p = persistence()
        p.save(store.toData())

        val loaded = p.load()
        assertNotNull(loaded)
        assertEquals(store.toData(), loaded)
        assertEquals(GoyoData.VERSION, loaded!!.version)

        val restored = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(loaded) }
        assertEquals(store.toData(), restored.toData())
        // The group view is the device's (DevicePrefs), not part of the data file.
        assertEquals(GroupView.Summary, restored.appointments.view)
        assertTrue(logged.isEmpty())
        assertFalse(tmp.root.resolve("${GoyoPersistence.FILE_NAME}.tmp").exists())
    }

    @Test fun aTaskNoteLoadsAsItsDescription() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        val id = store.tasks.addFromText("From the inbox", "Bring the forms").id
        val p = persistence()
        p.save(store.toData())
        val saved = p.file.readText()
        assertTrue(saved.contains("\"description\": \"Bring the forms\""))
        p.file.writeText(saved.replace("\"description\":", "\"note\":"))

        assertEquals("Bring the forms", p.load()!!.tasks.single { it.id == id }.description)
        assertTrue(logged.isEmpty())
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
        tmp.root.resolve(GoyoPersistence.FILE_NAME).writeText(v2)
        val data = GoyoPersistence(tmp.root.resolve(GoyoPersistence.FILE_NAME)) { _, e -> throw AssertionError(e) }.load()!!
        val area = data.areas.single().id
        assertTrue(Ids.isValid(area))
        assertEquals(area, data.tasks.single().areaId)
        assertEquals(area, data.appointmentCategories.single().areaId)
        assertEquals(data.appointmentCategories.single().id, data.appointmentGroups.single().categoryId)
        assertEquals(data.appointmentGroups.single().id, data.appointments.single().groupId)
        val all = listOf(area, data.tasks.single().id, data.inbox.single().id) + data.tasks.single().subtasks.map { it.id }
        assertEquals(all.size, all.toSet().size)
        assertEquals(GoyoData.VERSION, data.version)
    }

    @Test fun noFileLoadsNull() {
        assertNull(persistence().load())
        assertTrue(logged.isEmpty())
    }

    @Test fun corruptFileLoadsNullAndIsKept() {
        val p = persistence()
        p.file.writeText("{ not json")
        assertNull(p.load())
        assertEquals(1, logged.size)
        val copies = tmp.root.listFiles()!!.filter { it.name.contains(".corrupt-") }
        assertEquals(1, copies.size)
        assertEquals("{ not json", copies.single().readText())
    }

    @Test fun appointmentsSavedBeforeEndTimesLoadWithNone() {
        val p = persistence()
        // A file from before Appointment ends existed (version 1, no endTime).
        p.file.writeText(
            """
            {"version":1,"lastId":2,"appointmentCategories":[{"id":1,"name":"병원","personaId":0}],
             "appointmentGroups":[{"id":2,"title":"치과 - AAA 치과","categoryId":1}],
             "appointments":[{"id":3,"groupId":2,"date":"2026-12-08","time":"11:00","note":"Scaling"}]}
            """.trimIndent(),
        )
        val data = p.load()!!
        val a = data.appointments.single()
        assertEquals(LocalTime.of(11, 0), a.time)
        assertNull(a.end)
        assertEquals(GoyoData.VERSION, data.version)
        assertTrue(logged.isEmpty())
        // And an end, on a later day too, round-trips.
        val withEnd = a.copy(end = LocalDateTime.of(2026, 12, 9, 1, 30))
        p.save(GoyoData(appointments = listOf(withEnd)))
        assertTrue(p.file.readText().contains("\"end\": \"2026-12-09T01:30\""))
        assertEquals(withEnd, p.load()!!.appointments.single())
    }

    @Test fun version1EndTimesBecomeEndsOnTheSameDay() {
        val p = persistence()
        // Version 1 saved an end as a time on the appointment's own day.
        p.file.writeText(
            """
            {"version":1,"lastId":5,"appointmentCategories":[{"id":1,"name":"병원","personaId":0}],
             "appointmentGroups":[{"id":2,"title":"치과 - AAA 치과","categoryId":1}],
             "appointments":[
              {"id":3,"groupId":2,"date":"2026-12-15","time":"15:00","note":"Scaling","endTime":"16:00"},
              {"id":4,"groupId":2,"date":"2026-12-16","time":"10:00","note":"","endTime":null},
              {"id":5,"groupId":2,"date":"2026-12-17","note":"Date only"}]}
            """.trimIndent(),
        )
        val data = p.load()!!
        assertTrue(logged.isEmpty())
        assertEquals(GoyoData.VERSION, data.version)
        val (scaling, noEnd, dateOnly) = data.appointments
        assertEquals(LocalDateTime.of(2026, 12, 15, 16, 0), scaling.end)
        assertEquals(LocalTime.of(15, 0), scaling.time)
        assertEquals("Scaling", scaling.note)
        assertNull(noEnd.end)
        assertNull(dateOnly.end)
        // The store keeps it, and saves it in the new form.
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }
        assertEquals(LocalDateTime.of(2026, 12, 15, 16, 0), store.appointments.items.first { it.note == "Scaling" }.validEnd)
        p.save(store.toData())
        val saved = p.file.readText()
        assertFalse(saved.contains("endTime"))
        assertEquals(data.appointments, p.load()!!.appointments)
    }

    @Test fun version3MomentsGetTheDevicesZone() {
        val seoul = java.time.ZoneId.of("Asia/Seoul")
        val v3 = GoyoPersistence.JSON.parseToJsonElement(
            """{"version": 3,
            "tasks": [{"id": "t", "title": "T", "personaId": "p", "createdAt": "2026-12-01T09:00",
                       "completedAt": "2026-12-02T18:30", "deadline": "2026-12-02"}],
            "memos": [{"id": "m", "title": "M", "lastUsed": "2026-12-03T08:00"}],
            "appointments": [{"id": "a", "groupId": "g", "date": "2026-12-15", "time": "15:00"}],
            "inbox": [{"id": "i", "title": "i", "body": "", "capturedAt": "2026-12-01T09:41"}]}""",
        ).jsonObject
        val data = GoyoPersistence.JSON.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v3, seoul))
        val task = data.tasks.single()
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, seoul), task.createdAt)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 2, 18, 30, 0, 0, seoul), task.completedAt)
        assertNull(task.archivedAt)
        assertEquals("Asia/Seoul", task.zone)
        assertEquals("Asia/Seoul", data.appointments.single().zone)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 3, 8, 0, 0, 0, seoul), data.memos.single().lastUsed)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 1, 9, 41, 0, 0, seoul), data.inbox.single().capturedAt)
        assertEquals(GoyoData.VERSION, data.version)
    }

    @Test fun version4OrderBecomesPositions() {
        val v4 = GoyoPersistence.JSON.parseToJsonElement(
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
        val data = GoyoPersistence.JSON.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v4))
        assertEquals(listOf("b", "c", "a"), data.tasks.sortedBy { it.position }.map { it.id })
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }
        assertEquals(listOf("m2"), store.memos.pinned.map { it.id })
        assertEquals(listOf("m1", "m3"), store.memos.others.map { it.id })
    }

    @Test fun migrationLeavesNewerFilesAlone() {
        val json = GoyoPersistence.JSON.parseToJsonElement(
            """{"version":${GoyoData.VERSION},"appointments":[{"id":"a","groupId":"g","date":"2026-12-15","end":"2026-12-16T01:00"}]}""",
        ).jsonObject
        assertEquals(json, GoyoMigrations.migrate(json))
        // A file with no version is version 1.
        val old = GoyoPersistence.JSON.parseToJsonElement(
            """{"appointments":[{"id":3,"groupId":2,"date":"2026-12-15","time":"09:00","endTime":"09:30"}]}""",
        ).jsonObject
        val migrated = GoyoMigrations.migrate(old)
        assertEquals(GoyoData.VERSION.toString(), migrated["version"].toString())
        assertEquals("\"2026-12-15T09:30\"", migrated["appointments"]!!.jsonArray[0].jsonObject["end"].toString())
    }

    @Test fun newerVersionIsNotRead() {
        val p = persistence()
        p.save(GoyoData(version = GoyoData.VERSION + 1))
        assertNull(p.load())
    }

    @Test fun emptyStoreHasOnlyTheDefaultArea() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        assertEquals(listOf(TaskStore.DEFAULT_AREA_NAME), store.tasks.areas.map { it.name })
        assertEquals(Ids.DEFAULT_AREA, store.tasks.defaultArea.id) // the same on every device
        // Adds and Move to need the default area.
        val task = store.tasks.addFromText("First task")
        assertEquals(store.tasks.defaultArea.id, task.areaId)
        store.inbox.add("Dentist")
        store.inbox.moveToTask(store.inbox.items.single().id, "Dentist", store.tasks.defaultArea.id, null)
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
        assertEquals(samples.tasks.areas.map { it.name }.toSet(), store.tasks.areas.map { it.name }.toSet())
        assertEquals(1, store.tasks.areas.count(store.tasks::isDefault))
        // Every id is unique and every reference resolves.
        val d = store.toData()
        val ids = d.areas.map { it.id } + d.tasks.flatMap { t -> listOf(t.id) + t.subtasks.map { it.id } } +
            d.memos.map { it.id } + d.appointmentCategories.map { it.id } + d.appointmentGroups.map { it.id } +
            d.appointments.map { it.id } + d.inbox.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(d.tasks.all { t -> store.tasks.area(t.areaId) != null })
        assertTrue(d.appointmentCategories.all { store.tasks.area(it.areaId) != null })
        assertTrue(d.appointmentGroups.all { store.appointments.category(it.categoryId) != null })
        assertTrue(d.appointments.all { store.appointments.group(it.groupId) != null })
        assertTrue(store.tasks.items.drop(1).all { it.position > mine.position })
        assertEquals(store.inbox.items.sortedBy { it.capturedAt }, store.inbox.items.toList())
    }

    @Test fun clearAllLeavesTheDefaultArea() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        store.clearAll()
        val d = store.toData()
        assertTrue(d.tasks.isEmpty() && d.memos.isEmpty() && d.inbox.isEmpty() && d.appointments.isEmpty() && d.appointmentGroups.isEmpty())
        assertEquals(1, d.areas.size)
        assertEquals(d.settings.defaultAreaId, d.areas.single().id)
    }

    @Test fun version7DefaultFlagBecomesASetting() {
        val v7 = GoyoPersistence.JSON.parseToJsonElement(
            """{"version": 7, "personas": [
              {"id": "a", "name": "Work", "color": "Gray"},
              {"id": "b", "name": "Personal", "color": "Blue", "isDefault": true}]}""",
        ).jsonObject
        val data = GoyoPersistence.JSON.decodeFromJsonElement(GoyoData.serializer(), GoyoMigrations.migrate(v7))
        assertEquals("b", data.settings.defaultAreaId)
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }
        assertEquals("Personal", store.tasks.defaultArea.name)
    }

    @Test fun version8PersonasBecomeAreas() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        val work = store.tasks.areas.first { !store.tasks.isDefault(it) }
        val data = store.toData().let { it.copy(settings = it.settings.copy(defaultAreaId = work.id)) }
        val p = persistence()
        p.save(data)
        val v8 = p.file.readText()
            .replace("\"version\": ${GoyoData.VERSION}", "\"version\": 8")
            .replace("\"areas\":", "\"personas\":")
            .replace("\"areaId\":", "\"personaId\":")
            .replace("\"defaultAreaId\":", "\"defaultPersonaId\":")
        assertFalse(v8.contains("rea\":") || v8.contains("reaId\":") || v8.contains("reas\":"))
        p.file.writeText(v8)

        assertEquals(data, p.load())
        assertTrue(logged.isEmpty())
    }

    @Test fun version9ColourNamesBecomeCodes() {
        val v9 = """{"version": 9, "settings": {"defaultAreaId": "a"}, "areas": [
              {"id": "a", "name": "Personal", "color": "Blue"}, {"id": "b", "name": "Health", "color": "Green"}]}"""
        val p = persistence()
        p.file.writeText(v9)
        val data = p.load()!!
        assertEquals(listOf("#2563eb", "#16a34a"), data.areas.map { it.color.toString() })
        p.save(data)
        assertTrue(p.file.readText().contains("\"color\": \"#2563eb\""))
        assertEquals(data, p.load())
        assertTrue(logged.isEmpty())
    }
}
