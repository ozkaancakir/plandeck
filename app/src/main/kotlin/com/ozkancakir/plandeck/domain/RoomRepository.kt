package com.ozkancakir.plandeck.domain

import kotlinx.coroutines.flow.Flow

data class NewRoom(val hostName: String, val title: String, val passcode: String, val stories: List<String>)

data class JoinRequest(val name: String, val code: String, val passcode: String)

/**
 * Access to shared planning rooms.
 *
 * Commands throw [RoomException] if they fail. Those marked "host" are rejected for everyone else.
 */
interface RoomRepository {
    /** Creates a room with the caller as host and returns its code. */
    suspend fun create(room: NewRoom): String

    suspend fun join(request: JoinRequest)

    /** Emits every change of the room, and null once it is closed. Fails with [RoomException]. */
    fun observe(code: String): Flow<Room?>

    /** Fails if [storyId] is no longer being voted on. */
    suspend fun vote(code: String, storyId: String, card: EstimateCard)

    /** Host: starts the shared countdown. */
    suspend fun startTimer(code: String)

    /** Host: ends the vote and shows all cards. */
    suspend fun reveal(code: String)

    /** Host: clears all votes and opens a new round for [storyId], which may be the current story. */
    suspend fun startRound(code: String, storyId: String)

    /** Host: records the agreed [estimate] and, in the same step, opens a round for [nextStoryId] if there is one. */
    suspend fun saveEstimate(code: String, storyId: String, estimate: EstimateCard, nextStoryId: String?)

    /** Host: appends stories to the list. */
    suspend fun addStories(code: String, titles: List<String>)

    /** Makes the caller the host. Only possible while the current host is offline. */
    suspend fun takeOver(code: String)

    suspend fun leave(code: String)

    /** Host: ends the session for everyone and deletes the room. */
    suspend fun close(code: String)
}

enum class RoomFailure {
    /** No answer from the server. */
    Offline,

    /** Wrong code, wrong passcode, or the room no longer exists. Deliberately not distinguished. */
    JoinRejected,

    /** The server refused the change, for example because the round is already over. */
    NotAllowed,

    /** The backend is missing or not set up correctly. */
    Unavailable
}

class RoomException(val failure: RoomFailure, cause: Throwable? = null) : Exception(failure.name, cause)
