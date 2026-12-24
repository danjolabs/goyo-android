package com.danjolabs.goyo.feature.tasks

import com.danjolabs.goyo.feature.tasks.logic.Drop
import com.danjolabs.goyo.feature.tasks.logic.Sequences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SequencesTest {
    // 1 photo, 2 form, 3 pay, 4 visit, 5 pick (the canvas's Renew passport)
    private val flat = listOf(listOf("1"), listOf("2"), listOf("3"), listOf("4"), listOf("5"))
    private val chained = listOf(listOf("1"), listOf("2"), listOf("3", "4", "5"))

    @Test fun thenOnASingleMakesASequence() {
        assertEquals(
            listOf(listOf("1"), listOf("2"), listOf("3", "4"), listOf("5")),
            Sequences.move(flat, "4", "3", Drop.Then),
        )
    }

    @Test fun thenOnTheLastMemberExtendsTheSequence() {
        val two = listOf(listOf("1"), listOf("2"), listOf("3", "4"), listOf("5"))
        assertEquals(listOf(listOf("1"), listOf("2"), listOf("3", "4", "5")), Sequences.move(two, "5", "4", Drop.Then))
    }

    @Test fun thenOnAMiddleMemberInsertsRightAfterIt() {
        assertEquals(listOf(listOf("2"), listOf("3", "1", "4", "5")), Sequences.move(chained, "1", "3", Drop.Then))
    }

    @Test fun draggingAMemberOutRelinksItsNeighbours() {
        val out = Sequences.move(chained, "4", "3", Drop.Above)
        assertEquals(listOf(listOf("1"), listOf("2"), listOf("4"), listOf("3", "5")), out)
        assertTrue(Sequences.leaves(chained, out, "4"))
        assertTrue(("3" to "5") in Sequences.links(out))
    }

    @Test fun aSequenceLeftWithOneMemberDissolves() {
        val two = listOf(listOf("1"), listOf("3", "4"))
        assertEquals(listOf(listOf("4"), listOf("1"), listOf("3")), Sequences.move(two, "4", "1", Drop.Above))
    }

    @Test fun aboveAndBelowNeverEnterASequence() {
        // Above a middle member lands before the whole sequence; below one lands after it.
        assertEquals(
            listOf(listOf("2"), listOf("1"), listOf("3", "4", "5")),
            Sequences.move(chained, "1", "4", Drop.Above),
        )
        assertEquals(
            listOf(listOf("2"), listOf("3", "4", "5"), listOf("1")),
            Sequences.move(chained, "1", "3", Drop.Below),
        )
    }

    @Test fun reorderingSinglesKeepsSequences() {
        val out = Sequences.move(chained, "1", "2", Drop.Below)
        assertEquals(listOf(listOf("2"), listOf("1"), listOf("3", "4", "5")), out)
        assertFalse(Sequences.sequencesChanged(chained, out))
    }

    @Test fun reorderingWithinASequenceChangesIt() {
        val out = Sequences.move(chained, "5", "3", Drop.Then)
        assertEquals(listOf(listOf("1"), listOf("2"), listOf("3", "5", "4")), out)
        assertTrue(Sequences.sequencesChanged(chained, out))
    }

    @Test fun droppingOnItselfOrUnknownIdsIsANoOp() {
        assertEquals(chained, Sequences.move(chained, "3", "3", Drop.Then))
        assertEquals(chained, Sequences.move(chained, "9", "3", Drop.Then))
        assertEquals(chained, Sequences.move(chained, "3", "9", Drop.Above))
    }

    @Test fun beforeOnASingleMakesASequence() {
        assertEquals(
            listOf(listOf("1"), listOf("4", "2"), listOf("3"), listOf("5")),
            Sequences.move(flat, "4", "2", Drop.Before),
        )
    }

    @Test fun beforeOnTheFirstMemberPutsItAtTheHead() {
        assertEquals(listOf(listOf("2"), listOf("1", "3", "4", "5")), Sequences.move(chained, "1", "3", Drop.Before))
    }

    @Test fun thenWithTheHeadOfASequenceBringsTheWholeSequence() {
        // (A, B→C) → A→B→C, and (A, B→C→D) → A→B→C→D.
        assertEquals(
            listOf(listOf("1", "2", "3")),
            Sequences.move(listOf(listOf("1"), listOf("2", "3")), "2", "1", Drop.Then),
        )
        assertEquals(
            listOf(listOf("1", "2", "3", "4")),
            Sequences.move(listOf(listOf("1"), listOf("2", "3", "4")), "2", "1", Drop.Then),
        )
        // Into the middle of another sequence.
        assertEquals(
            listOf(listOf("1", "3", "4", "2")),
            Sequences.move(listOf(listOf("1", "2"), listOf("3", "4")), "3", "1", Drop.Then),
        )
    }

    @Test fun beforeWithTheTailOfASequenceBringsTheWholeSequence() {
        assertEquals(
            listOf(listOf("2", "3", "1")),
            Sequences.move(listOf(listOf("1"), listOf("2", "3")), "3", "1", Drop.Before),
        )
    }

    @Test fun aMiddleMemberMovesAlone() {
        assertEquals(
            listOf(listOf("1", "3"), listOf("2", "4")),
            Sequences.move(listOf(listOf("1", "2", "3"), listOf("4")), "2", "4", Drop.Before),
        )
    }

    @Test fun joiningItsOwnSequenceMovesOnlyTheSubtask() {
        // The head dropped after its own member can't carry the target along.
        assertEquals(listOf(listOf("3", "2", "4")), Sequences.move(listOf(listOf("2", "3", "4")), "2", "3", Drop.Then))
    }

    @Test fun predecessor() {
        assertEquals("3", Sequences.predecessor(chained, "4"))
        assertEquals(null, Sequences.predecessor(chained, "3"))
        assertEquals(null, Sequences.predecessor(chained, "1"))
    }
}
