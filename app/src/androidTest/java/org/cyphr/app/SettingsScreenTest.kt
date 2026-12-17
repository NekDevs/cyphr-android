package org.cyphr.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class SettingsScreenTest {
    private val composePair = createCyphrComposeRule()
    val rule = composePair.first
    @get:Rule val chain = composePair.second

    @Test
    fun settingsShowsBiometricToggle() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Require biometric unlock").assertIsDisplayed()
    }

    @Test
    fun backFromSettings_returnsToHome() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }
}
