package com.ozkancakir.plandeck.domain

data class Participant(val id: String, val name: String, val isOnline: Boolean, val hasVoted: Boolean)

data class Story(val id: String, val title: String, val estimate: EstimateCard? = null)

enum class RoundPhase { Voting, Revealed }

/**
 * One vote on one story.
 *
 * @property deadline end of the countdown in this device's epoch milliseconds, or null if no timer is running.
 * @property ownVote the card chosen on this device.
 * @property votes everyone's cards by participant id. Always empty while [phase] is [RoundPhase.Voting].
 */
data class Round(
    val storyId: String,
    val phase: RoundPhase = RoundPhase.Voting,
    val deadline: Long? = null,
    val ownVote: EstimateCard? = null,
    val votes: Map<String, EstimateCard> = emptyMap()
)

/**
 * A room as seen by the participant [selfId].
 *
 * @property isConnected false while this device has lost the connection and shows the last known state.
 */
data class Room(
    val code: String,
    val title: String,
    val hostId: String,
    val selfId: String,
    val participants: List<Participant>,
    val stories: List<Story>,
    val round: Round,
    val isConnected: Boolean = true
) {
    val isHost: Boolean get() = hostId == selfId
    val host: Participant? get() = participants.find { it.id == hostId }
    val currentStory: Story? get() = stories.find { it.id == round.storyId }
    val currentStoryNumber: Int get() = stories.indexOfFirst { it.id == round.storyId } + 1
    val voteCount: Int get() = participants.count { it.hasVoted }

    /**
     * People who lost their connection must not hold up the round. A lone voter does not count as everyone, because the
     * team is probably still joining.
     */
    val everyoneVoted: Boolean
        get() = participants.filter { it.isOnline }.let { online -> online.size > 1 && online.all { it.hasVoted } }

    /** The host is gone, so nobody can move the session forward until someone takes over. */
    val needsNewHost: Boolean get() = !isHost && host?.isOnline != true

    /** The story to estimate after the current one: the next open story, wrapping around to skipped ones. */
    val nextStory: Story?
        get() {
            val current = stories.indexOfFirst { it.id == round.storyId }
            return (stories.drop(current + 1) + stories.take(current.coerceAtLeast(0))).find { it.estimate == null }
        }
}
