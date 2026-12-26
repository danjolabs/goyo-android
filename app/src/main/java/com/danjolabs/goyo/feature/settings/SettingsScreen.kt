package com.danjolabs.goyo.feature.settings

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.BuildConfig
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.backup.GoyoBackup
import com.danjolabs.goyo.data.samples.addSamples
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.ConfirmDialog
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings, opened from the drawer's foot: a back screen with no bottom bar.
 * Sections Account, Organise, Appearance, Data and About. Most rows are placeholders in this prototype, drawn faint
 * ([Setting.unavailable]); Data exports to and imports from a file the user picks, and has Load sample data and
 * Clear all data. All but the export ask first. Trash is in the drawer.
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
            val areas = store.areas.items.joinToString(" · ") {
                if (store.areas.isDefault(it)) "${it.name} (default)" else it.name
            }
            SettingsCard("Account", listOf(Setting("Account and devices", NOT_YET)))
            SettingsCard("Organise", listOf(Setting("Areas", areas, onClick = onAreas)))
            SettingsCard("Appearance", listOf(Setting("Theme and language", "System · English · Sunday")))
            SettingsCard(
                "Data",
                listOf(
                    Setting("Sync", NOT_YET),
                    Setting(
                        "Export JSON",
                        "Saves everything to a file, the trash too",
                        chevron = false,
                        onClick = files.export,
                    ),
                    Setting("Import JSON", "Replaces what is on this device", chevron = false, onClick = files.import),
                    Setting("Load sample data", "Adds the demo data to what you have", chevron = false) {
                        confirm = Confirm.LoadSamples
                    },
                    Setting(
                        "Clear all data",
                        "Deletes everything on this device",
                        chevron = false,
                        destructive = true,
                    ) {
                        confirm = Confirm.ClearAll
                    },
                ),
            )
            SettingsCard(
                "About",
                listOf(
                    Setting("Version", version, chevron = false),
                    Setting("Open source licenses", "Libraries, font and icons", onClick = onLicenses),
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
            title = "Clear all data?",
            text = "Every task, memo, appointment and inbox item on this device is deleted. This can't be undone.",
            action = "Clear",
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

/** The sub line of a row that has nothing behind it yet: no made-up status ("2 signed-in devices"). */
private const val NOT_YET = "Not available yet"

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

/** `sec(…)` then `.card` with `.r` rows: title over a muted sub line, chevron on the right. */
@Composable
private fun SettingsCard(section: String, rows: List<Setting>) {
    val c = Goyo.colors
    val shape = RoundedCornerShape(GoyoDimens.radiusLg)
    SectionLabel(section)
    Column(Modifier.padding(horizontal = GoyoDimens.gutter).fillMaxWidth().clip(shape).border(1.dp, c.border, shape)) {
        rows.forEachIndexed { i, r ->
            if (i > 0) Hairline()
            Row(
                Modifier.fillMaxWidth()
                    .then(
                        if (r.onClick != null) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClick = r.onClick,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .defaultMinSize(minHeight = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp)
                    .then(
                        if (r.unavailable) {
                            Modifier.alpha(GoyoDimens.UNAVAILABLE_ALPHA).semantics {
                                disabled()
                            }
                        } else {
                            Modifier
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = Goyo.type.control, color = if (r.destructive) c.destructive else c.foreground)
                    if (r.sub != null) Text(r.sub, style = Goyo.type.rowMeta, color = c.mutedForeground)
                }
                if (r.chevron) GoyoIcon(GoyoIcons.Next, null, size = 18.dp, tint = c.mutedForeground)
            }
        }
    }
}
