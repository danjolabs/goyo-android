package com.danjolabs.goyo.feature.appointments.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.appointments.AppointmentCategory
import com.danjolabs.goyo.data.appointments.AppointmentGroup
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.TITLE_MAX_LENGTH
import com.danjolabs.goyo.ui.components.ButtonVariant
import com.danjolabs.goyo.ui.components.GoyoChip
import com.danjolabs.goyo.ui.components.GoyoTextField
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens

/** Edit group (⋯): its title and its category, or none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditGroupDialog(group: AppointmentGroup, onSave: (String, Id?) -> Unit, onDismiss: () -> Unit) {
    val store = LocalGoyoStore.current
    var title by rememberSaveable(group.id) { mutableStateOf(group.title) }
    var categoryId by rememberSaveable(group.id) { mutableStateOf(group.categoryId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit group", style = Goyo.type.backTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GoyoTextField(title, {
                    title = it
                }, Modifier.fillMaxWidth(), placeholder = "Title", maxLength = TITLE_MAX_LENGTH)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    store.appointments.categories.forEach { cat ->
                        GoyoChip(cat.name, cat.id == categoryId, {
                            categoryId = cat.id
                        }, leading = { CategoryDot(areaColor(store, cat)) })
                    }
                    GoyoChip(NO_CATEGORY_NAME, categoryId == null, {
                        categoryId = null
                    }, leading = { CategoryDot(areaColor(store, null)) })
                }
            }
        },
        confirmButton = {
            DialogButton("Save", ButtonVariant.Primary, enabled = title.isNotBlank()) {
                onSave(title.trim(), categoryId)
            }
        },
        dismissButton = { DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss) },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

/** Rename category (the category's menu): its name, Save once it isn't blank. */
@Composable
internal fun RenameCategoryDialog(category: AppointmentCategory, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(category.id) { mutableStateOf(category.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename category", style = Goyo.type.backTitle) },
        text = {
            GoyoTextField(name, {
                name = it
            }, Modifier.fillMaxWidth(), placeholder = "Name", maxLength = TITLE_MAX_LENGTH)
        },
        confirmButton = {
            DialogButton("Save", ButtonVariant.Primary, enabled = name.isNotBlank()) { onSave(name.trim()) }
        },
        dismissButton = { DialogButton("Cancel", ButtonVariant.Ghost, onClick = onDismiss) },
        containerColor = Goyo.colors.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}
