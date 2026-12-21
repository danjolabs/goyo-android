package com.danjolabs.goyo.feature.memos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.model.Memo
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.icons.GoyoIcons

/**
 * A memo's page (`04-mobile-memo-page-a`, `-b`): ← title · ⋯, the fields on top (each copies its value), then the
 * description, then Copy all · Unpin · Edit (`memoActions`). The ⋯ holds Delete. No section labels, no markdown.
 */
@Composable
internal fun MemoPage(
    memo: Memo,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    initialCopied: String? = null,
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val copy = rememberCopier()
    val copiedField = rememberFlash(initialCopied)
    val copiedAll = rememberFlash()
    var menu by remember { mutableStateOf(false) }

    PageScaffold(
        header = {
            BackHeader(onBack, title = memo.title, actions = {
                Box {
                    GoyoIconButton(GoyoIcons.More, "More", { menu = true }, selected = menu)
                    GoyoMenu(menu, { menu = false }) {
                        GoyoMenuItem("Delete", {
                            menu = false
                            deleteWithUndo(memo, toaster, store.memos::delete)
                            onDeleted()
                        }, icon = GoyoIcons.Delete, danger = true)
                    }
                }
            })
        },
        toastOffset = 16.dp,
    ) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            MemoFields(memo.fields, copiedField.key) { p ->
                copy(p.label, p.value)
                store.memos.touch(memo.id)
                copiedField.key = p.value
            }
            if (memo.description.isNotEmpty()) {
                if (memo.fields.isNotEmpty()) Spacer(Modifier.height(8.dp))
                MemoDescription(memo.description) { store.memos.toggleCheck(memo.id, it) }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionButton(if (copiedAll.key != null) "Copied" else "Copy all", ButtonVariant.Primary) {
                    copy(memo.title, memo.copyAllText())
                    store.memos.touch(memo.id)
                    copiedAll.key = "all"
                }
                ActionButton(if (memo.pinned) "Unpin" else "Pin", ButtonVariant.Outline) { store.memos.togglePin(memo.id) }
                ActionButton("Edit", ButtonVariant.Outline, onEdit)
            }
        }
    }
}
