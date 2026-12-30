package com.ozkancakir.plandeck.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomTest {
    private fun participant(id: String, voted: Boolean = false, online: Boolean = true) =
        Participant(id, id, isOnline = online, hasVoted = voted)

    private fun room(
        participants: List<Participant> = listOf(participant("host"), participant("me")),
        stories: List<Story> = listOf(Story("a", "A"), Story("b", "B"), Story("c", "C")),
        current: String = "a",
        selfId: String = "me"
    ) = Room("ABC234", "Release 1.2", "host", selfId, participants, stories, Round(current))

    @Test
    fun `round is complete when everyone online has voted`() {
        assertFalse(room(listOf(participant("host", voted = true), participant("me"))).everyoneVoted)
        assertTrue(room(listOf(participant("host", voted = true), participant("me", voted = true))).everyoneVoted)
    }

    @Test
    fun `offline participants do not hold up the round`() {
        val participants = listOf(
            participant("host", voted = true),
            participant("me", voted = true),
            participant("gone", online = false)
        )
        assertTrue(room(participants).everyoneVoted)
    }

    @Test
    fun `a lone voter does not complete the round`() {
        assertFalse(room(listOf(participant("host", voted = true))).everyoneVoted)
        assertFalse(room(emptyList()).everyoneVoted)
    }

    @Test
    fun `next story is the next open one`() {
        val stories = listOf(Story("a", "A"), Story("b", "B", EstimateCard.Five), Story("c", "C"))
        assertEquals("c", room(stories = stories).nextStory?.id)
    }

    @Test
    fun `next story returns to skipped stories`() {
        assertEquals("a", room(current = "c").nextStory?.id)
    }

    @Test
    fun `there is no next story when all others are estimated`() {
        val stories = listOf(Story("a", "A"), Story("b", "B", EstimateCard.Five))
        assertNull(room(stories = stories).nextStory)
    }

    @Test
    fun `takeover is offered only while the host is away`() {
        assertFalse(room().needsNewHost)
        assertTrue(room(listOf(participant("host", online = false), participant("me"))).needsNewHost)
        assertTrue(room(listOf(participant("me"))).needsNewHost)
        assertFalse(room(listOf(participant("host", online = false)), selfId = "host").needsNewHost)
    }

    @Test
    fun `story number starts at one`() {
        assertEquals(2, room(current = "b").currentStoryNumber)
    }
}
