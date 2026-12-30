package com.ozkancakir.plandeck.ui.room

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.RoundResult
import com.ozkancakir.plandeck.domain.SessionHistory
import com.ozkancakir.plandeck.domain.Story
import com.ozkancakir.plandeck.domain.excessStories
import com.ozkancakir.plandeck.domain.parseStories
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface RoomUiState {
    /** @property isSlow the server has not answered for a while, probably because there is no connection. */
    data class Loading(val isSlow: Boolean = false) : RoomUiState

    data class Failed(val failure: RoomFailure) : RoomUiState

    /**
     * @property result only set after the reveal.
     * @property choice the estimate the host is about to save.
     * @property isBusy a host action is on its way to the server.
     * @property message a failure to report once.
     */
    data class Active(
        val room: Room,
        val result: RoundResult? = null,
        val choice: EstimateCard? = null,
        val isBusy: Boolean = false,
        val message: RoomFailure? = null
    ) : RoomUiState

    /** @property sessionId the saved results, or null if no story was estimated. */
    data class Finished(val sessionId: Long?) : RoomUiState
}

class RoomViewModel(
    private val code: String,
    private val rooms: RoomRepository,
    private val history: SessionHistory,
    private val savedState: SavedStateHandle,
    private val now: () -> Long
) : ViewModel(),
    RoomActions {
    private val _state = MutableStateFlow<RoomUiState>(RoomUiState.Loading())
    val state: StateFlow<RoomUiState> = _state.asStateFlow()

    /** Survives the process, so the results can still be shown if the room is gone by then. */
    private var sessionId: Long?
        get() = savedState[SESSION_ID]
        set(value) = savedState.set(SESSION_ID, value)
    private var savedStories = emptyList<Story>()
    private val saving = Mutex()

    init {
        observeRoom()
        reportSlowConnection()
        revealWhenDue()
    }

    private fun observeRoom() = viewModelScope.launch {
        try {
            rooms.observe(code).collect { room ->
                if (room == null) return@collect finish()
                show(room)
                saveProgress(room)
            }
        } catch (e: RoomException) {
            if (sessionId == null) _state.value = RoomUiState.Failed(e.failure) else finish()
        }
    }

    private fun reportSlowConnection() = viewModelScope.launch {
        delay(SLOW_CONNECTION_MILLIS)
        _state.update { if (it is RoomUiState.Loading) RoomUiState.Loading(isSlow = true) else it }
    }

    private fun show(room: Room) {
        val result = if (room.round.phase == RoundPhase.Revealed) RoundResult.of(room.round.votes.values) else null
        _state.update { state ->
            when (state) {
                is RoomUiState.Finished -> state

                is RoomUiState.Active -> state.copy(
                    room = room,
                    result = result,
                    // Keep the host's choice while the same result is on screen.
                    choice = if (result == state.result) state.choice else result?.defaultChoice()
                )

                else -> RoomUiState.Active(room, result, result?.defaultChoice())
            }
        }
    }

    /** The suggestion is preselected, unless someone said that the story cannot be estimated yet. */
    private fun RoundResult.defaultChoice(): EstimateCard? = suggestion.takeUnless { needsDiscussion }

    /** The host's device ends the round when everyone has voted or the time is up. */
    private fun revealWhenDue() = viewModelScope.launch {
        data class OpenRound(val storyId: String, val deadline: Long?, val everyoneVoted: Boolean)
        state
            .map { state ->
                (state as? RoomUiState.Active)?.room
                    // Without a connection the request would fail. It starts again once the device is back.
                    ?.takeIf { it.isHost && it.isConnected && it.round.phase == RoundPhase.Voting }
                    ?.let { OpenRound(it.round.storyId, it.round.deadline, it.everyoneVoted) }
            }
            .distinctUntilChanged()
            .collectLatest { round ->
                if (round == null || (round.deadline == null && !round.everyoneVoted)) return@collectLatest
                if (!round.everyoneVoted) delay(checkNotNull(round.deadline) - now())
                awaitIdle()
                reveal()
            }
    }

    override fun vote(card: EstimateCard) {
        val room = activeState()?.room ?: return
        viewModelScope.launch { reportFailure { rooms.vote(code, room.round.storyId, card) } }
    }

    override fun startTimer() = hostAction { rooms.startTimer(code) }

    override fun reveal() = hostAction { rooms.reveal(code) }

    override fun voteAgain() = hostAction { rooms.startRound(code, it.room.round.storyId) }

    override fun selectStory(storyId: String) = hostAction { rooms.startRound(code, storyId) }

    override fun addStories(text: String, onAdded: () -> Unit) = hostAction { state ->
        val titles = parseStories(text)
        if (titles.isEmpty() || excessStories(state.room.stories.size, text) > 0) return@hostAction
        rooms.addStories(code, titles)
        onAdded()
    }

    override fun choose(card: EstimateCard) = updateActive { it.copy(choice = card) }

    /** Saves the chosen estimate and moves on. After the last open story the session ends. */
    override fun saveEstimate() = hostAction { state ->
        val choice = state.choice ?: return@hostAction
        val next = state.room.nextStory
        rooms.saveEstimate(code, state.room.round.storyId, choice, next?.id)
        if (next == null) rooms.close(code)
    }

    override fun takeOver() = hostAction { rooms.takeOver(code) }

    override fun endSession() {
        viewModelScope.launch {
            awaitIdle()
            hostAction { rooms.close(code) }
        }
    }

    override fun leave() {
        updateActive { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                rooms.leave(code)
            } catch (_: RoomException) {
                // Leaving must always be possible. The server notices the lost connection by itself.
            }
            finish()
        }
    }

    override fun onMessageShown() = updateActive { it.copy(message = null) }

    /** Stores estimates as they arrive, because the system can stop the app in the background at any time. */
    private suspend fun saveProgress(room: Room) = saving.withLock {
        val hasNews = room.stories != savedStories && room.stories.any { it.estimate != null }
        if (!hasNews || _state.value is RoomUiState.Finished) return
        sessionId = history.save(room, sessionId)
        savedStories = room.stories
    }

    private suspend fun finish() = saving.withLock { _state.value = RoomUiState.Finished(sessionId) }

    /** Suspends while another action is running, because [hostAction] would ignore the next one. */
    private suspend fun awaitIdle() {
        state.first { it !is RoomUiState.Active || !it.isBusy }
    }

    /** Runs one action at a time, so a double tap cannot skip a story. */
    private fun hostAction(action: suspend (RoomUiState.Active) -> Unit) {
        val state = activeState()?.takeUnless { it.isBusy } ?: return
        updateActive { it.copy(isBusy = true) }
        viewModelScope.launch {
            reportFailure { action(state) }
            updateActive { it.copy(isBusy = false) }
        }
    }

    private suspend fun reportFailure(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: RoomException) {
            updateActive { it.copy(message = e.failure) }
        }
    }

    private fun activeState() = _state.value as? RoomUiState.Active

    private fun updateActive(change: (RoomUiState.Active) -> RoomUiState.Active) =
        _state.update { if (it is RoomUiState.Active) change(it) else it }

    private companion object {
        const val SLOW_CONNECTION_MILLIS = 8_000L
        const val SESSION_ID = "session"
    }
}
