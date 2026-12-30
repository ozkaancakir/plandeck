package com.ozkancakir.plandeck

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.ui.AppNavHost
import com.ozkancakir.plandeck.ui.theme.PlanDeckTheme
import com.ozkancakir.plandeck.ui.theme.isDark
import kotlinx.coroutines.launch

/** AppCompatActivity is needed for the in-app language setting on Android 12 and older. */
class MainActivity : AppCompatActivity() {
    private var settings by mutableStateOf<Settings?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Waiting for the settings avoids a flash of the wrong theme.
        installSplashScreen().setKeepOnScreenCondition { settings == null }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as PlanDeckApplication).container
        lifecycleScope.launch { container.settings.settings.collect { settings = it } }
        setContent { settings?.let { App(container, it) } }
    }

    @Composable
    private fun App(container: AppContainer, settings: Settings) {
        val dark = isDark(settings.themeMode)
        DisposableEffect(dark) {
            val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose {}
        }
        PlanDeckTheme(dark) { AppNavHost(container, settings) }
    }
}
