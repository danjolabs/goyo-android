package com.danjolabs.goyo.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.SectionLabel
import com.danjolabs.goyo.ui.icons.Lucide
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * Settings (`12-mobile-drawer-and-search-c`), opened from the drawer's foot: a back screen with no bottom bar.
 * Sections Account, Organise, Appearance, Data and About. The rows are placeholders in this prototype.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val store = LocalGoyoStore.current
    BackHandler(onBack = onBack)
    PageScaffold(header = { BackHeader(onBack, title = "Settings") }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            val personas = store.tasks.personas.joinToString(" · ") { if (it.isDefault) "${it.name} (default)" else it.name }
            SettingsCard("Account", listOf(Setting("Account and devices", "2 signed-in devices")))
            SettingsCard("Organise", listOf(Setting("Personas", personas)))
            SettingsCard("Appearance", listOf(Setting("Theme and language", "System · English · Monday")))
            SettingsCard(
                "Data",
                listOf(
                    Setting("Sync", store.syncToReview.let { if (it > 0) "$it changes to review" else "Up to date" }),
                    Setting("Export JSON"),
                ),
            )
            SettingsCard("About", listOf(Setting("Version", "0.1.0 · API v1", chevron = false)))
        }
    }
}

private data class Setting(val title: String, val sub: String? = null, val chevron: Boolean = true)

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
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = Goyo.type.control, color = c.foreground)
                    if (r.sub != null) Text(r.sub, style = Goyo.type.rowMeta, color = c.mutedForeground)
                }
                if (r.chevron) GoyoIcon(Lucide.ChevronRight, null, size = 18.dp, tint = c.mutedForeground)
            }
        }
    }
}
