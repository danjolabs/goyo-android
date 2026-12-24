package com.danjolabs.goyo.feature.trash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.trash.TrashEntry
import com.danjolabs.goyo.feature.appointments.logic.AppointmentFormats
import com.danjolabs.goyo.ui.Formats
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.CompactRow
import com.danjolabs.goyo.ui.components.ConfirmDialog
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo

/**
 * Settings → Trash. Everything deleted, newest first: inbox items, tasks, memos, appointment categories, groups
 * (with the visits deleted together with them) and single visits. Each row's ⋮ has Restore and Delete forever;
 * the header has Empty trash. Both forever actions ask first. Items older than [GoyoStore.TRASH_DAYS] days are
 * deleted at launch ([GoyoStore.purgeExpiredTrash]).
 */
@Composable
fun TrashScreen(onBack: () -> Unit) {
    val store = LocalGoyoStore.current
    val entries = store.trash
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<TrashConfirm?>(null) }
    BackHandler(onBack = onBack)
    PageScaffold(
        header = {
            BackHeader(onBack, title = "Trash") {
                if (entries.isNotEmpty()) {
                    GoyoButton("Empty trash", { confirm = TrashConfirm.Empty }, variant = ButtonVariant.Ghost)
                }
            }
        },
    ) {
        if (entries.isEmpty()) {
            Text(
                "Nothing in the trash", Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                style = Goyo.type.label, color = Goyo.colors.mutedForeground, textAlign = TextAlign.Center,
            )
            return@PageScaffold
        }
        val now = store.now()
        LazyColumn(Modifier.fillMaxWidth()) {
            items(entries, key = { "${it.kind}-${it.id}" }) { e ->
                val key = "${e.kind}-${e.id}"
                Box {
                    CompactRow(
                        title = e.title,
                        body = describe(e, now.toLocalDate()),
                        time = Formats.listTime(e.deletedAt.toLocalDateTime(), now),
                        onClick = { menuFor = key },
                        onMenu = { menuFor = key },
                        menuOpen = menuFor == key,
                        menu = {
                            GoyoMenu(expanded = menuFor == key, onDismiss = { menuFor = null }) {
                                GoyoMenuItem("Restore", { menuFor = null; store.restore(e) }, icon = GoyoIcons.Restore)
                                GoyoMenuItem(
                                    "Delete forever", { menuFor = null; confirm = TrashConfirm.One(e) },
                                    icon = GoyoIcons.Delete, danger = true,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
    when (val c = confirm) {
        is TrashConfirm.One -> ConfirmDialog(
            title = "Delete “${c.entry.title}” forever?",
            text = "It can't be restored after this.",
            action = "Delete",
            destructive = true,
            onConfirm = { store.purge(c.entry); confirm = null },
            onDismiss = { confirm = null },
        )
        TrashConfirm.Empty -> ConfirmDialog(
            title = "Empty the trash?",
            text = "Everything in the trash is deleted forever. It can't be restored after this.",
            action = "Empty",
            destructive = true,
            onConfirm = { store.emptyTrash(); confirm = null },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

private sealed interface TrashConfirm {
    data class One(val entry: TrashEntry) : TrashConfirm
    data object Empty : TrashConfirm
}

/** "Task · 1/4", "Appointment · Tue 15 Dec", "Appointment group · 2 appointments". */
private fun describe(e: TrashEntry, today: java.time.LocalDate): String =
    listOfNotNull(e.kind.label, e.detail, e.date?.let { AppointmentFormats.day(it, today) }).joinToString(" · ")
