package com.ozkancakir.plandeck

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ozkancakir.plandeck.ui.settings.AppLanguage
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Starts the real app with its real container, without a Firebase configuration, on the oldest and newest Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 37])
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app starts and keeps the screen and the setting when it is recreated`() {
        compose.onNodeWithText(compose.activity.getString(R.string.app_name)).assertIsDisplayed()

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.settings_title)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.theme_dark)).performClick()
        compose.waitUntil(COLD_START_MILLIS) { isDarkSelected() }

        compose.activityRule.scenario.recreate()
        compose.waitUntil(COLD_START_MILLIS) { isDarkSelected() }
    }

    /** Only for versions before Android 13. From then on the system applies the language, which Robolectric does not do. */
    @Test
    @Config(sdk = [26])
    fun `app switches to the chosen language`() {
        val english = compose.activity.getString(R.string.home_headline)
        compose.runOnUiThread { AppLanguage.apply(AppLanguage.Turkish) }
        compose.waitUntil(COLD_START_MILLIS) { compose.activity.resources.configuration.locales[0].language == "tr" }
        assertNotEquals(english, compose.activity.getString(R.string.home_headline))
        compose.onNodeWithText(compose.activity.getString(R.string.home_headline)).assertExists()
    }

    @Test
    fun `a build without a server says so and offers no rooms`() {
        compose.onNodeWithText(compose.activity.getString(R.string.home_no_server)).assertExists()
        compose.onNodeWithText(compose.activity.getString(R.string.create_title)).assertDoesNotExist()
    }

    private fun isDarkSelected() = runCatching {
        compose.onNodeWithText(compose.activity.getString(R.string.theme_dark)).assertIsSelected()
    }.isSuccess

    private companion object {
        /** Real storage in the first test of a run needs several seconds on a slow machine. A wait ends when it is met. */
        const val COLD_START_MILLIS = 60_000L
    }
}
