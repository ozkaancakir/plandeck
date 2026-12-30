package com.ozkancakir.plandeck.domain

import java.util.Locale
import kotlin.random.Random

/**
 * Limits for user input. firebase/database.rules.json enforces the same values on the server, except for the passcode,
 * which never leaves the device.
 */
object RoomLimits {
    const val NAME_LENGTH = 24
    const val TITLE_LENGTH = 60
    const val PASSCODE_LENGTH = 32
    const val STORY_LENGTH = 120
    const val STORY_COUNT = 50
}

/** Room codes are read aloud and typed by hand, so characters that look alike are left out. */
object RoomCode {
    const val LENGTH = 6
    const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    fun generate(random: Random): String = String(CharArray(LENGTH) { ALPHABET.random(random) })

    /** Accepts lower case, spaces and dashes. Locale.ROOT matters: Turkish turns "i" into "İ". */
    fun normalize(input: String): String = input.uppercase(Locale.ROOT).filter { it in ALPHABET }.take(LENGTH)

    fun isValid(code: String): Boolean = code.length == LENGTH && code.all { it in ALPHABET }

    /** "ABC234" becomes "ABC 234". */
    fun format(code: String): String = code.chunked(LENGTH / 2).joinToString(" ")
}

private val listMarker = Regex("""^(?:[-*•–]|\d{1,3}[.)])\s+""")

/** Turns pasted text into story titles: one per line, without blank lines and list markers. */
fun parseStories(text: String): List<String> = text.lineSequence()
    .map { it.trim().replace(listMarker, "").trim().take(RoomLimits.STORY_LENGTH) }
    .filter { it.isNotEmpty() }
    .toList()

/** How many stories in [text] do not fit into a session that already has [count] stories. */
fun excessStories(count: Int, text: String): Int =
    (count + parseStories(text).size - RoomLimits.STORY_COUNT).coerceAtLeast(0)
