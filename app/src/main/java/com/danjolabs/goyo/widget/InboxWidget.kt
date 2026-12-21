package com.danjolabs.goyo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.feature.inbox.InboxFormats
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.icons.GoyoIcons

/** The Inbox: how many items, the newest first, and Add item, which opens the Inbox with its add row ready to type. */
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
    val add = context.open(DeepLink(Destination.Inbox, OpenRequest.NewInboxItem))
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
                        detail = listOf(Formats.listTime(item.capturedAt.toLocalDateTime(), store.now()), InboxFormats.firstLine(item.body))
                            .filter { it.isNotEmpty() }.joinToString(" · "),
                        onClick = context.open(DeepLink(Destination.Inbox, OpenRequest.InboxItem(item.id))),
                    )
                }
            }
        }
        Row(
            GlanceModifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp).clickable(add),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(GoyoIcons.Drawables.Add, null, WidgetColors.muted)
            Spacer(GlanceModifier.width(8.dp))
            Text("Add item", style = TextStyle(color = WidgetColors.muted, fontSize = 14.sp))
        }
    }
}
