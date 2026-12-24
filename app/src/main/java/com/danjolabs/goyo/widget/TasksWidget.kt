package com.danjolabs.goyo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.icons.GoyoIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The Tasks Due tab for every area: Overdue, then each deadline day, each task with a circle that completes it. */
class TasksWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.goyo.store
        GoyoWidgets.refreshAt(context, WidgetLists.nextChange(store, store.now()))
        provideContent { TasksWidgetContent(store) }
    }
}

class TasksWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TasksWidget()
}

/** Completes the task [TaskId] names; it leaves the Due list, as it does in the app. */
class CompleteTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskId] ?: return
        val app = context.goyo
        withContext(Dispatchers.Main.immediate) { app.store.tasks.setCompleted(id, true) }
        app.flush()
    }

    companion object {
        val TaskId = ActionParameters.Key<String>("taskId")
    }
}

@Composable
internal fun TasksWidgetContent(store: GoyoStore) {
    val context = LocalContext.current
    val groups = WidgetLists.tasks(store)
    WidgetFrame(
        icon = GoyoIcons.Drawables.Tasks,
        title = "Tasks",
        count = groups.sumOf { it.tasks.size },
        open = context.open(DeepLink(Destination.Tasks)),
    ) {
        if (groups.isEmpty()) {
            EmptyMessage("Nothing due", GlanceModifier.defaultWeight())
        } else {
            LazyColumn(GlanceModifier.defaultWeight()) {
                groups.forEach { group ->
                    if (group.label != null) {
                        item(itemId = group.key.hashCode().toLong()) {
                            SectionLabel(group.label, group.late)
                        }
                    }
                    items(group.tasks.take(WidgetLists.MAX_ROWS), itemId = { it.id.hashCode().toLong() }) { task ->
                        TaskRow(task)
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(task: Task) {
    val context = LocalContext.current
    WidgetRow(
        title = task.title,
        detail = listOfNotNull(
            task.dueTime?.let {
                Formats.time(task.deadline!!.atTime(it))
            },
            task.progress,
        ).joinToString(" · "),
        onClick = context.open(DeepLink(Destination.Tasks, OpenRequest.Task(task.id))),
        leading = {
            IconButton(
                GoyoIcons.Drawables.NotDone,
                "Complete ${task.title}",
                actionRunCallback<CompleteTaskAction>(actionParametersOf(CompleteTaskAction.TaskId to task.id)),
            )
        },
    )
}
