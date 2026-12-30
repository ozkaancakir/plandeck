package com.ozkancakir.plandeck.testing

import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.EstimatedStory
import com.ozkancakir.plandeck.domain.JoinRequest
import com.ozkancakir.plandeck.domain.NewRoom
import com.ozkancakir.plandeck.domain.OwnRooms
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.domain.SessionHistory
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.domain.SettingsStore
import com.ozkancakir.plandeck.domain.ThemeMode
import com.ozkancakir.plandeck.ui.room.RoomActions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

object NoRoomActions : RoomActions {
    override fun vote(card: EstimateCard) = Unit
    override fun startTimer() = Unit
    override fun reveal() = Unit
    override fun voteAgain() = Unit
    override fun choose(card: EstimateCard) = Unit
    override fun saveEstimate() = Unit
    override fun selectStory(storyId: String) = Unit
    override fun addStories(text: String, onAdded: () -> Unit) = Unit
    override fun takeOver() = Unit
    override fun endSession() = Unit
    override fun leave() = Unit
    override fun onMessageShown() = Unit
}

class FakeSettingsStore(initial: Settings = Settings()) : SettingsStore {
    override val settings = MutableStateFlow(initial)

    override suspend fun setThemeMode(mode: ThemeMode) = settings.update { it.copy(themeMode = mode) }

    override suspend fun setDisplayName(name: String) = settings.update { it.copy(displayName = name) }
}

class InMemoryOwnRooms : OwnRooms {
    private val rooms = mutableMapOf<String, Long>()

    override suspend fun all(): Map<String, Long> = rooms.toMap()

    override suspend fun add(code: String, openedAt: Long) = rooms.set(code, openedAt)

    override suspend fun remove(code: String) {
        rooms -= code
    }
}

class FakeSessionHistory : SessionHistory {
    override val sessions = MutableStateFlow<List<Session>>(emptyList())

    override fun session(id: Long): Flow<Session?> = sessions.map { all -> all.find { it.id == id } }

    override suspend fun save(room: Room, id: Long?): Long {
        val sessionId = id ?: (sessions.value.size + 1L)
        val stories = room.stories.map { EstimatedStory(it.title, it.estimate) }
        sessions.update { all -> all.filterNot { it.id == sessionId } + Session(sessionId, room.title, 0, stories) }
        return sessionId
    }

    override suspend fun delete(id: Long) = sessions.update { all -> all.filterNot { it.id == id } }
}

/** Records commands. The test decides what [observe] emits, whether commands fail and when they return. */
class FakeRoomRepository : RoomRepository {
    val rooms = Channel<Room?>(Channel.UNLIMITED)
    val commands = mutableListOf<String>()
    var failure: RoomFailure? = null
    var gate: CompletableDeferred<Unit>? = null

    private suspend fun record(command: String) {
        commands += command
        gate?.await()
        failure?.let { throw RoomException(it) }
    }

    override suspend fun create(room: NewRoom): String {
        record("create ${room.title} ${room.stories}")
        return "ABC234"
    }

    override suspend fun join(request: JoinRequest) = record("join ${request.code} as ${request.name}")

    override fun observe(code: String): Flow<Room?> = rooms.consumeAsFlow()

    override suspend fun vote(code: String, storyId: String, card: EstimateCard) = record("vote $storyId ${card.id}")

    override suspend fun startTimer(code: String) = record("startTimer")

    override suspend fun reveal(code: String) = record("reveal")

    override suspend fun startRound(code: String, storyId: String) = record("startRound $storyId")

    override suspend fun saveEstimate(code: String, storyId: String, estimate: EstimateCard, nextStoryId: String?) =
        record("save $storyId ${estimate.id} next=$nextStoryId")

    override suspend fun addStories(code: String, titles: List<String>) = record("addStories $titles")

    override suspend fun takeOver(code: String) = record("takeOver")

    override suspend fun leave(code: String) = record("leave")

    override suspend fun close(code: String) = record("close")
}
