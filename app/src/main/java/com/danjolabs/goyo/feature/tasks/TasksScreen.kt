package com.danjolabs.goyo.feature.tasks

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danjolabs.goyo.data.LocalGoyoStore
import com.danjolabs.goyo.data.TaskState
import com.danjolabs.goyo.ui.components.Destination
import com.danjolabs.goyo.ui.components.DestinationScaffold
import com.danjolabs.goyo.ui.components.GoyoTabs
import com.danjolabs.goyo.ui.components.HGap
import com.danjolabs.goyo.ui.components.Hairline
import com.danjolabs.goyo.ui.components.PageHeader
import com.danjolabs.goyo.ui.components.PersonaDot
import com.danjolabs.goyo.ui.theme.Goyo

private val TABS = listOf("No deadline", "Due", "Done", "Shelved")

/** Tasks (canvas `03-mobile-*`). Starter from prototype/main; the tasks branch builds the real screen. */
@Composable
fun TasksScreen() {
    val store = LocalGoyoStore.current
    // Android opens Tasks on No deadline (design README Q13).
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val today = store.today()
    val shown = store.tasks.items.filter {
        when (tab) {
            0 -> it.state(today) == TaskState.Open
            1 -> it.state(today) == TaskState.Due || it.state(today) == TaskState.Backlog
            2 -> it.state(today) == TaskState.Done
            else -> it.state(today) == TaskState.Archive
        }
    }
    DestinationScaffold(
        destination = Destination.Tasks,
        inboxCount = store.inbox.count,
        header = { PageHeader("Tasks") },
    ) {
        GoyoTabs(TABS, tab, { tab = it })
        LazyColumn {
            items(shown, key = { it.id }) { task ->
                val persona = store.tasks.persona(task.personaId)
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (persona != null) PersonaDot(persona.color)
                    HGap(8.dp)
                    Text(task.title, style = Goyo.type.rowTitle)
                }
                Hairline()
            }
        }
    }
}
