package com.ozkancakir.plandeck.domain

data class VoteCount(val card: EstimateCard, val count: Int)

/** Something the team should talk about before agreeing on a number, most important first. */
enum class Signal { TooBig, Unclear, WideSpread, BreakRequested }

/**
 * The outcome of a revealed round.
 *
 * @property distribution cards that received votes, in deck order.
 * @property leaders the most frequent number, or several in deck order if they are tied. Empty if nobody voted with a
 * number.
 */
data class RoundResult(val distribution: List<VoteCount>, val leaders: List<EstimateCard>, val signals: List<Signal>) {
    val totalVotes: Int = distribution.sumOf { it.count }

    /** A tie goes to the higher number: underestimating is the more expensive mistake. */
    val suggestion: EstimateCard? = leaders.lastOrNull()

    /** At least two people voted, and everyone chose the same number. */
    val isConsensus: Boolean = distribution.size == 1 && totalVotes > 1 && suggestion != null

    /** Someone could not estimate the story, so accepting the suggestion unseen would be wrong. */
    val needsDiscussion: Boolean = Signal.TooBig in signals || Signal.Unclear in signals

    companion object {
        /** Votes this many deck positions apart count as a wide spread, for example 3 and 13. */
        private const val WIDE_SPREAD_STEPS = 3

        fun of(votes: Collection<EstimateCard>): RoundResult {
            val counts = votes.groupingBy { it }.eachCount()
            val distribution = counts.map { (card, count) -> VoteCount(card, count) }.sortedBy { it.card }
            val numbers = distribution.filter { it.card.isNumeric }

            val highestCount = numbers.maxOfOrNull { it.count }
            val leaders = numbers.filter { it.count == highestCount }.map { it.card }

            val signals = buildList {
                if (EstimateCard.Infinity in counts) add(Signal.TooBig)
                if (EstimateCard.Question in counts) add(Signal.Unclear)
                if (numbers.isNotEmpty() &&
                    numbers.last().card.ordinal - numbers.first().card.ordinal >= WIDE_SPREAD_STEPS
                ) {
                    add(Signal.WideSpread)
                }
                if (EstimateCard.Coffee in counts) add(Signal.BreakRequested)
            }
            return RoundResult(distribution, leaders, signals)
        }
    }
}
