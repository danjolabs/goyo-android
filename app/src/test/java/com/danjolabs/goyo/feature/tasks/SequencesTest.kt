package com.danjolabs.goyo.feature.tasks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SequencesTest {
    // 1 photo, 2 form, 3 pay, 4 visit, 5 pick (the canvas's Renew passport)
    private val flat = listOf(listOf(1L), listOf(2L), listOf(3L), listOf(4L), listOf(5L))
    private val chained = listOf(listOf(1L), listOf(2L), listOf(3L, 4L, 5L))

    @Test fun thenOnASingleMakesASequence() {
        assertEquals(listOf(listOf(1L), listOf(2L), listOf(3L, 4L), listOf(5L)), Sequences.move(flat, 4, 3, Drop.Then))
    }

    @Test fun thenOnTheLastMemberExtendsTheSequence() {
        val two = listOf(listOf(1L), listOf(2L), listOf(3L, 4L), listOf(5L))
        assertEquals(listOf(listOf(1L), listOf(2L), listOf(3L, 4L, 5L)), Sequences.move(two, 5, 4, Drop.Then))
    }

    @Test fun thenOnAMiddleMemberInsertsRightAfterIt() {
        assertEquals(listOf(listOf(2L), listOf(3L, 1L, 4L, 5L)), Sequences.move(chained, 1, 3, Drop.Then))
    }

    @Test fun draggingAMemberOutRelinksItsNeighbours() {
        val out = Sequences.move(chained, 4, 3, Drop.Above)
        assertEquals(listOf(listOf(1L), listOf(2L), listOf(4L), listOf(3L, 5L)), out)
        assertTrue(Sequences.leaves(chained, out, 4))
        assertTrue((3L to 5L) in Sequences.links(out))
    }

    @Test fun aSequenceLeftWithOneMemberDissolves() {
        val two = listOf(listOf(1L), listOf(3L, 4L))
        assertEquals(listOf(listOf(4L), listOf(1L), listOf(3L)), Sequences.move(two, 4, 1, Drop.Above))
    }

    @Test fun aboveAndBelowNeverEnterASequence() {
        // Above a middle member lands before the whole sequence; below one lands after it.
        assertEquals(listOf(listOf(2L), listOf(1L), listOf(3L, 4L, 5L)), Sequences.move(chained, 1, 4, Drop.Above))
        assertEquals(listOf(listOf(2L), listOf(3L, 4L, 5L), listOf(1L)), Sequences.move(chained, 1, 3, Drop.Below))
    }

    @Test fun reorderingSinglesKeepsSequences() {
        val out = Sequences.move(chained, 1, 2, Drop.Below)
        assertEquals(listOf(listOf(2L), listOf(1L), listOf(3L, 4L, 5L)), out)
        assertFalse(Sequences.sequencesChanged(chained, out))
    }

    @Test fun reorderingWithinASequenceChangesIt() {
        val out = Sequences.move(chained, 5, 3, Drop.Then)
        assertEquals(listOf(listOf(1L), listOf(2L), listOf(3L, 5L, 4L)), out)
        assertTrue(Sequences.sequencesChanged(chained, out))
    }

    @Test fun droppingOnItselfOrUnknownIdsIsANoOp() {
        assertEquals(chained, Sequences.move(chained, 3, 3, Drop.Then))
        assertEquals(chained, Sequences.move(chained, 9, 3, Drop.Then))
        assertEquals(chained, Sequences.move(chained, 3, 9, Drop.Above))
    }

    @Test fun beforeOnASingleMakesASequence() {
        assertEquals(listOf(listOf(1L), listOf(4L, 2L), listOf(3L), listOf(5L)), Sequences.move(flat, 4, 2, Drop.Before))
    }

    @Test fun beforeOnTheFirstMemberPutsItAtTheHead() {
        assertEquals(listOf(listOf(2L), listOf(1L, 3L, 4L, 5L)), Sequences.move(chained, 1, 3, Drop.Before))
    }

    @Test fun thenWithTheHeadOfASequenceBringsTheWholeSequence() {
        // (A, B→C) → A→B→C, and (A, B→C→D) → A→B→C→D.
        assertEquals(listOf(listOf(1L, 2L, 3L)), Sequences.move(listOf(listOf(1L), listOf(2L, 3L)), 2, 1, Drop.Then))
        assertEquals(listOf(listOf(1L, 2L, 3L, 4L)), Sequences.move(listOf(listOf(1L), listOf(2L, 3L, 4L)), 2, 1, Drop.Then))
        // Into the middle of another sequence.
        assertEquals(
            listOf(listOf(1L, 3L, 4L, 2L)),
            Sequences.move(listOf(listOf(1L, 2L), listOf(3L, 4L)), 3, 1, Drop.Then),
        )
    }

    @Test fun beforeWithTheTailOfASequenceBringsTheWholeSequence() {
        assertEquals(listOf(listOf(2L, 3L, 1L)), Sequences.move(listOf(listOf(1L), listOf(2L, 3L)), 3, 1, Drop.Before))
    }

    @Test fun aMiddleMemberMovesAlone() {
        assertEquals(
            listOf(listOf(1L, 3L), listOf(2L, 4L)),
            Sequences.move(listOf(listOf(1L, 2L, 3L), listOf(4L)), 2, 4, Drop.Before),
        )
    }

    @Test fun joiningItsOwnSequenceMovesOnlyTheSubtask() {
        // The head dropped after its own member can't carry the target along.
        assertEquals(listOf(listOf(3L, 2L, 4L)), Sequences.move(listOf(listOf(2L, 3L, 4L)), 2, 3, Drop.Then))
    }

    @Test fun predecessor() {
        assertEquals(3L, Sequences.predecessor(chained, 4))
        assertEquals(null, Sequences.predecessor(chained, 3))
        assertEquals(null, Sequences.predecessor(chained, 1))
    }
}
