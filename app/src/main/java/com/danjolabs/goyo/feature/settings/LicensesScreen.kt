package com.danjolabs.goyo.feature.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.R
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

enum class License(val label: String, @param:RawRes val text: Int) {
    Apache("Apache License 2.0", R.raw.license_apache_2),
    Protobuf("BSD 3-Clause License", R.raw.license_protobuf),
    Pretendard("SIL Open Font License 1.1", R.raw.license_pretendard),
}

/** Something the app ships from others. [groups] are the Maven groups it covers, those under them too. */
enum class Notice(val title: String, val by: String, val license: License, vararg val groups: String) {
    AndroidX("AndroidX and Jetpack Compose", "The Android Open Source Project", License.Apache, "androidx"),
    Guava("Guava", "Google", License.Apache, "com.google.guava"),
    JetBrainsAnnotations("JetBrains Java Annotations", "JetBrains", License.Apache, "org.jetbrains"),
    JSpecify("JSpecify", "The JSpecify Authors", License.Apache, "org.jspecify"),
    Kotlin("Kotlin", "JetBrains and Kotlin contributors", License.Apache, "org.jetbrains.kotlin"),
    Kotlinx(
        "Kotlin coroutines and serialization",
        "JetBrains and Kotlin contributors",
        License.Apache,
        "org.jetbrains.kotlinx",
    ),
    MaterialSymbols("Material Symbols", "Google", License.Apache),
    Okio("Okio", "Square", License.Apache, "com.squareup.okio"),
    Pretendard("Pretendard", "Kil Hyung-jin", License.Pretendard),

    /** Packed into AndroidX's DataStore and Glance, so it has no group of its own. */
    Protobuf("Protocol Buffers", "Google", License.Protobuf),
}

/** Settings → Open source licenses: a list of [Notice]s, each opening the text of its license. */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<Notice?>(null) }
    val scroll = rememberScrollState()
    val back = { if (open == null) onBack() else open = null }
    BackHandler(onBack = back)
    val notice = open
    if (notice != null) {
        LicenseText(notice, back)
        return
    }
    PageScaffold(header = { BackHeader(back, title = "Open source licenses") }) {
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(bottom = GoyoDimens.pageEnd)) {
            Notice.entries.forEach { NoticeRow(it, onClick = { open = it }) }
        }
    }
}

@Composable
private fun NoticeRow(notice: Notice, onClick: () -> Unit) {
    val c = Goyo.colors
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 56.dp).padding(horizontal = GoyoDimens.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GoyoDimens.spaceMd),
    ) {
        Column(Modifier.weight(1f)) {
            Text(notice.title, style = Goyo.type.control, color = c.foreground)
            Text("${notice.by} · ${notice.license.label}", style = Goyo.type.rowMeta, color = c.mutedForeground)
        }
        GoyoIcon(GoyoIcons.Next, null, size = 18.dp, tint = c.mutedForeground)
    }
    Hairline()
}

@Composable
private fun LicenseText(notice: Notice, onBack: () -> Unit) {
    val resources = LocalResources.current
    val text = remember(notice) {
        resources.openRawResource(notice.license.text).use { it.readBytes().decodeToString() }.trim()
    }
    PageScaffold(header = { BackHeader(onBack, title = notice.title) }) {
        SelectionContainer(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(
                text,
                Modifier.padding(horizontal = GoyoDimens.pageGutter).padding(top = 4.dp, bottom = GoyoDimens.pageEnd),
                style = Goyo.type.rowMeta,
                color = Goyo.colors.mutedForeground,
            )
        }
    }
}
