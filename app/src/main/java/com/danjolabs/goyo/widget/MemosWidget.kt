package com.danjolabs.goyo.widget

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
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
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.icons.GoyoIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Memos, in the Memos list's order: tapping one copies it all, the arrow opens it. */
class MemosWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.goyo.store
        GoyoWidgets.refreshAt(context, WidgetLists.nextChange(store, store.now()))
        provideContent { MemosWidgetContent(store) }
    }
}

class MemosWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MemosWidget()
}

/** Copies the memo [MemoId] names, as the app's Copy all does, and marks it used. */
class CopyMemoAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[MemoId] ?: return
        val app = context.goyo
        withContext(Dispatchers.Main.immediate) {
            val memo = app.store.memos.get(id) ?: return@withContext
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText(memo.title, memo.copyAllText()))
            app.store.memos.touch(id)
            // Android 13 and later confirm a copy themselves.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, "Copied “${memo.title}”", Toast.LENGTH_SHORT).show()
            }
        }
        app.flush()
    }

    companion object {
        val MemoId = ActionParameters.Key<String>("memoId")
    }
}

@Composable
internal fun MemosWidgetContent(store: GoyoStore) {
    val context = LocalContext.current
    val rows = WidgetLists.memos(store)
    WidgetFrame(
        icon = GoyoIcons.Drawables.Memos,
        title = "Memos",
        count = null,
        open = context.open(DeepLink(Destination.Memos)),
    ) {
        if (rows.isEmpty()) {
            EmptyMessage("No memos", GlanceModifier.defaultWeight())
        } else {
            LazyColumn(GlanceModifier.defaultWeight()) {
                items(rows, itemId = { it.id.hashCode().toLong() }) { memo ->
                    WidgetRow(
                        title = memo.title,
                        detail = memo.firstLine,
                        onClick = actionRunCallback<CopyMemoAction>(
                            actionParametersOf(CopyMemoAction.MemoId to memo.id),
                        ),
                        trailing = {
                            IconButton(
                                GoyoIcons.Drawables.Open,
                                "Open ${memo.title}",
                                context.open(DeepLink(Destination.Memos, OpenRequest.Memo(memo.id))),
                            )
                        },
                    )
                }
            }
        }
    }
}
