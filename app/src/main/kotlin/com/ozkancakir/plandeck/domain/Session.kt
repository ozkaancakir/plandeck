package com.ozkancakir.plandeck.domain

import kotlinx.coroutines.flow.Flow

data class EstimatedStory(val title: String, val estimate: EstimateCard?)

/** A finished session as kept on this device. */
data class Session(val id: Long, val title: String, val finishedAt: Long, val stories: List<EstimatedStory>) {
    val totalPoints: Int get() = stories.sumOf { it.estimate?.points ?: 0 }
    val estimatedCount: Int get() = stories.count { it.estimate != null }
}

interface SessionHistory {
    val sessions: Flow<List<Session>>

    fun session(id: Long): Flow<Session?>

    /** Stores the results of [room] and returns the id of the session. An existing session [id] is replaced. */
    suspend fun save(room: Room, id: Long? = null): Long

    suspend fun delete(id: Long)
}
