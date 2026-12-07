package com.danjolabs.goyo.data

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
        // Everything but the id counter, which restore moves past the samples' fixed ids (subtasks are 5000+).
        assertEquals(store.toData(), restored.toData().copy(lastId = loaded.lastId))
        assertEquals(GroupView.Timeline, restored.appointments.view)
        assertTrue(logged.isEmpty())
        assertFalse(tmp.root.resolve("${GoyoPersistence.FILE_NAME}.tmp").exists())
    }

    @Test fun restoredStoreNeverReusesAnId() {
        val data = GoyoStore.withSamples(GoyoStore.CanvasClock).toData()
        val store = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data.copy(lastId = 0)) }
        val subtaskIds = data.tasks.flatMap { t -> t.subtasks.map { it.id } }
        val newId = store.inbox.add("New").id
        assertTrue(newId > subtaskIds.max())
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
        assertEquals(LocalDateTime.of(2026, 12, 15, 16, 0), store.appointments.get(3)!!.validEnd)
        p.save(store.toData())
        val saved = p.file.readText()
        assertFalse(saved.contains("endTime"))
        assertEquals(data.appointments, p.load()!!.appointments)
    }

    @Test fun migrationLeavesNewerFilesAlone() {
        val json = GoyoPersistence.JSON.parseToJsonElement(
            """{"version":2,"appointments":[{"id":3,"groupId":2,"date":"2026-12-15","end":"2026-12-16T01:00"}]}""",
        ).jsonObject
        assertEquals(json, GoyoMigrations.migrate(json))
        // A file with no version is version 1.
        val old = GoyoPersistence.JSON.parseToJsonElement(
            """{"appointments":[{"id":3,"groupId":2,"date":"2026-12-15","time":"09:00","endTime":"09:30"}]}""",
        ).jsonObject
        val migrated = GoyoMigrations.migrate(old)
        assertEquals("2", migrated["version"].toString())
        assertEquals("\"2026-12-15T09:30\"", migrated["appointments"]!!.jsonArray[0].jsonObject["end"].toString())
    }

    @Test fun newerVersionIsNotRead() {
        val p = persistence()
        p.save(GoyoData(version = GoyoData.VERSION + 1))
        assertNull(p.load())
    }

    @Test fun emptyStoreHasOnlyTheDefaultPersona() {
        val store = GoyoStore.empty(GoyoStore.CanvasClock)
        assertEquals(listOf(TaskStore.DEFAULT_PERSONA_NAME), store.tasks.personas.map { it.name })
        assertTrue(store.tasks.defaultPersona.isDefault)
        // Adds and Move to need the default persona.
        val task = store.tasks.addFromText("First task")
        assertEquals(store.tasks.defaultPersona.id, task.personaId)
        store.inbox.add("Dentist")
        store.inbox.moveTo(store.inbox.items.single().id, MoveTarget.Appointment)
        assertEquals(1, store.appointments.groups.size)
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
        assertEquals(samples.tasks.personas.map { it.name }.toSet(), store.tasks.personas.map { it.name }.toSet())
        assertEquals(1, store.tasks.personas.count { it.isDefault })
        // Every id is unique and every reference resolves.
        val d = store.toData()
        val ids = d.personas.map { it.id } + d.tasks.flatMap { t -> listOf(t.id) + t.subtasks.map { it.id } } +
            d.memos.map { it.id } + d.appointmentCategories.map { it.id } + d.appointmentGroups.map { it.id } +
            d.appointments.map { it.id } + d.inbox.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(d.tasks.all { t -> store.tasks.persona(t.personaId) != null })
        assertTrue(d.appointmentCategories.all { store.tasks.persona(it.personaId) != null })
        assertTrue(d.appointmentGroups.all { store.appointments.category(it.categoryId) != null })
        assertTrue(d.appointments.all { store.appointments.group(it.groupId) != null })
        assertTrue(store.tasks.items.drop(1).all { it.order > mine.order })
        assertEquals(store.inbox.items.sortedBy { it.capturedAt }, store.inbox.items.toList())
    }

    @Test fun clearAllLeavesTheDefaultPersona() {
        val store = GoyoStore.withSamples(GoyoStore.CanvasClock)
        store.clearAll()
        val d = store.toData()
        assertTrue(d.tasks.isEmpty() && d.memos.isEmpty() && d.inbox.isEmpty() && d.appointments.isEmpty() && d.appointmentGroups.isEmpty())
        assertEquals(1, d.personas.size)
        assertTrue(d.personas.single().isDefault)
    }
}
