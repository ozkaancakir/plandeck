package com.ozkancakir.plandeck.testing

import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.EstimatedStory
import com.ozkancakir.plandeck.domain.Participant
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.Round
import com.ozkancakir.plandeck.domain.RoundPhase
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.domain.Story

/** Invented rooms for tests and screenshots. */
object SampleRooms {
    private val stories = listOf(
        Story("s1", "Sign in with a one-time code", EstimateCard.Five),
        Story("s2", "Search the product catalogue"),
        Story("s3", "Export invoices as PDF"),
        Story("s4", "Push notifications for order updates"),
        Story("s5", "Offline mode for the shopping cart")
    )

    private val votes = mapOf(
        "ada" to EstimateCard.Five,
        "maya" to EstimateCard.Five,
        "deniz" to EstimateCard.Eight,
        "kerem" to EstimateCard.Five,
        "lena" to EstimateCard.Three
    )

    fun voting(selfId: String = "ada", voted: Set<String> = setOf("ada", "maya", "kerem"), deadline: Long? = null) =
        Room(
            code = "K7M4QX",
            title = "Checkout",
            hostId = "ada",
            selfId = selfId,
            participants = listOf("ada", "maya", "deniz", "kerem", "lena").map { id ->
                Participant(id, id.replaceFirstChar(Char::uppercase), isOnline = true, hasVoted = id in voted)
            },
            stories = stories,
            round = Round("s2", deadline = deadline, ownVote = votes[selfId].takeIf { selfId in voted })
        )

    fun revealed(selfId: String = "ada", votes: Map<String, EstimateCard> = this.votes): Room {
        val room = voting(selfId, voted = votes.keys)
        return room.copy(round = Round("s2", RoundPhase.Revealed, ownVote = votes[selfId], votes = votes))
    }

    /** Someone cannot estimate, and the numbers are far apart. */
    fun disputed(selfId: String = "ada") = revealed(
        selfId,
        mapOf(
            "ada" to EstimateCard.Three,
            "maya" to EstimateCard.TwentyOne,
            "deniz" to EstimateCard.Infinity,
            "kerem" to EstimateCard.Three
        )
    )

    /** The host has just opened the room. */
    val alone = voting(voted = emptySet()).let { room -> room.copy(participants = room.participants.take(1)) }

    val largeTeam = voting().let { room ->
        val names =
            listOf("Selin Aydın", "Tom", "İpek", "Jonas Weber", "Mert", "Sofia", "Emre Can", "Nora", "Bartholomew")
        val more = names.mapIndexed { i, name -> Participant(name, name, isOnline = i != 4, hasVoted = i % 2 == 0) }
        room.copy(participants = room.participants + more)
    }

    val session = Session(
        id = 1,
        title = "Checkout",
        finishedAt = 1_767_096_000_000,
        stories = listOf(
            EstimatedStory("Sign in with a one-time code", EstimateCard.Five),
            EstimatedStory("Search the product catalogue", EstimateCard.Eight),
            EstimatedStory("Export invoices as PDF", EstimateCard.Three),
            EstimatedStory("Push notifications for order updates", EstimateCard.Thirteen),
            EstimatedStory("Offline mode for the shopping cart", null)
        )
    )
}
