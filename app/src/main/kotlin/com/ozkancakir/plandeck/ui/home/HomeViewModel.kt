package com.ozkancakir.plandeck.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ozkancakir.plandeck.domain.Session
import com.ozkancakir.plandeck.domain.SessionHistory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** @property sessions null until the history has been read. */
data class HomeState(val isServerAvailable: Boolean, val sessions: List<Session>? = null)

class HomeViewModel(isServerAvailable: Boolean, history: SessionHistory) : ViewModel() {
    val state: StateFlow<HomeState> = history.sessions
        .map { HomeState(isServerAvailable, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState(isServerAvailable))
}
