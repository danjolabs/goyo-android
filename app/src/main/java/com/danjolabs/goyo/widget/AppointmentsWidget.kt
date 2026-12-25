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
import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import com.danjolabs.goyo.navigation.DeepLink
import com.danjolabs.goyo.navigation.Destination
import com.danjolabs.goyo.navigation.OpenRequest
import com.danjolabs.goyo.ui.icons.GoyoIcons

/** Upcoming appointments, soonest first; each opens its group. */
class AppointmentsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.goyo.store
        GoyoWidgets.refreshAt(context, WidgetLists.nextChange(store, store.now()))
        provideContent { AppointmentsWidgetContent(store) }
    }
}

class AppointmentsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AppointmentsWidget()
}

@Composable
internal fun AppointmentsWidgetContent(store: GoyoStore) {
    val context = LocalContext.current
    val rows = WidgetLists.appointments(store)
    val today = store.today()
    WidgetFrame(
        icon = GoyoIcons.Drawables.Appointments,
        title = "Appointments",
        count = null,
        open = context.open(DeepLink(Destination.Appointments)),
    ) {
        if (rows.isEmpty()) {
            EmptyMessage("Nothing coming up", GlanceModifier.defaultWeight())
        } else {
            LazyColumn(GlanceModifier.defaultWeight()) {
                items(rows, itemId = { it.visit.id.hashCode().toLong() }) { (visit, group) ->
                    WidgetRow(
                        title = group.title,
                        detail = AppointmentFormats.dayTime(visit, today),
                        onClick = context.open(
                            DeepLink(Destination.Appointments, OpenRequest.AppointmentGroup(group.id)),
                        ),
                    )
                }
            }
        }
    }
}
