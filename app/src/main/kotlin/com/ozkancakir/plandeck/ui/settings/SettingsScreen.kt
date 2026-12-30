package com.ozkancakir.plandeck.ui.settings

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.ozkancakir.plandeck.R
import com.ozkancakir.plandeck.domain.ThemeMode
import com.ozkancakir.plandeck.ui.components.ScreenTopBar
import com.ozkancakir.plandeck.ui.theme.Spacing

/** Languages offered in the app. Language names are written in their own language and not translated. */
enum class AppLanguage(val tag: String, @StringRes val label: Int) {
    System("", R.string.language_system),
    English("en", R.string.language_english),
    Turkish("tr", R.string.language_turkish)
    ;

    companion object {
        /** The activity is recreated after a change, so this does not have to be observed. */
        fun current(): AppLanguage {
            val tag = AppCompatDelegate.getApplicationLocales()[0]?.language
            return entries.find { it.tag == tag } ?: System
        }

        fun apply(language: AppLanguage) =
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }
}

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    language: AppLanguage,
    version: String,
    onThemeMode: (ThemeMode) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(topBar = { ScreenTopBar(stringResource(R.string.settings_title), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = Spacing.maxContentWidth).fillMaxWidth()) {
                ChoiceGroup(R.string.settings_theme, ThemeMode.entries, themeMode, { it.label }, onThemeMode)
                ChoiceGroup(R.string.settings_language, AppLanguage.entries, language, { it.label }, onLanguage)
                Text(
                    stringResource(R.string.settings_privacy),
                    Modifier.padding(start = Spacing.m, end = Spacing.m, top = Spacing.l),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.settings_version, stringResource(R.string.app_name), version),
                    Modifier.padding(Spacing.m),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun <T> ChoiceGroup(
    @StringRes title: Int,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit
) {
    Text(
        stringResource(title),
        Modifier.padding(start = Spacing.m, end = Spacing.m, top = Spacing.l, bottom = Spacing.xs).semantics {
            heading()
        },
        style = MaterialTheme.typography.titleMedium
    )
    Surface(
        Modifier.padding(horizontal = Spacing.m),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.selectableGroup().padding(vertical = Spacing.s)) {
            options.forEach { option ->
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(option == selected, role = Role.RadioButton) { onSelect(option) }
                        .heightIn(min = 48.dp).padding(horizontal = Spacing.m),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = option == selected, onClick = null)
                    Text(
                        stringResource(label(option)),
                        Modifier.padding(start = Spacing.m),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@get:StringRes
private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.System -> R.string.theme_system
        ThemeMode.Light -> R.string.theme_light
        ThemeMode.Dark -> R.string.theme_dark
    }
