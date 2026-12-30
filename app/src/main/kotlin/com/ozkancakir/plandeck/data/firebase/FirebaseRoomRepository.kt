package com.ozkancakir.plandeck.data.firebase

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.JoinRequest
import com.ozkancakir.plandeck.domain.NewRoom
import com.ozkancakir.plandeck.domain.OwnRooms
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.RoomCode
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.RoundPhase
import java.security.SecureRandom
import kotlin.random.asKotlinRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Live rooms in Firebase Realtime Database.
 *
 * This class decides what to write. Who may write it is decided by firebase/database.rules.json, because a client can
 * always be modified. Changes that belong together go out as one multi-path update, so no device sees half a step.
 */
class FirebaseRoomRepository(
    private val auth: FirebaseAuth,
    private val database: FirebaseDatabase,
    private val ownRooms: OwnRooms,
    private val now: () -> Long = System::currentTimeMillis
) : RoomRepository {
    private val random = SecureRandom().asKotlinRandom()
    private val root get() = database.reference

    /** Server time minus device time. Kept up to date while a room is observed. */
    @Volatile
    private var clockOffset = 0L

    @Volatile
    private var observer: RoomObserver? = null

    override suspend fun create(room: NewRoom): String {
        val uid = call { signIn() }
        val code = try {
            createWithNewCode(uid, room, denied = RoomFailure.NotAllowed)
        } catch (e: RoomException) {
            if (e.failure != RoomFailure.NotAllowed) throw e
            // The rules refuse a code that is already taken. A second collision in a row is practically impossible.
            createWithNewCode(uid, room, denied = RoomFailure.Unavailable)
        }
        ownRooms.add(code, now())
        return code
    }

    private suspend fun createWithNewCode(uid: String, room: NewRoom, denied: RoomFailure): String {
        val code = RoomCode.generate(random)
        // Takes seconds on slow devices, so it must not count towards the time limit of the request.
        val proof = JoinProof.of(code, room.passcode)
        call(denied) {
            update(
                "${Fields.SECRETS}/$code" to proof,
                "${Fields.MEMBERS}/$code/$uid" to proof,
                "${Fields.ROOMS}/$code" to mapOf(
                    Fields.TITLE to room.title,
                    Fields.HOST_ID to uid,
                    Fields.CREATED_AT to ServerValue.TIMESTAMP,
                    Fields.PARTICIPANTS to mapOf(uid to newParticipant(room.hostName)),
                    Fields.STORIES to newStories(room.stories, firstIndex = 0),
                    Fields.ROUND to newRound(Fields.storyKey(0))
                )
            )
        }
        return code
    }

    override suspend fun join(request: JoinRequest) {
        val uid = call { signIn() }
        val code = request.code
        val proof = JoinProof.of(code, request.passcode)
        call(denied = RoomFailure.JoinRejected) {
            update(
                "${Fields.MEMBERS}/$code/$uid" to proof,
                "${Fields.ROOMS}/$code/${Fields.PARTICIPANTS}/$uid" to newParticipant(request.name)
            )
        }
    }

    override fun observe(code: String): Flow<Room?> = callbackFlow {
        val uid = auth.currentUser?.uid ?: throw RoomException(RoomFailure.JoinRejected)
        val current = RoomObserver(code, uid, this)
        observer = current
        current.start()
        awaitClose {
            current.stop()
            if (observer === current) observer = null
        }
        // Every step matters: the last estimate must not be skipped in favour of "room closed".
    }.buffer(Channel.UNLIMITED)

    override suspend fun vote(code: String, storyId: String, card: EstimateCard) = call {
        val uid = requireUid()
        update(
            "${Fields.VOTES}/$code/$storyId/$uid" to card.id,
            "${Fields.ROOMS}/$code/${Fields.VOTED}/$uid" to true
        )
    }

    override suspend fun startTimer(code: String) = call {
        val deadline = System.currentTimeMillis() + clockOffset + ROUND_MILLIS
        update("${Fields.ROOMS}/$code/${Fields.ROUND}/${Fields.DEADLINE}" to deadline)
    }

    override suspend fun reveal(code: String) = call {
        val round = "${Fields.ROOMS}/$code/${Fields.ROUND}"
        update("$round/${Fields.PHASE}" to Fields.PHASE_REVEALED, "$round/${Fields.DEADLINE}" to null)
    }

    override suspend fun startRound(code: String, storyId: String) = call {
        update(*newRoundUpdates(code, storyId))
    }

    override suspend fun saveEstimate(code: String, storyId: String, estimate: EstimateCard, nextStoryId: String?) =
        call {
            val nextRound = nextStoryId?.let { newRoundUpdates(code, it) }.orEmpty()
            update(
                "${Fields.ROOMS}/$code/${Fields.STORIES}/$storyId/${Fields.ESTIMATE}" to estimate.id,
                *nextRound
            )
        }

    override suspend fun addStories(code: String, titles: List<String>) = call {
        val path = "${Fields.ROOMS}/$code/${Fields.STORIES}"
        // Stories are never removed and only the host adds them, so the count is the next free place.
        val count = root.child(path).get().await().childrenCount.toInt()
        update(*newStories(titles, firstIndex = count).map { (key, story) -> "$path/$key" to story }.toTypedArray())
    }

    override suspend fun takeOver(code: String) = call {
        update("${Fields.ROOMS}/$code/${Fields.HOST_ID}" to requireUid())
        ownRooms.add(code, now())
    }

    override suspend fun leave(code: String) = call(timeoutMillis = LEAVE_TIMEOUT_MILLIS) {
        val uid = requireUid()
        root.child("${Fields.ROOMS}/$code/${Fields.PARTICIPANTS}/$uid/${Fields.ONLINE}").onDisconnect().cancel()
        update(
            "${Fields.ROOMS}/$code/${Fields.PARTICIPANTS}/$uid" to null,
            "${Fields.ROOMS}/$code/${Fields.VOTED}/$uid" to null,
            "${Fields.MEMBERS}/$code/$uid" to null
        )
    }

    override suspend fun close(code: String) = call<Unit> {
        val observer = observer
        observer?.isClosing = true
        try {
            delete(code)
            observer?.onRoomLost()
        } finally {
            observer?.isClosing = false
        }
    }

    /**
     * Deletes rooms that this device opened and never closed, once nobody can read them any more. The rules only allow
     * this while the user is still the host. If someone else took over, that person's device is responsible.
     */
    suspend fun deleteAbandonedRooms() {
        if (auth.currentUser == null) return
        ownRooms.all().filterValues { openedAt -> now() - openedAt > ROOM_LIFETIME_MILLIS }.keys.forEach { code ->
            try {
                call { delete(code) }
            } catch (e: RoomException) {
                // Refused means that the room is gone or has a new host. Anything else is worth another try later.
                if (e.failure != RoomFailure.NotAllowed) return
                ownRooms.remove(code)
            }
        }
    }

    private suspend fun delete(code: String) {
        update(
            "${Fields.ROOMS}/$code" to null,
            "${Fields.VOTES}/$code" to null,
            "${Fields.MEMBERS}/$code" to null,
            "${Fields.SECRETS}/$code" to null
        )
        ownRooms.remove(code)
    }

    private fun newRoundUpdates(code: String, storyId: String): Array<Pair<String, Any?>> = arrayOf(
        "${Fields.ROOMS}/$code/${Fields.ROUND}" to newRound(storyId),
        "${Fields.ROOMS}/$code/${Fields.VOTED}" to null,
        "${Fields.VOTES}/$code" to null
    )

    private fun newRound(storyId: String) = mapOf(Fields.STORY_ID to storyId, Fields.PHASE to Fields.PHASE_VOTING)

    /**
     * Starts offline. [RoomObserver] changes that once the server knows what to do when the connection breaks. Someone
     * who gives up while joining would otherwise look present forever, and the team would wait for their vote.
     */
    private fun newParticipant(name: String) =
        mapOf(Fields.NAME to name, Fields.ONLINE to false, Fields.JOINED_AT to ServerValue.TIMESTAMP)

    private fun newStories(titles: List<String>, firstIndex: Int) =
        titles.withIndex().associate { (i, title) -> Fields.storyKey(firstIndex + i) to mapOf(Fields.TITLE to title) }

    private suspend fun update(vararg values: Pair<String, Any?>) {
        root.updateChildren(values.toMap()).await()
    }

    private suspend fun signIn(): String =
        auth.currentUser?.uid ?: checkNotNull(auth.signInAnonymously().await().user).uid

    private fun requireUid(): String = auth.currentUser?.uid ?: throw RoomException(RoomFailure.NotAllowed)

    /** Runs a request with a time limit, because the SDK would otherwise wait for a connection forever. */
    private suspend fun <T> call(
        denied: RoomFailure = RoomFailure.NotAllowed,
        timeoutMillis: Long = TIMEOUT_MILLIS,
        block: suspend () -> T
    ): T = try {
        withTimeout(timeoutMillis) { block() }
    } catch (e: TimeoutCancellationException) {
        // Otherwise the SDK would still send the change once the connection is back.
        database.purgeOutstandingWrites()
        throw RoomException(RoomFailure.Offline, e)
    } catch (e: CancellationException) {
        throw e
    } catch (e: RoomException) {
        throw e
    } catch (e: FirebaseNetworkException) {
        throw RoomException(RoomFailure.Offline, e)
    } catch (e: DatabaseException) {
        // Without a connection nothing was refused. The change was dropped by the time limit of another request.
        throw RoomException(if (observer?.isConnected == false) RoomFailure.Offline else denied, e)
    } catch (e: Exception) {
        // Usually a setup problem, for example anonymous sign-in is not enabled.
        Log.w(TAG, "Backend unavailable", e)
        throw RoomException(RoomFailure.Unavailable, e)
    }

    /** Combines the room with the votes this user may see. All callbacks arrive on the main thread. */
    private inner class RoomObserver(
        private val code: String,
        private val uid: String,
        private val output: ProducerScope<Room?>
    ) {
        private val roomRef = root.child("${Fields.ROOMS}/$code")
        private val onlineRef = roomRef.child("${Fields.PARTICIPANTS}/$uid/${Fields.ONLINE}")

        private var snapshot: DataSnapshot? = null
        private var votesQuery: Query? = null
        private var votes: DataSnapshot? = null
        private var isLost = false

        @Volatile
        var isConnected = false
            private set

        /** The SDK shows a change here before the server has confirmed it. Closing must not look done too early. */
        @Volatile
        var isClosing = false

        private val roomListener = listener(::onRoom) { onRoomLost() }
        private val clockListener = listener({ clockOffset = it.long() ?: 0 })
        private val connectionListener = listener(::onConnection)
        private val votesListener = listener(::onVotes) { onVotesDenied() }

        fun start() {
            root.child(SERVER_TIME_OFFSET).addValueEventListener(clockListener)
            root.child(CONNECTED).addValueEventListener(connectionListener)
            roomRef.addValueEventListener(roomListener)
        }

        fun stop() {
            roomRef.removeEventListener(roomListener)
            votesQuery?.removeEventListener(votesListener)
            root.child(CONNECTED).removeEventListener(connectionListener)
            root.child(SERVER_TIME_OFFSET).removeEventListener(clockListener)
            // The app may stay connected, for example on the start screen, but this user is no longer in the room.
            if (!isLost) onlineRef.setValue(false)
        }

        private fun onRoom(data: DataSnapshot) {
            if (!data.exists()) {
                if (!isClosing) onRoomLost()
                return
            }
            snapshot = data
            watchVotes()
            publish()
        }

        private fun watchVotes() {
            val room = snapshot?.toRoom(code, uid, clockOffset) ?: return
            val votesOfStory = root.child("${Fields.VOTES}/$code/${room.round.storyId}")
            // Before the reveal the rules only allow reading the own vote.
            val query = if (room.round.phase == RoundPhase.Revealed) votesOfStory else votesOfStory.child(uid)
            if (query != votesQuery) {
                votesQuery?.removeEventListener(votesListener)
                votes = null
                votesQuery = query
                query.addValueEventListener(votesListener)
            }
        }

        private fun onVotes(data: DataSnapshot) {
            if (isClosing) return
            votes = data
            publish()
        }

        /**
         * After a reconnect the SDK asks for the votes before it sends the reveal that allows reading them. The server
         * refuses and forgets the listener, so it has to be added again.
         */
        private fun onVotesDenied() {
            votesQuery = null
            output.launch(Dispatchers.Main) {
                delay(VOTES_RETRY_MILLIS)
                watchVotes()
            }
        }

        private fun onConnection(data: DataSnapshot) {
            isConnected = data.value == true
            if (isConnected) announcePresence()
            publish()
        }

        /** Closing a room also ends the membership, so being refused after having had access means it is gone. */
        fun onRoomLost() {
            isLost = true
            if (snapshot != null) {
                output.trySend(null)
                output.close()
            } else {
                output.close(RoomException(RoomFailure.JoinRejected))
            }
        }

        private fun publish() {
            val room = snapshot?.toRoom(code, uid, clockOffset) ?: return
            // Votes of people who left stay in the database until the next round, but they no longer count.
            val voters = room.participants.filter { it.hasVoted }.map { it.id }
            val round = when (room.round.phase) {
                RoundPhase.Voting -> room.round.copy(ownVote = votes?.toCard().takeIf { uid in voters })

                RoundPhase.Revealed -> {
                    // Wait for the cards instead of showing an empty result for a moment.
                    val cards = votes?.toVotes() ?: return
                    // The votes were just cleared for the next round, and the matching room update is on its way.
                    if (cards.isEmpty() && voters.isNotEmpty()) return
                    room.round.copy(ownVote = cards[uid], votes = cards.filterKeys { it in voters })
                }
            }
            output.trySend(room.copy(round = round, isConnected = isConnected))
        }

        /** Runs on every (re)connection, because the server forgets the disconnect action once it has run. */
        private fun announcePresence() {
            onlineRef.onDisconnect().setValue(false)
            onlineRef.setValue(true)
        }

        private fun listener(onData: (DataSnapshot) -> Unit, onDenied: () -> Unit = {}) = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) = onData(snapshot)

            override fun onCancelled(error: DatabaseError) = onDenied()
        }
    }

    private companion object {
        const val SERVER_TIME_OFFSET = ".info/serverTimeOffset"
        const val CONNECTED = ".info/connected"
        const val ROUND_MILLIS = 30_000L
        const val TIMEOUT_MILLIS = 12_000L
        const val LEAVE_TIMEOUT_MILLIS = 3_000L
        const val VOTES_RETRY_MILLIS = 500L

        /** The rules stop everyone from reading a room after this time. */
        const val ROOM_LIFETIME_MILLIS = 24 * 60 * 60 * 1_000L
        const val TAG = "FirebaseRooms"
    }
}
