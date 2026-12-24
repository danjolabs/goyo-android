package com.danjolabs.goyo.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinksTest {
    private val links = listOf(
        DeepLink(Destination.Inbox),
        DeepLink(Destination.Inbox, OpenRequest.NewInboxItem),
        DeepLink(Destination.Inbox, OpenRequest.InboxItem("0193a1b2-0000-7000-8000-000000000001")),
        DeepLink(Destination.Tasks),
        DeepLink(Destination.Tasks, OpenRequest.Task("t1")),
        DeepLink(Destination.Tasks, OpenRequest.ArchivedTasks),
        DeepLink(Destination.Today),
        DeepLink(Destination.Appointments),
        DeepLink(Destination.Appointments, OpenRequest.AppointmentGroup("g1")),
        DeepLink(Destination.Memos),
        DeepLink(Destination.Memos, OpenRequest.Memo("m1")),
    )

    @Test fun everyLinkRoundTrips() {
        links.forEach { assertEquals(it, DeepLinks.parse(DeepLinks.uri(it))) }
    }

    @Test fun uris() {
        assertEquals("goyo://inbox/new", DeepLinks.uri(DeepLink(Destination.Inbox, OpenRequest.NewInboxItem)))
        assertEquals(
            "goyo://appointments/group/g1",
            DeepLinks.uri(DeepLink(Destination.Appointments, OpenRequest.AppointmentGroup("g1"))),
        )
        assertEquals("goyo://today", DeepLinks.uri(DeepLink(Destination.Today)))
    }

    @Test fun othersAreNotLinks() {
        listOf(
            "https://inbox/new",
            "goyo://",
            "goyo://nowhere",
            "goyo://memos/a/b",
            "goyo://appointments/g1",
            "goyo://today/x",
        )
            .forEach { assertNull(it, DeepLinks.parse(it)) }
    }
}
