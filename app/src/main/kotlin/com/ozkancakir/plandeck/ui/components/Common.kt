package com.ozkancakir.plandeck.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, Modifier.semantics { heading() }) },
        navigationIcon = { ActionIcon(R.drawable.ic_arrow_back, R.string.action_back, onBack) },
        actions = actions
    )
}

@Composable
fun ActionIcon(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier) { Icon(painterResource(icon), contentDescription = stringResource(label)) }
}

/** The main action of a screen, always reachable above the keyboard and the navigation bar. */
@Composable
fun BottomActions(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                Modifier.widthIn(max = Spacing.maxContentWidth).fillMaxWidth().padding(Spacing.m, 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/** A button that shows progress and ignores further taps while [isBusy]. */
@Composable
fun SubmitButton(
    text: String,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val busyDescription = stringResource(R.string.state_working)
    Button(onClick, modifier, enabled = enabled && !isBusy) {
        if (isBusy) {
            CircularProgressIndicator(
                Modifier.size(20.dp).semantics { contentDescription = busyDescription },
                strokeWidth = 2.dp
            )
        } else {
            Text(text, textAlign = TextAlign.Center)
        }
    }
}

/** The submit button of a form. A failure appears right above it, where it is visible from any scroll position. */
@Composable
fun FormSubmitBar(text: String, isBusy: Boolean, failure: RoomFailure?, onSubmit: () -> Unit) = BottomActions {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (failure != null) FailureNotice(failure)
        SubmitButton(text, isBusy, onSubmit, Modifier.fillMaxWidth().heightIn(min = Spacing.actionHeight))
    }
}

/** An inline message with an optional action below the text. Screen readers announce it when it appears. */
@Composable
fun Notice(
    text: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = color,
        contentColor = contentColor
    ) {
        Row(Modifier.padding(Spacing.m, 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                action?.invoke()
            }
        }
    }
}

/** A centered message for screens that have nothing else to show. */
@Composable
fun FullScreenMessage(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier.fillMaxSize().padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isLoading) CircularProgressIndicator()
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text,
            Modifier.widthIn(max = 400.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        action?.invoke()
    }
}

/** Reports why a request failed. */
@Composable
fun FailureNotice(failure: RoomFailure, modifier: Modifier = Modifier) {
    val isConnectionProblem = failure == RoomFailure.Offline || failure == RoomFailure.Unavailable
    Notice(
        text = stringResource(failure.message),
        icon = if (isConnectionProblem) R.drawable.ic_wifi_off else R.drawable.ic_error,
        modifier = modifier,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    )
}

@get:StringRes
val RoomFailure.message: Int
    get() = when (this) {
        RoomFailure.Offline -> R.string.failure_offline
        RoomFailure.JoinRejected -> R.string.failure_join_rejected
        RoomFailure.NotAllowed -> R.string.failure_not_allowed
        RoomFailure.Unavailable -> R.string.failure_unavailable
    }
