package com.ozkancakir.plandeck.domain

import com.ozkancakir.plandeck.domain.EstimateCard.Coffee
import com.ozkancakir.plandeck.domain.EstimateCard.Eight
import com.ozkancakir.plandeck.domain.EstimateCard.Five
import com.ozkancakir.plandeck.domain.EstimateCard.Infinity
import com.ozkancakir.plandeck.domain.EstimateCard.Question
import com.ozkancakir.plandeck.domain.EstimateCard.Thirteen
import com.ozkancakir.plandeck.domain.EstimateCard.Three
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundResultTest {
    @Test
    fun `most frequent number wins over the highest number`() {
        // Version 1 showed 13 here.
        assertEquals(Three, RoundResult.of(listOf(Three, Three, Three, Thirteen)).suggestion)
    }

    @Test
    fun `tie goes to the higher number`() {
        val result = RoundResult.of(listOf(Five, Three, Five, Three))
        assertEquals(Five, result.suggestion)
        assertEquals(listOf(Three, Five), result.leaders)
    }

    @Test
    fun `tie between two and thirteen is numeric and not alphabetic`() {
        assertEquals(Thirteen, RoundResult.of(listOf(EstimateCard.Two, Thirteen)).suggestion)
    }

    @Test
    fun `round without votes has no suggestion`() {
        // Version 1 crashed here.
        val result = RoundResult.of(emptyList())

        assertNull(result.suggestion)
        assertEquals(0, result.totalVotes)
        assertFalse(result.isConsensus)
        assertTrue(result.signals.isEmpty())
    }

    @Test
    fun `distribution is counted and in deck order`() {
        val result = RoundResult.of(listOf(Coffee, Eight, Three, Eight))

        assertEquals(listOf(VoteCount(Three, 1), VoteCount(Eight, 2), VoteCount(Coffee, 1)), result.distribution)
        assertEquals(4, result.totalVotes)
    }

    @Test
    fun `consensus needs at least two equal numeric votes`() {
        assertTrue(RoundResult.of(listOf(Five, Five)).isConsensus)
        assertFalse(RoundResult.of(listOf(Five)).isConsensus)
        assertFalse(RoundResult.of(listOf(Five, Eight)).isConsensus)
        assertFalse(RoundResult.of(listOf(Coffee, Coffee)).isConsensus)
    }

    @Test
    fun `a single infinity or question mark asks for discussion but keeps the suggestion`() {
        val tooBig = RoundResult.of(listOf(Five, Five, Infinity))
        assertTrue(tooBig.needsDiscussion)
        assertEquals(Five, tooBig.suggestion)

        assertTrue(RoundResult.of(listOf(Five, Question)).needsDiscussion)
        assertFalse(RoundResult.of(listOf(Five, Coffee)).needsDiscussion)
    }

    @Test
    fun `signals are ordered by importance`() {
        val result = RoundResult.of(listOf(Coffee, Question, Three, Thirteen, Infinity))

        assertEquals(
            listOf(Signal.TooBig, Signal.Unclear, Signal.WideSpread, Signal.BreakRequested),
            result.signals
        )
    }

    @Test
    fun `spread is wide from three deck positions on`() {
        assertTrue(Signal.WideSpread in RoundResult.of(listOf(Three, Thirteen)).signals)
        assertFalse(Signal.WideSpread in RoundResult.of(listOf(Three, Eight)).signals)
    }
}
