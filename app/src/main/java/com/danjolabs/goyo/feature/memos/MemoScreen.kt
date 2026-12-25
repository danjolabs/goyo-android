package com.danjolabs.goyo.feature.memos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.memos.Memo
import com.danjolabs.goyo.feature.memos.components.MemoDescription
import com.danjolabs.goyo.feature.memos.components.MemoFields
import com.danjolabs.goyo.feature.memos.components.rememberCopier
import com.danjolabs.goyo.feature.memos.components.rememberFlash
import com.danjolabs.goyo.feature.memos.logic.MemoFormats
import com.danjolabs.goyo.ui.components.BackHeader
import com.danjolabs.goyo.ui.components.GoyoIconButton
import com.danjolabs.goyo.ui.components.GoyoMenu
import com.danjolabs.goyo.ui.components.GoyoMenuDivider
import com.danjolabs.goyo.ui.components.GoyoMenuItem
import com.danjolabs.goyo.ui.components.LocalToaster
import com.danjolabs.goyo.ui.components.PageScaffold
import com.danjolabs.goyo.ui.components.shareText
import com.danjolabs.goyo.ui.icons.GoyoIcons
import com.danjolabs.goyo.ui.theme.GoyoDimens

/**
 * A memo's page: ← title · Edit · ⋯, the fields on top (each copies its value), then
 * the description. The ⋯ holds Share, Pin or Unpin, and Delete. No section labels, no markdown.
 */
@Composable
internal fun MemoScreen(
    memo: Memo,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    initialCopied: String? = null,
) {
    val store = LocalGoyoStore.current
    val toaster = LocalToaster.current
    val context = LocalContext.current
    val copy = rememberCopier()
    val copiedField = rememberFlash(initialCopied)
    var menu by remember { mutableStateOf(false) }

    PageScaffold(
        header = {
            BackHeader(onBack, title = memo.title, actions = {
                GoyoIconButton(GoyoIcons.Edit, "Edit", onEdit)
                Box {
                    GoyoIconButton(GoyoIcons.More, "More", { menu = true }, selected = menu)
                    GoyoMenu(menu, { menu = false }) {
                        GoyoMenuItem("Share", {
                            menu = false
                            shareText(context, memo.title, MemoFormats.shareText(memo))
                            store.memos.touch(memo.id)
                        }, icon = GoyoIcons.Share)
                        GoyoMenuItem(if (memo.pinned) "Unpin" else "Pin", {
                            menu = false
                            store.memos.togglePin(memo.id)
                        }, icon = GoyoIcons.Pin)
                        GoyoMenuDivider()
                        GoyoMenuItem("Delete", {
                            menu = false
                            deleteWithUndo(memo, toaster, store.memos::delete)
                            onDeleted()
                        }, icon = GoyoIcons.Delete, danger = true)
                    }
                }
            })
        },
    ) {
        Column(
            Modifier.fillMaxWidth().weight(
                1f,
            ).verticalScroll(rememberScrollState()).padding(bottom = GoyoDimens.pageEnd),
        ) {
            MemoFields(memo.fields, copiedField.key) { p ->
                copy(p.label, p.value)
                store.memos.touch(memo.id)
                copiedField.key = p.value
            }
            if (memo.description.isNotEmpty()) {
                if (memo.fields.isNotEmpty()) Spacer(Modifier.height(8.dp))
                MemoDescription(memo.description) { store.memos.toggleCheck(memo.id, it) }
            }
        }
    }
}
