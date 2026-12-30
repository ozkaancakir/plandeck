package com.ozkancakir.plandeck.ui.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.Room
import com.ozkancakir.plandeck.domain.Story
import com.ozkancakir.plandeck.ui.theme.Spacing
import com.ozkancakir.plandeck.ui.theme.TableColors

/** What is being estimated, and how far the session has come. */
@Composable
internal fun StoryHeader(room: Room) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            stringResource(R.string.room_story_position, room.currentStoryNumber, room.stories.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            room.currentStory?.title.orEmpty(),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall
        )
        if (room.stories.size > 1) StoryProgress(room.stories, room.round.storyId, Modifier.padding(top = Spacing.s))
    }
}

/** One segment per story: estimated, current, or still open. The text above says the same, so this is decorative. */
@Composable
private fun StoryProgress(stories: List<Story>, currentId: String, modifier: Modifier) {
    val done = MaterialTheme.colorScheme.primary
    val current = TableColors.accent
    val open = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(6.dp).clearAndSetSemantics {}) {
        val step = size.width / stories.size
        val gap = minOf(4.dp.toPx(), step / 3)
        stories.forEachIndexed { index, story ->
            val position = if (layoutDirection == LayoutDirection.Rtl) stories.lastIndex - index else index
            drawRoundRect(
                color = when {
                    story.id == currentId -> current
                    story.estimate != null -> done
                    else -> open
                },
                topLeft = Offset(position * step + gap / 2, 0f),
                size = Size(step - gap, size.height),
                cornerRadius = CornerRadius(size.height / 2)
            )
        }
    }
}
