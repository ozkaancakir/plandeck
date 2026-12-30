package com.ozkancakir.plandeck.ui.summary

import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.EstimatedStory
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.ui.components.ActionIcon
import com.ozkancakir.plandeck.ui.components.BottomActions
import com.ozkancakir.plandeck.ui.components.ScreenTopBar
import com.ozkancakir.plandeck.ui.components.formatDate
import com.ozkancakir.plandeck.ui.components.shareText
import com.ozkancakir.plandeck.ui.room.EstimateBadge
import com.ozkancakir.plandeck.ui.theme.Spacing
import com.ozkancakir.plandeck.ui.theme.TableColors

@Composable
fun SummaryScreen(session: Session?, onDelete: () -> Unit, onDone: () -> Unit) {
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val resources = LocalResources.current
    Scaffold(
        topBar = {
            ScreenTopBar(stringResource(R.string.summary_title), onDone) {
                ActionIcon(R.drawable.ic_delete, R.string.action_delete, { showDeleteDialog = true })
            }
        },
        bottomBar = {
            BottomActions {
                OutlinedButton(
                    onClick = { session?.let { context.shareText(it.toShareText(resources)) } },
                    modifier = Modifier.weight(1f).heightIn(min = Spacing.actionHeight),
                    enabled = session != null
                ) { Text(stringResource(R.string.action_share)) }
                Button(onDone, Modifier.weight(1f).heightIn(min = Spacing.actionHeight)) {
                    Text(stringResource(R.string.action_done))
                }
            }
        }
    ) { padding ->
        if (session == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Spacing.m),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { SummaryHeader(session, Modifier.widthIn(max = Spacing.maxContentWidth).fillMaxWidth()) }
            items(session.stories) { StoryResult(it, Modifier.widthIn(max = Spacing.maxContentWidth)) }
        }
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = { TextButton(onDelete) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = {
                TextButton({ showDeleteDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

/** Lies on the table like the result of a round, because it is the result of the whole session. */
@Composable
private fun SummaryHeader(session: Session, modifier: Modifier) {
    Surface(
        modifier.padding(bottom = Spacing.m),
        shape = MaterialTheme.shapes.extraLarge,
        color = TableColors.top,
        contentColor = TableColors.content,
        border = BorderStroke(3.dp, TableColors.rim)
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(session.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            Text(
                formatDate(session.finishedAt),
                style = MaterialTheme.typography.bodyMedium,
                color = TableColors.muted
            )
            val points = pluralStringResource(R.plurals.points, session.totalPoints, session.totalPoints)
            val total = session.stories.size
            val stories = pluralStringResource(R.plurals.summary_estimated, total, session.estimatedCount, total)
            Text(
                "$points · $stories",
                Modifier.padding(top = Spacing.s),
                style = MaterialTheme.typography.titleMedium,
                color = TableColors.accent
            )
        }
    }
}

@Composable
private fun StoryResult(story: EstimatedStory, modifier: Modifier) {
    Surface(
        modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            Modifier.semantics(mergeDescendants = true) {}.heightIn(min = 56.dp)
                .padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(story.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            EstimateBadge(story.estimate)
        }
    }
}

/** Plain text that can be pasted into a chat or an issue. */
internal fun Session.toShareText(resources: Resources): String = buildString {
    appendLine(title)
    appendLine()
    stories.forEach { story ->
        val estimate = story.estimate?.points?.toString() ?: resources.getString(R.string.not_estimated)
        appendLine("- ${story.title}: $estimate")
    }
    appendLine()
    append(
        resources.getString(
            R.string.share_total,
            resources.getQuantityString(R.plurals.points, totalPoints, totalPoints)
        )
    )
}
