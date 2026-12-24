package com.danjolabs.goyo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.feature.inbox.logic.InboxFormats
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.icons.GoyoIcons

/** The Inbox: how many items, and the items, newest first. */
class InboxWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.goyo.store
        GoyoWidgets.refreshAt(context, WidgetLists.nextChange(store, store.now()))
        provideContent { InboxWidgetContent(store) }
    }
}

class InboxWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = InboxWidget()
}

@Composable
internal fun InboxWidgetContent(store: GoyoStore) {
    val context = LocalContext.current
    val rows = WidgetLists.inbox(store)
    WidgetFrame(
        icon = GoyoIcons.Drawables.Inbox,
        title = "Inbox",
        count = store.inbox.count,
        open = context.open(DeepLink(Destination.Inbox)),
    ) {
        if (rows.isEmpty()) {
            EmptyMessage("Nothing to triage", GlanceModifier.defaultWeight())
        } else {
            LazyColumn(GlanceModifier.defaultWeight()) {
                items(rows, itemId = { it.id.hashCode().toLong() }) { item ->
                    WidgetRow(
                        title = item.title,
                        detail = listOf(
                            Formats.listTime(item.createdAt.toLocalDateTime(), store.now()),
                            InboxFormats.firstLine(item.body),
                        )
                            .filter { it.isNotEmpty() }.joinToString(" · "),
                        onClick = context.open(DeepLink(Destination.Inbox, OpenRequest.InboxItem(item.id))),
                    )
                }
            }
        }
    }
}
