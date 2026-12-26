package com.danjolabs.goyo.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import com.danjolabs.goyo.data.backup.GoyoJson
import com.danjolabs.goyo.ui.theme.Goyo
import com.danjolabs.goyo.ui.theme.GoyoDimens
import kotlinx.serialization.KSerializer

/**
 * A confirm step in the app's dialog style (the appointment dialogs): Cancel, then the action.
 * A [destructive] action is outlined in red, as on web, so it reads as a button and not as red text.
 */
@Composable
fun ConfirmDialog(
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
                action,
                onConfirm,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = if (destructive) ButtonVariant.DangerOutline else ButtonVariant.Primary,
            )
        },
        dismissButton = {
            GoyoButton(
                "Cancel",
                onDismiss,
                Modifier.heightIn(min = GoyoDimens.targetMin),
                variant = ButtonVariant.Ghost,
            )
        },
        containerColor = c.card,
        shape = RoundedCornerShape(GoyoDimens.radiusXl),
    )
}

/** "Discard changes?", for leaving an editor with changes by ← or Back ([onDiscard] leaves without saving). */
@Composable
fun DiscardChangesDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit) = ConfirmDialog(
    title = "Discard changes?",
    text = "Your changes haven't been saved.",
    action = "Discard",
    destructive = true,
    onConfirm = onDiscard,
    onDismiss = onKeepEditing,
)

/** Saves a model value as its JSON, for `rememberSaveable` (a draft that must survive rotation). */
fun <T> jsonSaver(serializer: KSerializer<T>): Saver<T, String> = Saver(
    save = { GoyoJson.format.encodeToString(serializer, it) },
    restore = { GoyoJson.format.decodeFromString(serializer, it) },
)
