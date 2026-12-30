package com.ozkancakir.plandeck.ui.create

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import com.ozkancakir.plandeck.domain.NewRoom
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.SettingsStore
import com.ozkancakir.plandeck.domain.excessStories
import com.ozkancakir.plandeck.domain.parseStories
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class CreateRoomForm(
    val name: String = "",
    val title: String = "",
    val passcode: String = "",
    val storyInput: String = "",
    val stories: List<String> = emptyList(),
    val showErrors: Boolean = false
) {
    /** Text that was typed but not added yet counts as well, so nothing is lost on submit. */
    val allStories: List<String> get() = stories + parseStories(storyInput)
    private val hasExcessStories: Boolean get() = excessStories(stories.size, storyInput) > 0
    val isNameMissing: Boolean get() = showErrors && name.isBlank()
    val isTitleMissing: Boolean get() = showErrors && title.isBlank()
    val areStoriesMissing: Boolean get() = showErrors && allStories.isEmpty()
    val areStoriesComplete: Boolean get() = allStories.isNotEmpty() && !hasExcessStories
    val areFieldsComplete: Boolean get() = name.isNotBlank() && title.isNotBlank()
    val isComplete: Boolean get() = areFieldsComplete && areStoriesComplete
}

class CreateRoomViewModel(
    private val rooms: RoomRepository,
    private val settings: SettingsStore,
    savedState: SavedStateHandle
) : ViewModel() {
    private var savedForm by savedState.saved { CreateRoomForm() }

    var form by mutableStateOf(savedForm)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var failure by mutableStateOf<RoomFailure?>(null)
        private set
    var createdCode by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            val lastName = settings.settings.first().displayName
            if (form.name.isEmpty()) edit { copy(name = lastName) }
        }
    }

    fun edit(change: CreateRoomForm.() -> CreateRoomForm) {
        form = form.change()
        savedForm = form
    }

    fun addStories() {
        if (form.areStoriesComplete) edit { copy(stories = allStories, storyInput = "") }
    }

    fun removeStory(index: Int) = edit { copy(stories = stories.filterIndexed { i, _ -> i != index }) }

    fun submit() {
        if (isBusy) return
        edit { copy(showErrors = true) }
        failure = null
        if (!form.isComplete) return
        isBusy = true
        viewModelScope.launch {
            try {
                val name = form.name.trim()
                settings.setDisplayName(name)
                createdCode = rooms.create(NewRoom(name, form.title.trim(), form.passcode, form.allStories))
            } catch (e: RoomException) {
                failure = e.failure
            } finally {
                isBusy = false
            }
        }
    }

    fun onNavigated() {
        createdCode = null
    }
}
