package com.danjolabs.goyo.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoButton
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * Settings (`12-mobile-drawer-and-search-c`), opened from the drawer's foot: a back screen with no bottom bar.
 * Sections Account, Organise, Appearance, Data and About. Most rows are placeholders in this prototype, drawn faint
 * ([Setting.unavailable]); Data has Trash ([TrashScreen]), Load sample data and Clear all data, the last two behind
 * a confirm dialog.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val store = LocalGoyoStore.current
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var trashOpen by rememberSaveable { mutableStateOf(false) }
    if (trashOpen) {
        TrashScreen(onBack = { trashOpen = false })
        return
    }
    BackHandler(onBack = onBack)
    PageScaffold(header = { BackHeader(onBack, title = "Settings") }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            val personas = store.tasks.personas.joinToString(" · ") { if (store.tasks.isDefault(it)) "${it.name} (default)" else it.name }
            SettingsCard("Account", listOf(Setting("Account and devices", "2 signed-in devices")))
            SettingsCard("Organise", listOf(Setting("Personas", personas)))
            SettingsCard("Appearance", listOf(Setting("Theme and language", "System · English · Monday")))
            SettingsCard(
                "Data",
                listOf(
                    Setting("Sync", store.syncToReview.let { if (it > 0) "$it changes to review" else "Up to date" }),
                    Setting("Export JSON"),
                    Setting("Trash", store.trash.size.let { if (it == 0) "Empty" else if (it == 1) "1 item" else "$it items" }) {
                        trashOpen = true
                    },
                    Setting("Load sample data", "Adds the demo data to what you have", chevron = false) {
                        confirm = Confirm.LoadSamples
                    },
                    Setting("Clear all data", "Deletes everything on this device", chevron = false, destructive = true) {
                        confirm = Confirm.ClearAll
                    },
                ),
            )
            SettingsCard("About", listOf(Setting("Version", "0.1.0 · API v1", chevron = false)))
        }
    }
    when (confirm) {
        Confirm.LoadSamples -> ConfirmDialog(
            title = "Load sample data?",
            text = "The demo tasks, memos, appointments and inbox items are added to what you have. Nothing is replaced.",
            action = "Load",
            onConfirm = { store.addSamples(); confirm = null },
            onDismiss = { confirm = null },
        )
        Confirm.ClearAll -> ConfirmDialog(
            title = "Clear all data?",
            text = "Every task, memo, appointment and inbox item on this device is deleted. This can't be undone.",
            action = "Clear",
            destructive = true,
            onConfirm = { store.clearAll(); confirm = null },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

private enum class Confirm { LoadSamples, ClearAll }

private data class Setting(
    val title: String,
    val sub: String? = null,
    val chevron: Boolean = true,
    val destructive: Boolean = false,
    val onClick: (() -> Unit)? = null,
) {
    /** A row that leads somewhere (a chevron) but has nothing behind it yet in this prototype. */
    val unavailable: Boolean get() = chevron && onClick == null
}

/** A confirm step in the app's dialog style (the appointment dialogs): Cancel, then the action. */
@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    action: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Goyo.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Goyo.type.backTitle) },
        text = { Text(text, style = Goyo.type.control, color = c.mutedForeground) },
        confirmButton = {
            GoyoButton(
                action, onConfirm, Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = if (destructive) ButtonVariant.Danger else ButtonVariant.Primary,
            )
        },
        dismissButton = { GoyoButton("Cancel", onDismiss, Modifier.heightIn(min = GoyoDimens.targetMin), variant = ButtonVariant.Ghost) },
        containerColor = c.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

/** `sec(…)` then `.card` with `.r` rows: title over a muted sub line, chevron on the right. */
@Composable
private fun SettingsCard(section: String, rows: List<Setting>) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radiusLg)
    SectionLabel(section)
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape).border(1.dp, c.border, shape)) {
        rows.forEachIndexed { i, r ->
            if (i > 0) Hairline()
            Row(
                Modifier.fillMaxWidth()
                    .then(if (r.onClick != null) Modifier.clickable(role = Role.Button, onClick = r.onClick) else Modifier)
                    .defaultMinSize(minHeight = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp)
                    .then(
                        if (r.unavailable) Modifier.alpha(GoyoDimens.unavailableAlpha).semantics { disabled() } else Modifier,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = Goyo.type.control, color = if (r.destructive) c.destructive else c.foreground)
                    if (r.sub != null) Text(r.sub, style = Goyo.type.rowMeta, color = c.mutedForeground)
                }
                if (r.chevron) GoyoIcon(Lucide.ChevronRight, null, size = 18.dp, tint = c.mutedForeground)
            }
        }
    }
}
