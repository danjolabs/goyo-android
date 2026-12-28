package com.danjolabs.goyo.feature.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.BuildConfig
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.backup.GoyoBackup
import com.danjolabs.goyo.data.samples.addSamples
import com.danjolabs.goyo.data.settings.ThemeChoice
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.ConfirmDialog
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.components.count
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings, opened from the drawer's foot: a back screen with no bottom bar.
 * Data exports to and imports from a file the user picks. Testing fills the app with samples or empties it.
 * All but the export ask first. Trash is in the drawer.
 *
 * [version] is shown under About; tests pin it, as its commit hash changes with every build.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAreas: () -> Unit = {},
    onLicenses: () -> Unit = {},
    version: String = "v${BuildConfig.VERSION_NAME}",
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    val files = rememberDataFiles(onRead = { confirm = Confirm.Import(it) })
    BackHandler(onBack = onBack)
    PageScaffold(header = { BackHeader(onBack, title = "Settings") }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = GoyoDimens.pageEnd)) {
            val areas = "${count(store.areas.items.size, "area")} · ${store.areas.default.name} is the default"
            SettingsCard("Areas", listOf(Setting("Manage areas", areas, chevron = true, onClick = onAreas)))
            SettingsCard("Appearance", listOf(Setting("Theme", store.theme.label) { close -> ThemeOptions(close) }))
            SettingsCard(
                "Data",
                listOf(
                    Setting("Export JSON", "Saves everything to a file, the trash too", onClick = files.export),
                    Setting("Import JSON", "Replaces what is on this device", onClick = files.import),
                ),
            )
            SettingsCard(
                "Testing",
                listOf(
                    Setting(
                        "Load sample data",
                        "Adds the demo data to what you have",
                        onClick = { confirm = Confirm.LoadSamples },
                    ),
                    Setting(
                        "Delete all data",
                        "Deletes everything on this device",
                        destructive = true,
                        onClick = { confirm = Confirm.ClearAll },
                    ),
                ),
            )
            SettingsCard(
                "About",
                listOf(
                    Setting("Version", version),
                    Setting(
                        "Open source licenses",
                        "Libraries, font and icons",
                        chevron = true,
                        onClick = onLicenses,
                    ),
                ),
            )
        }
    }
    when (val asked = confirm) {
        Confirm.LoadSamples -> ConfirmDialog(
            title = "Load sample data?",
            text = "The demo tasks, memos, appointments and inbox items are added to what you have. " +
                "Nothing is replaced.",
            action = "Load",
            onConfirm = {
                store.addSamples()
                confirm = null
            },
            onDismiss = { confirm = null },
        )

        Confirm.ClearAll -> ConfirmDialog(
            title = "Delete all data?",
            text = "Every task, memo, appointment and inbox item on this device is deleted. This can't be undone.",
            action = "Delete",
            destructive = true,
            onConfirm = {
                store.clearAll()
                confirm = null
            },
            onDismiss = { confirm = null },
        )

        is Confirm.Import -> ConfirmDialog(
            title = "Replace everything?",
            text = "The file has ${GoyoBackup.describe(
                asked.data,
            )}. It replaces what is on this device now, the trash too.",
            action = "Replace",
            destructive = true,
            onConfirm = {
                toaster.show("Imported", store.import(asked.data))
                confirm = null
            },
            onDismiss = { confirm = null },
        )

        null -> Unit
    }
}

@Composable
private fun ThemeOptions(close: () -> Unit) {
    val store = LocalGoyoStore.current
    Column(Modifier.selectableGroup()) {
        ThemeChoice.entries.forEach { choice ->
            GoyoMenuItem(
                choice.label,
                {
                    store.theme = choice
                    close()
                },
                selected = choice == store.theme,
            )
        }
    }
}

private sealed interface Confirm {
    data object LoadSamples : Confirm
    data object ClearAll : Confirm
    data class Import(val data: GoyoData) : Confirm
}

private class DataFiles(val export: () -> Unit, val import: () -> Unit)

/** Export and import through the system's file picker, so no storage permission is needed. Problems show as a toast. */
@Composable
private fun rememberDataFiles(onRead: (GoyoData) -> Unit): DataFiles {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    val create = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(GoyoBackup.MIME_TYPE),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = GoyoBackup.export(store.toData())
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                // "t" cuts off the rest of a longer file that is being replaced.
                runCatching { resolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
            }
            toaster.show(if (saved) "Exported" else "Couldn't save the file")
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                }.getOrNull()?.let(GoyoBackup::read)
            }
            when (read) {
                is GoyoBackup.Import.Ready -> onRead(read.data)
                GoyoBackup.Import.TooNew -> toaster.show("This file is from a newer Goyo. Update the app first")
                GoyoBackup.Import.NotABackup -> toaster.show("This isn't a file exported from this app")
                null -> toaster.show("Couldn't read the file")
            }
        }
    }
    fun launching(launch: () -> Unit): () -> Unit = {
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            toaster.show("There is no app to pick a file with")
        }
    }
    return DataFiles(
        export = launching { create.launch(GoyoBackup.fileName(store.today())) },
        // Files that came through a chat or a download often lose their type, so any file can be picked.
        import = launching { open.launch(arrayOf("*/*")) },
    )
}

private class Setting(
    val title: String,
    val sub: String,
    /** It leads to another page. */
    val chevron: Boolean = false,
    val destructive: Boolean = false,
    val onClick: (() -> Unit)? = null,
    /** The options of a menu a tap opens, instead of [onClick]. */
    val menu: (@Composable (close: () -> Unit) -> Unit)? = null,
)

/** `sec(…)` then `.card` with `.r` rows. */
@Composable
private fun SettingsCard(section: String, rows: List<Setting>) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radiusLg)
    SectionLabel(section)
    Column(Modifier.padding(horizontal = GoyoDimens.gutter).fillMaxWidth().clip(shape).border(1.dp, c.border, shape)) {
        rows.forEachIndexed { i, r ->
            if (i > 0) Hairline()
            SettingRow(r)
        }
    }
}

/** Title over a muted sub line, and on the right a chevron, or a ▾ when a tap opens a menu. */
@Composable
private fun SettingRow(r: Setting) {
    val c = Goyo.colors
    var menuOpen by remember { mutableStateOf(false) }
    val onClick = if (r.menu != null) ({ menuOpen = true }) else r.onClick
    val role = if (r.menu != null) Role.DropdownList else Role.Button
    Box {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = role, onClick = onClick) else Modifier)
                .defaultMinSize(minHeight = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd),
        ) {
            Column(Modifier.weight(1f)) {
                Text(r.title, style = Goyo.type.control, color = if (r.destructive) c.destructive else c.foreground)
                Text(r.sub, style = Goyo.type.rowMeta, color = c.mutedForeground)
            }
            if (r.chevron) GoyoIcon(GoyoIcons.Next, null, size = 18.dp, tint = c.mutedForeground)
            if (r.menu != null) GoyoIcon(GoyoIcons.Expand, null, size = 18.dp, tint = c.mutedForeground)
        }
        if (r.menu != null) GoyoMenu(menuOpen, { menuOpen = false }) { r.menu.invoke { menuOpen = false } }
    }
}
