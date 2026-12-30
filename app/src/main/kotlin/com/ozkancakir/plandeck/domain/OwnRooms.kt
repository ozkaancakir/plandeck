package com.ozkancakir.plandeck.domain

/**
 * Remembers which rooms this device has opened and not closed yet.
 *
 * A host who never ends the session would otherwise leave names and stories on the server.
 */
interface OwnRooms {
    /** Room codes with the time they were opened, in epoch milliseconds. */
    suspend fun all(): Map<String, Long>

    suspend fun add(code: String, openedAt: Long)

    suspend fun remove(code: String)
}
