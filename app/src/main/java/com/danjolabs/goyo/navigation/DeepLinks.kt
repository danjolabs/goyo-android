package com.danjolabs.goyo.navigation

import com.danjolabs.goyo.lib.Id

/** Where a link into the app goes: a destination, and what to open there. */
data class DeepLink(val destination: Destination, val request: OpenRequest? = null)

/**
 * `goyo://` links into the app:
 * `goyo://inbox`, `goyo://inbox/new`, `goyo://inbox/<id>`, `goyo://tasks[/<id>]`,
 * `goyo://appointments[/group/<id>]`, `goyo://memos[/<id>]`.
 */
object DeepLinks {
    const val SCHEME = "goyo"

    fun uri(link: DeepLink): String {
        val path = when (val r = link.request) {
            null -> null
            OpenRequest.NewInboxItem -> "new"
            is OpenRequest.InboxItem -> r.id
            is OpenRequest.Task -> r.id
            is OpenRequest.Memo -> r.id
            is OpenRequest.AppointmentGroup -> "group/${r.id}"
            OpenRequest.ArchivedTasks -> "archived"
        }
        return "$SCHEME://${host(link.destination)}" + (path?.let { "/$it" } ?: "")
    }

    /** The link [uri] names; null when it isn't one of ours. */
    fun parse(uri: String): DeepLink? {
        val rest = uri.removePrefix("$SCHEME://").takeIf { it != uri } ?: return null
        val parts = rest.split('/').filter { it.isNotEmpty() }
        val destination = Destination.entries.firstOrNull { host(it) == parts.firstOrNull() } ?: return null
        val tail = parts.drop(1)
        if (tail.isEmpty()) return DeepLink(destination)
        val request: OpenRequest = when (destination) {
            Destination.Inbox -> if (tail == listOf(
                    "new",
                )
            ) {
                OpenRequest.NewInboxItem
            } else {
                single(tail, OpenRequest::InboxItem)
            }

            Destination.Tasks -> if (tail == listOf(
                    "archived",
                )
            ) {
                OpenRequest.ArchivedTasks
            } else {
                single(tail, OpenRequest::Task)
            }

            Destination.Memos -> single(tail, OpenRequest::Memo)

            Destination.Appointments ->
                if (tail.size == 2 && tail[0] == "group") OpenRequest.AppointmentGroup(tail[1]) else null

            Destination.Today -> null
        } ?: return null
        return DeepLink(destination, request)
    }

    private fun single(tail: List<String>, request: (Id) -> OpenRequest): OpenRequest? =
        tail.singleOrNull()?.let(request)

    private fun host(d: Destination): String = when (d) {
        Destination.Inbox -> "inbox"
        Destination.Tasks -> "tasks"
        Destination.Today -> "today"
        Destination.Appointments -> "appointments"
        Destination.Memos -> "memos"
    }
}
