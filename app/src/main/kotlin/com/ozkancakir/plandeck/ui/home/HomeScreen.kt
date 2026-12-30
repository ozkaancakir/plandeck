package com.ozkancakir.plandeck.ui.home

import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.ui.components.ActionIcon
import com.ozkancakir.plandeck.ui.components.Notice
import com.ozkancakir.plandeck.ui.components.formatDate
import com.ozkancakir.plandeck.ui.theme.Spacing
import com.ozkancakir.plandeck.ui.theme.TableColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    LightStatusBarIcons()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), Modifier.semantics { heading() }) },
                actions = { ActionIcon(R.drawable.ic_settings, R.string.settings_title, onOpenSettings) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TableColors.felt,
                    scrolledContainerColor = TableColors.felt,
                    titleContentColor = TableColors.content,
                    actionIconContentColor = TableColors.content
                )
            )
        }
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val actions = @Composable { Actions(state.isServerAvailable, onCreate, onJoin) }
            if (maxWidth >= Spacing.twoPaneWidth) {
                Row(
                    Modifier.widthIn(max = Spacing.maxTwoPaneWidth).padding(horizontal = Spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l)
                ) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = Spacing.m)) {
                        Hero(MaterialTheme.shapes.extraLarge)
                    }
                    LazyColumn(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = Spacing.m)
                    ) {
                        item { actions() }
                        state.sessions?.let { history(it, onOpenSession) }
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.l)) {
                    // Continues the top bar, so the table seems to reach up to the edge of the screen.
                    item { Hero(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)) }
                    item { Column(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.l)) { actions() } }
                    state.sessions?.let { history(it, onOpenSession, Modifier.padding(horizontal = Spacing.m)) }
                }
            }
        }
    }
}

@Composable
private fun Hero(shape: Shape) {
    Column(
        Modifier.fillMaxWidth().background(TableColors.felt, shape)
            .padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.l)
    ) {
        TeamIllustration(Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.home_headline),
            Modifier.padding(top = Spacing.m).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            color = TableColors.content
        )
        Text(
            stringResource(R.string.home_intro),
            Modifier.padding(top = Spacing.xs),
            style = MaterialTheme.typography.bodyLarge,
            color = TableColors.muted
        )
    }
}

@Composable
private fun Actions(isServerAvailable: Boolean, onCreate: () -> Unit, onJoin: () -> Unit) {
    if (!isServerAvailable) {
        Notice(stringResource(R.string.home_no_server), R.drawable.ic_wifi_off)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onCreate, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            ButtonContent(R.drawable.ic_cards, stringResource(R.string.create_title))
        }
        FilledTonalButton(onJoin, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            ButtonContent(R.drawable.ic_group_add, stringResource(R.string.join_title))
        }
    }
}

@Composable
private fun ButtonContent(@DrawableRes icon: Int, text: String) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp))
    Text(text, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
}

private fun LazyListScope.history(sessions: List<Session>, onOpen: (Long) -> Unit, modifier: Modifier = Modifier) {
    item {
        Text(
            stringResource(R.string.history_title),
            modifier.padding(top = Spacing.s, bottom = Spacing.s).semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
    }
    if (sessions.isEmpty()) {
        item {
            Text(
                stringResource(R.string.history_empty),
                modifier,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    items(sessions, key = { it.id }) { session ->
        SessionRow(session, onClick = { onOpen(session.id) }, modifier.padding(vertical = Spacing.xs))
    }
}

@Composable
private fun SessionRow(session: Session, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick,
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.m, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(session.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    formatDate(session.finishedAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                pluralStringResource(R.plurals.points, session.totalPoints, session.totalPoints),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** The top of this screen is dark in both themes. Every other screen follows the theme. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(view, window) {
        val controller = WindowCompat.getInsetsController(window, view)
        val previous = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = previous }
    }
}
