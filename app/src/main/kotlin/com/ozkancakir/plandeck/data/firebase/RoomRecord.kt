package com.ozkancakir.plandeck.data.firebase

import com.google.firebase.database.DataSnapshot
import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.Participant
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.Round
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.Story

/** Names used in the database. They must match firebase/database.rules.json. */
internal object Fields {
    const val SECRETS = "secrets"
    const val MEMBERS = "members"
    const val ROOMS = "rooms"
    const val VOTES = "votes"

    const val TITLE = "title"
    const val HOST_ID = "hostId"
    const val CREATED_AT = "createdAt"
    const val PARTICIPANTS = "participants"
    const val NAME = "name"
    const val ONLINE = "online"
    const val JOINED_AT = "joinedAt"
    const val STORIES = "stories"
    const val ESTIMATE = "estimate"
    const val ROUND = "round"
    const val STORY_ID = "storyId"
    const val PHASE = "phase"
    const val DEADLINE = "deadline"
    const val VOTED = "voted"

    const val PHASE_VOTING = "voting"
    const val PHASE_REVEALED = "revealed"

    /** Stories have fixed places from s00 to s49. That is how the rules limit their number. */
    fun storyKey(index: Int) = "s" + index.toString().padStart(2, '0')
}

/**
 * Reads `rooms/{code}`. Returns null if the room is gone or incomplete.
 *
 * Fields are read by hand instead of with reflection, so R8 can rename classes and a malformed value cannot crash the
 * app.
 *
 * @param clockOffset server time minus device time.
 */
internal fun DataSnapshot.toRoom(code: String, selfId: String, clockOffset: Long): Room? {
    val round = child(Fields.ROUND)
    val voted = child(Fields.VOTED)
    return Room(
        code = code,
        title = child(Fields.TITLE).string() ?: return null,
        hostId = child(Fields.HOST_ID).string() ?: return null,
        selfId = selfId,
        participants = child(Fields.PARTICIPANTS).children
            .sortedBy { it.child(Fields.JOINED_AT).long() ?: Long.MAX_VALUE }
            .mapNotNull { it.toParticipant(voted) },
        // The database returns children sorted by key, see Fields.storyKey.
        stories = child(Fields.STORIES).children.mapNotNull { it.toStory() },
        round = Round(
            storyId = round.child(Fields.STORY_ID).string() ?: return null,
            phase = if (round.child(Fields.PHASE).string() == Fields.PHASE_REVEALED) {
                RoundPhase.Revealed
            } else {
                RoundPhase.Voting
            },
            deadline = round.child(Fields.DEADLINE).long()?.let { it - clockOffset }
        )
    )
}

private fun DataSnapshot.toParticipant(voted: DataSnapshot): Participant? {
    val id = key ?: return null
    return Participant(
        id = id,
        name = child(Fields.NAME).string() ?: return null,
        isOnline = child(Fields.ONLINE).value == true,
        hasVoted = voted.hasChild(id)
    )
}

private fun DataSnapshot.toStory(): Story? = Story(
    id = key ?: return null,
    title = child(Fields.TITLE).string() ?: return null,
    estimate = EstimateCard.fromId(child(Fields.ESTIMATE).string())
)

internal fun DataSnapshot.toVotes(): Map<String, EstimateCard> = children.mapNotNull { vote ->
    val card = vote.toCard()
    val id = vote.key
    if (card != null && id != null) id to card else null
}.toMap()

internal fun DataSnapshot.toCard(): EstimateCard? = EstimateCard.fromId(string())

internal fun DataSnapshot.long(): Long? = (value as? Number)?.toLong()

private fun DataSnapshot.string(): String? = value as? String
