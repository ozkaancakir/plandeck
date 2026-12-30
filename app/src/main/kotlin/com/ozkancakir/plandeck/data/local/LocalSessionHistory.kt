package com.ozkancakir.plandeck.data.local

import com.ozkancakir.plandeck.domain.EstimateCard
import com.ozkancakir.plandeck.domain.EstimatedStory
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.domain.SessionHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalSessionHistory(private val dao: SessionDao, private val now: () -> Long) : SessionHistory {
    override val sessions: Flow<List<Session>> = dao.sessions().map { sessions -> sessions.map { it.toSession() } }

    override fun session(id: Long): Flow<Session?> = dao.session(id).map { it?.toSession() }

    override suspend fun save(room: Room, id: Long?): Long =
        dao.save(SessionEntity(id = id ?: 0, title = room.title, finishedAt = now())) { sessionId ->
            room.stories.mapIndexed { index, story ->
                StoryEntity(
                    sessionId = sessionId,
                    position = index,
                    title = story.title,
                    estimate = story.estimate?.id
                )
            }
        }

    override suspend fun delete(id: Long) = dao.delete(id)

    private fun SessionWithStories.toSession() = Session(
        id = session.id,
        title = session.title,
        finishedAt = session.finishedAt,
        stories = stories.sortedBy { it.position }.map { EstimatedStory(it.title, EstimateCard.fromId(it.estimate)) }
    )
}
