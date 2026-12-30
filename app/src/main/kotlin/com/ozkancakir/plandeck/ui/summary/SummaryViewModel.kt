package com.ozkancakir.plandeck.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.domain.SessionHistory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SummaryViewModel(private val sessionId: Long, private val history: SessionHistory) : ViewModel() {
    /** Null until the session has been read. */
    val session: StateFlow<Session?> =
        history.session(sessionId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            history.delete(sessionId)
            onDeleted()
        }
    }
}
