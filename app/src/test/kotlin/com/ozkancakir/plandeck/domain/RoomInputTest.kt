package com.ozkancakir.plandeck.domain

import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomInputTest {
    @Test
    fun `generated codes are valid and free of ambiguous characters`() {
        repeat(200) { seed ->
            val code = RoomCode.generate(Random(seed))
            assertTrue(code, RoomCode.isValid(code))
            assertTrue(code, code.none { it in "ILO01" })
        }
    }

    @Test
    fun `code input is forgiving`() {
        assertEquals("ABC234", RoomCode.normalize(" abc-234 "))
        assertEquals("ABC234", RoomCode.normalize("abc 234 567"))
        assertFalse(RoomCode.isValid(RoomCode.normalize("abc")))
    }

    @Test
    fun `code input does not depend on the device language`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"))
            assertEquals("FGH", RoomCode.normalize("fighi"))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `code is shown in two groups`() {
        assertEquals("ABC 234", RoomCode.format("ABC234"))
    }

    @Test
    fun `every line becomes a story`() {
        val text = "- Login screen\r\n\n * Password reset \n1. Sign out\n2) Audit log\n3D preview"
        assertEquals(
            listOf("Login screen", "Password reset", "Sign out", "Audit log", "3D preview"),
            parseStories(text)
        )
    }

    @Test
    fun `stories that do not fit are counted`() {
        assertEquals(0, excessStories(RoomLimits.STORY_COUNT - 2, "Login\n\nLogout"))
        assertEquals(1, excessStories(RoomLimits.STORY_COUNT - 1, "Login\nLogout"))
        assertEquals(0, excessStories(RoomLimits.STORY_COUNT, ""))
    }

    @Test
    fun `blank text has no stories and long titles are cut`() {
        assertTrue(parseStories(" \n\t\n").isEmpty())
        assertEquals(RoomLimits.STORY_LENGTH, parseStories("x".repeat(500)).single().length)
    }
}
