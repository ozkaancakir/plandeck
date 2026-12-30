package com.ozkancakir.plandeck.ui.join

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import com.ozkancakir.plandeck.domain.JoinRequest
import com.ozkancakir.plandeck.domain.RoomCode
import com.ozkancakir.plandeck.domain.RoomException
import com.ozkancakir.plandeck.domain.RoomFailure
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.SettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class JoinRoomForm(
    val name: String = "",
    val code: String = "",
    val passcode: String = "",
    val showErrors: Boolean = false
) {
    val isNameMissing: Boolean get() = showErrors && name.isBlank()
    val isCodeInvalid: Boolean get() = showErrors && !RoomCode.isValid(code)
    val isComplete: Boolean get() = name.isNotBlank() && RoomCode.isValid(code)
}

class JoinRoomViewModel(
    private val rooms: RoomRepository,
    private val settings: SettingsStore,
    savedState: SavedStateHandle
) : ViewModel() {
    private var savedForm by savedState.saved { JoinRoomForm() }

    var form by mutableStateOf(savedForm)
        private set
    var isBusy by mutableStateOf(false)
        private set
    var failure by mutableStateOf<RoomFailure?>(null)
        private set
    var joinedCode by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            val lastName = settings.settings.first().displayName
            if (form.name.isEmpty()) edit { copy(name = lastName) }
        }
    }

    fun edit(change: JoinRoomForm.() -> JoinRoomForm) {
        form = form.change().let { it.copy(code = RoomCode.normalize(it.code)) }
        savedForm = form
    }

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
                rooms.join(JoinRequest(name, form.code, form.passcode))
                joinedCode = form.code
            } catch (e: RoomException) {
                failure = e.failure
            } finally {
                isBusy = false
            }
        }
    }

    fun onNavigated() {
        joinedCode = null
    }
}
