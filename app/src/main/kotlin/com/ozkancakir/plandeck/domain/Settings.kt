package com.ozkancakir.plandeck.domain

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { System, Light, Dark }

data class Settings(val themeMode: ThemeMode = ThemeMode.System, val displayName: String = "")

interface SettingsStore {
    val settings: Flow<Settings>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDisplayName(name: String)
}
