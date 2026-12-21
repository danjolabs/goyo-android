package com.danjolabs.goyo.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import com.danjolabs.goyo.GoyoApplication
import com.danjolabs.goyo.data.GoyoPersistence
import com.danjolabs.goyo.data.GoyoStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.time.LocalDate

/** What each widget draws, and the actions that change data from the home screen. */
@RunWith(RobolectricTestRunner::class)
class WidgetContentTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val store = GoyoStore.empty(GoyoStore.CanvasClock)
    private val today = LocalDate.of(2026, 12, 3)

    @Test fun inboxShowsTheCountItemsAndAddItem() = runGlanceAppWidgetUnitTest {
        store.inbox.add("Buy stamps")
        store.inbox.add("Call the dentist")
        setAppWidgetSize(DpSize(300.dp, 250.dp))
        setContext(context)
        provideComposable { InboxWidgetContent(store) }
        onNode(hasText("Inbox")).assertExists()
        onNode(hasText("2")).assertExists()
        onNode(hasText("Call the dentist")).assertExists()
        onNode(hasText("Add item")).assertExists()
    }

    @Test fun emptyInbox() = runGlanceAppWidgetUnitTest {
        setContext(context)
        provideComposable { InboxWidgetContent(store) }
        onNode(hasText("Nothing to triage")).assertExists()
    }

    @Test fun tasksShowSectionsAndACompleteButtonPerTask() = runGlanceAppWidgetUnitTest {
        store.tasks.add("Renew passport", deadline = today.minusDays(1))
        store.tasks.add("Send invoice", deadline = today)
        setAppWidgetSize(DpSize(300.dp, 250.dp))
        setContext(context)
        provideComposable { TasksWidgetContent(store) }
        onNode(hasText("Overdue · 1")).assertExists()
        onNode(hasText("Today")).assertExists()
        onNode(hasContentDescription("Complete Send invoice")).assertExists()
    }

    @Test fun appointmentsShowTheGroupAndWhen() = runGlanceAppWidgetUnitTest {
        val category = store.appointments.addCategory("Health", store.tasks.defaultPersona.id)
        val group = store.appointments.addGroup(category.id, "Dentist")
        store.appointments.items.add(
            com.danjolabs.goyo.data.model.Appointment(store.nextId(), group.id, today.plusDays(1), java.time.LocalTime.of(15, 0)),
        )
        setAppWidgetSize(DpSize(300.dp, 250.dp))
        setContext(context)
        provideComposable { AppointmentsWidgetContent(store) }
        onNode(hasText("Dentist")).assertExists()
        onNode(hasText("Fri 4 Dec · 15:00")).assertExists()
    }

    @Test fun memosShowPinnedOnesWithAnOpenButton() = runGlanceAppWidgetUnitTest {
        val memo = store.memos.addFromText("Wi-Fi", "pw: 1234")
        store.memos.togglePin(memo.id)
        setAppWidgetSize(DpSize(300.dp, 250.dp))
        setContext(context)
        provideComposable { MemosWidgetContent(store) }
        onNode(hasText("Wi-Fi")).assertExists()
        onNode(hasContentDescription("Open Wi-Fi")).assertExists()
    }

    private val glanceId = object : GlanceId {}
    private val app get() = context as GoyoApplication
    private val dataFile get() = File(context.filesDir, GoyoPersistence.FILE_NAME)

    @Test fun completingATaskSavesIt() = runBlocking {
        val task = app.store.tasks.add("Send invoice", deadline = app.store.today())
        CompleteTaskAction().onAction(context, glanceId, actionParametersOf(CompleteTaskAction.TaskId to task.id))
        assertNotNull(app.store.tasks.get(task.id)!!.completedAt)
        val saved = GoyoPersistence(dataFile).load()!!
        assertNotNull(saved.tasks.single { it.id == task.id }.completedAt)
    }

    @Test fun copyingAMemoPutsItOnTheClipboardAndMarksItUsed() = runBlocking {
        val memo = app.store.memos.addFromText("Wi-Fi", "pw: 1234")
        CopyMemoAction().onAction(context, glanceId, actionParametersOf(CopyMemoAction.MemoId to memo.id))
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        assertEquals(memo.copyAllText(), clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertTrue(app.store.memos.get(memo.id)!!.lastUsed >= memo.lastUsed)
        assertTrue(dataFile.exists())
    }
}
