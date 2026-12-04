package com.danjolabs.goyo.feature.placeholder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoIcon
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.theme.Goyo

/** Placeholder for a destination not built yet; Today and Appointments are being built on their own branches. */
@Composable
fun PlaceholderScreen(destination: Destination) {
    val store = LocalGoyoStore.current
    DestinationScaffold(
        destination = destination,
        inboxCount = store.inbox.count,
        header = { PageHeader(destination.label) },
    ) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GoyoIcon(destination.icon, null, tint = Goyo.colors.mutedForeground)
            Text(
                "${destination.label} isn't designed yet.",
                style = Goyo.type.label,
                color = Goyo.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
}
