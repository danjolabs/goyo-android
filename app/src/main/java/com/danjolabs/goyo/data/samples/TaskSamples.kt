package com.danjolabs.goyo.data.samples

import com.danjolabs.goyo.data.areas.Area
import com.danjolabs.goyo.data.areas.AreaStore
import com.danjolabs.goyo.data.tasks.Subtask
import com.danjolabs.goyo.data.tasks.Task
import com.danjolabs.goyo.data.tasks.TaskStore
import com.danjolabs.goyo.lib.Id
import com.danjolabs.goyo.lib.Positions
import com.danjolabs.goyo.lib.sampleId
import com.danjolabs.goyo.ui.theme.AreaColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Sample tasks, dated relative to the store's today. */
internal fun TaskStore.seed() {
    val made = store.moment()
    store.areas.items.addAll(
        listOf(
            Area(sampleId(1), AreaStore.DEFAULT_NAME, AreaStore.DEFAULT_COLOR, made, "1"),
            Area(sampleId(2), "Work", AreaColor.Gray, made, "2"),
            Area(sampleId(3), "Family", AreaColor.Brown, made, "3"),
        ),
    )
    val now = store.now()
    val today = store.today()
    var sub = 5000L
    fun s(title: String, done: Boolean = false, minutes: Int? = null) =
        Subtask(sampleId(sub++), title, made, doneAt = made.takeIf { done }, durationMinutes = minutes)

    /** Single subtasks; the first [done] are complete. */
    fun steps(done: Int, vararg titles: String) = titles.mapIndexed { i, t -> listOf(s(t, i < done)) }
    fun at(day: LocalDate, h: Int, m: Int): ZonedDateTime = store.moment(day.atTime(h, m))
    val created = { days: Long -> store.moment(now.minusDays(days)) }
    val personal = sampleId(1)
    val work = sampleId(2)
    val family = sampleId(3)
    val positions = Positions.sequence(100).iterator()
    fun t(
        id: Int,
        title: String,
        area: Id,
        deadline: LocalDate? = null,
        tree: List<List<Subtask>> = emptyList(),
        completedAt: ZonedDateTime? = null,
        archivedAt: ZonedDateTime? = null,
        createdDaysAgo: Long = 10,
        dueTime: LocalTime? = null,
        note: String = "",
    ) = Task(
        sampleId(id),
        title,
        note = note,
        areaId = area,
        deadline = deadline,
        dueTime = dueTime,
        completedAt = completedAt,
        archivedAt = archivedAt,
        deadlineZone = deadline?.let { store.clock.zone.id },
        createdAt = created(createdDaysAgo),
        position = positions.next(),
    ).withTree(tree)

    items.addAll(
        listOf(
            // Open
            t(101, "Fix the bike's back brake", personal, createdDaysAgo = 12),
            t(
                102,
                "Set up the new NAS",
                personal,
                createdDaysAgo = 9,
                tree = steps(
                    1,
                    "Unbox and mount the drives",
                    "Install the OS",
                    "Create the shares",
                    "Move the photo backup",
                    "Set up remote access",
                    "Schedule a nightly check",
                ),
            ),
            t(
                103,
                "Plan Minji's birthday",
                family,
                createdDaysAgo = 6,
                tree = steps(0, "Pick a date", "Book the restaurant", "Order the cake", "Invite friends"),
            ),
            t(
                104,
                "Clean up the shared drive",
                work,
                createdDaysAgo = 20,
                tree = steps(2, "Archive 2024 projects", "Delete duplicates", "Fix folder names"),
            ),
            t(105, "Reorganise the photo library", personal, createdDaysAgo = 2),
            // Due: overdue
            t(111, "Return the library books", personal, deadline = today.minusDays(3), createdDaysAgo = 21),
            t(
                112,
                "Submit the expense report",
                work,
                deadline = today.minusDays(1),
                createdDaysAgo = 8,
                tree = steps(1, "Collect the receipts", "Fill in the form"),
            ),
            // Due: today, tomorrow, later
            t(113, "Send invoice to Acme", work, deadline = today, dueTime = LocalTime.of(17, 0), createdDaysAgo = 4),
            t(
                114,
                "Quarterly report draft",
                work,
                deadline = today,
                createdDaysAgo = 15,
                tree = steps(1, "Pull the numbers", "Write the summary", "Make the charts", "Send for review"),
            ),
            t(115, "Book the car service", personal, deadline = today.plusDays(1), createdDaysAgo = 30),
            t(
                116,
                "Renew passport",
                personal,
                deadline = today.plusDays(8),
                createdDaysAgo = 10,
                note = "The old one runs out in March.\nBring the old one along to the visit.",
                tree = listOf(
                    listOf(s("Take a passport photo", true)),
                    listOf(s("Fill in the online form", true)),
                    listOf(
                        s("Pay the fee", minutes = 10),
                        s("Book a visit at the district office", minutes = 15),
                        s("Pick up the passport", minutes = 30),
                    ),
                ),
            ),
            t(
                117,
                "Write the onboarding guide",
                work,
                deadline = today.plusDays(15),
                createdDaysAgo = 14,
                tree = listOf(
                    listOf(s("Collect questions from new hires", true)),
                    listOf(s("Outline the sections", true)),
                    listOf(s("Draft the setup chapter"), s("Draft the tools chapter"), s("Review with Jisoo")),
                    listOf(s("Take screenshots")),
                    listOf(s("Publish to the wiki")),
                ),
            ),
            // Tomorrow on Today: one at a time, one any time that day.
            t(
                118,
                "Call the bank",
                personal,
                deadline = today.plusDays(1),
                dueTime = LocalTime.of(11, 0),
                createdDaysAgo = 5,
            ),
            t(119, "Pick up dry cleaning", family, deadline = today.plusDays(1), createdDaysAgo = 2),
            // Done. Buy bus card was due today, so Today shows it struck through.
            t(121, "Buy bus card", personal, deadline = today, completedAt = at(today, 10, 42), createdDaysAgo = 3),
            t(
                122,
                "Pay the electricity bill",
                personal,
                deadline = today.minusDays(1),
                completedAt = at(today.minusDays(1), 21, 5),
                createdDaysAgo = 7,
            ),
            t(
                123,
                "Prepare the sprint demo",
                work,
                deadline = today.minusDays(1),
                completedAt = at(today.minusDays(1), 16, 30),
                createdDaysAgo = 9,
                tree = steps(4, "Pick the stories", "Record the clips", "Write the script", "Dry run"),
            ),
            t(124, "Send the wedding RSVP", family, completedAt = at(today.minusDays(3), 9, 12), createdDaysAgo = 25),
            // Archived. Kitchen renovation quotes keeps a past deadline, so Restore brings it back overdue.
            t(
                131,
                "Kitchen renovation quotes",
                family,
                deadline = today.minusDays(5),
                archivedAt = at(today.minusDays(12), 20, 0),
                createdDaysAgo = 40,
                tree = steps(
                    1,
                    "List what to change",
                    "Ask three companies",
                    "Compare the quotes",
                    "Check the budget",
                    "Decide",
                ),
            ),
            t(
                132,
                "Redesign the portfolio site",
                work,
                archivedAt = at(today.minusDays(30), 18, 0),
                createdDaysAgo = 60,
                tree = steps(
                    2,
                    "Collect references",
                    "Pick a template",
                    "Write the about page",
                    "Update the case studies",
                    "Take new photos",
                    "Set up the domain",
                    "Launch",
                ),
            ),
            t(
                133,
                "Learn Japanese",
                personal,
                archivedAt = at(today.minusDays(52), 9, 0),
                createdDaysAgo = 120,
                tree = steps(4, *Array(20) { "Lesson ${it + 1}" }),
            ),
        ),
    )
}
