package com.danjolabs.goyo.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.updateAll
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Every home-screen widget, and how they are kept current. */
object GoyoWidgets {
    val all: List<GlanceAppWidget> by lazy { listOf(InboxWidget(), TasksWidget(), AppointmentsWidget(), MemosWidget()) }

    /** Redraws every placed widget from the store. */
    suspend fun updateAll(context: Context) {
        all.forEach { it.updateAll(context) }
    }

    /**
     * Asks for a redraw at [at] (device time), replacing any asked for before. Inexact and not waking the device:
     * a widget a few minutes late on a sleeping phone is fine, and it costs no alarm permission.
     */
    fun refreshAt(context: Context, at: LocalDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.set(AlarmManager.RTC, millis, refreshIntent(context))
    }

    private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, WidgetRefreshReceiver::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal const val ACTION_REFRESH = "com.danjolabs.goyo.widget.REFRESH"
}

/** Redraws the widgets when the day turns or an appointment passes ([GoyoWidgets.refreshAt]) and when the clock or zone changes. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                context.goyo.store.tick()
                GoyoWidgets.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}
