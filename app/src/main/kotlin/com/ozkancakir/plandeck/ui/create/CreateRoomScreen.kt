package com.ozkancakir.plandeck.ui.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomLimits
import com.ozkancakir.plandeck.domain.excessStories
import com.ozkancakir.plandeck.ui.components.FormField
import com.ozkancakir.plandeck.ui.components.FormSubmitBar
import com.ozkancakir.plandeck.ui.components.NameField
import com.ozkancakir.plandeck.ui.components.PasscodeField
import com.ozkancakir.plandeck.ui.components.ScreenTopBar
import com.ozkancakir.plandeck.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun CreateRoomScreen(
    form: CreateRoomForm,
    isBusy: Boolean,
    failure: RoomFailure?,
    onEdit: (CreateRoomForm.() -> CreateRoomForm) -> Unit,
    onAddStories: () -> Unit,
    onRemoveStory: (Int) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun submit() {
        onSubmit()
        // The button is always visible, but the field that needs attention may not be.
        val incompleteItem = if (form.areFieldsComplete) STORY_INPUT_ITEM else FIELDS_ITEM
        if (!form.isComplete) scope.launch { listState.animateScrollToItem(incompleteItem) }
    }

    Scaffold(
        topBar = { ScreenTopBar(stringResource(R.string.create_title), onBack) },
        bottomBar = { FormSubmitBar(stringResource(R.string.create_submit), isBusy, failure, ::submit) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = listState,
            contentPadding = PaddingValues(Spacing.m),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { RoomFields(form, onEdit) }
            item { StoryInput(form, onEdit, onAddStories) }
            itemsIndexed(form.stories) { index, story ->
                StoryRow(index + 1, story, onRemove = { onRemoveStory(index) })
            }
        }
    }
}

private const val FIELDS_ITEM = 0
private const val STORY_INPUT_ITEM = 1

private fun Modifier.formWidth() = widthIn(max = Spacing.maxContentWidth).fillMaxWidth()

@Composable
private fun RoomFields(form: CreateRoomForm, onEdit: (CreateRoomForm.() -> CreateRoomForm) -> Unit) {
    Column(Modifier.formWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        NameField(form.name, { onEdit { copy(name = it) } }, form.isNameMissing)
        FormField(
            value = form.title,
            onValueChange = { onEdit { copy(title = it.take(RoomLimits.TITLE_LENGTH)) } },
            label = stringResource(R.string.field_title),
            hint = stringResource(R.string.field_title_hint),
            error = stringResource(R.string.error_title).takeIf { form.isTitleMissing },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )
        PasscodeField(
            value = form.passcode,
            onValueChange = { onEdit { copy(passcode = it) } },
            hint = stringResource(R.string.field_passcode_create_hint),
            imeAction = ImeAction.Next
        )
    }
}

@Composable
private fun StoryInput(form: CreateRoomForm, onEdit: (CreateRoomForm.() -> CreateRoomForm) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.formWidth().padding(top = Spacing.l, bottom = Spacing.s)) {
        Text(
            stringResource(R.string.stories_count, form.stories.size),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        StoryTextField(
            value = form.storyInput,
            onValueChange = { onEdit { copy(storyInput = it) } },
            onAdd = onAdd,
            storyCount = form.stories.size,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
            error = stringResource(R.string.error_stories).takeIf { form.areStoriesMissing }
        )
    }
}

/**
 * Accepts one story per line, so a list can be pasted from an issue tracker.
 *
 * @param storyCount stories that are already in the list.
 */
@Composable
fun StoryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit,
    storyCount: Int,
    modifier: Modifier = Modifier,
    error: String? = null,
    isBusy: Boolean = false
) {
    val excess = excessStories(storyCount, value)
    val problem = if (excess > 0) {
        pluralStringResource(R.plurals.error_too_many_stories, excess, excess, RoomLimits.STORY_COUNT)
    } else {
        error
    }
    val hint = if (storyCount >= RoomLimits.STORY_COUNT) {
        stringResource(R.string.stories_full, RoomLimits.STORY_COUNT)
    } else {
        stringResource(R.string.field_stories_hint)
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(stringResource(R.string.field_stories)) },
        supportingText = {
            Text(problem ?: hint, Modifier.semantics { if (problem != null) liveRegion = LiveRegionMode.Polite })
        },
        isError = problem != null,
        shape = MaterialTheme.shapes.medium,
        maxLines = 6,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        trailingIcon = {
            IconButton(onAdd, enabled = value.isNotBlank() && excess == 0 && !isBusy) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.action_add_stories))
            }
        }
    )
}

@Composable
private fun StoryRow(number: Int, story: String, onRemove: () -> Unit) {
    Surface(
        Modifier.formWidth().padding(vertical = Spacing.xs),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(Modifier.padding(start = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Text(
                number.toString(),
                Modifier.widthIn(min = 28.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(story, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
            IconButton(onRemove) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    stringResource(R.string.action_remove_story, story),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
