package com.ozkancakir.plandeck.testing

import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.JoinRequest
import com.ozkancakir.plandeck.domain.NewRoom
import com.ozkancakir.plandeck.domain.Participant
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.Round
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.Story
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** One room without a server. The test plays the teammates, the app under test is the user [SELF]. */
class InMemoryRooms(private val now: () -> Long) : RoomRepository {
    private data class State(val room: Room, val votes: Map<String, EstimateCard> = emptyMap())

    private val state = MutableStateFlow<State?>(null)
    val room: Room? get() = state.value?.visible()

    /** Votes stay on the "server" until the reveal, like in the real rooms. */
    private fun State.visible(): Room = room.copy(
        participants = room.participants.map { it.copy(hasVoted = it.id in votes) },
        round = room.round.copy(
            ownVote = votes[SELF],
            votes = if (room.round.phase == RoundPhase.Revealed) votes else emptyMap()
        )
    )

    private fun change(block: (State) -> State) = state.update {
        block(it ?: throw RoomException(RoomFailure.NotAllowed))
    }

    private fun person(name: String) = Participant(name, name, isOnline = true, hasVoted = false)

    /** Opens a room that a teammate leads. */
    fun openAs(host: String, vararg titles: String) {
        val stories = titles.mapIndexed { index, title -> Story("s$index", title) }
        state.value = State(Room(CODE, "Checkout", host, SELF, listOf(person(host)), stories, Round("s0")))
    }

    fun arrive(name: String) = change {
        it.copy(room = it.room.copy(participants = it.room.participants + person(name)))
    }

    fun voteAs(name: String, card: EstimateCard) = change { it.copy(votes = it.votes + (name to card)) }

    override suspend fun create(room: NewRoom): String {
        val stories = room.stories.mapIndexed { index, title -> Story("s$index", title) }
        val self = person(room.hostName).copy(id = SELF)
        state.value = State(Room(CODE, room.title, SELF, SELF, listOf(self), stories, Round("s0")))
        return CODE
    }

    override suspend fun join(request: JoinRequest) {
        if (state.value == null || request.code != CODE) throw RoomException(RoomFailure.JoinRejected)
        change {
            it.copy(room = it.room.copy(participants = it.room.participants + person(request.name).copy(id = SELF)))
        }
    }

    override fun observe(code: String): Flow<Room?> = state.map { it?.visible() }

    override suspend fun vote(code: String, storyId: String, card: EstimateCard) = voteAs(SELF, card)

    override suspend fun startTimer(code: String) =
        change { it.copy(room = it.room.copy(round = it.room.round.copy(deadline = now() + 30_000))) }

    override suspend fun reveal(code: String) =
        change { it.copy(room = it.room.copy(round = Round(it.room.round.storyId, RoundPhase.Revealed))) }

    override suspend fun startRound(code: String, storyId: String) = change {
        State(it.room.copy(round = Round(storyId)))
    }

    override suspend fun saveEstimate(code: String, storyId: String, estimate: EstimateCard, nextStoryId: String?) {
        change { current ->
            val stories = current.room.stories.map { if (it.id == storyId) it.copy(estimate = estimate) else it }
            current.copy(room = current.room.copy(stories = stories))
        }
        // Gives everyone the time to see the estimate before the room closes, like the connection to a real server.
        delay(LATENCY_MILLIS)
        if (nextStoryId != null) startRound(code, nextStoryId)
    }

    override suspend fun addStories(code: String, titles: List<String>) = change { current ->
        val stories = current.room.stories
        val added = titles.mapIndexed { index, title -> Story("s${stories.size + index}", title) }
        current.copy(room = current.room.copy(stories = stories + added))
    }

    override suspend fun takeOver(code: String) = change { it.copy(room = it.room.copy(hostId = SELF)) }

    override suspend fun leave(code: String) = change { current ->
        current.copy(room = current.room.copy(participants = current.room.participants.filterNot { it.id == SELF }))
    }

    override suspend fun close(code: String) {
        state.value = null
    }

    companion object {
        const val CODE = "K7M4QX"
        const val SELF = "self"
        private const val LATENCY_MILLIS = 20L
    }
}
