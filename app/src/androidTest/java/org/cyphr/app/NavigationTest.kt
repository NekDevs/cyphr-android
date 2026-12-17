package org.cyphr.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
class NavigationTest {
    private val composePair = createCyphrComposeRule()
    val rule = composePair.first
    @get:Rule val chain = composePair.second

    @Test
    fun profiles_backButton_returnsToHome() {
        rule.onAllNodesWithText("Profiles").onFirst().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun contacts_backButton_returnsToHome() {
        rule.onAllNodesWithText("Contacts").onFirst().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun myIdentity_backButton_returnsToHome() {
        rule.onNodeWithText("My Identity").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun transform_backButton_returnsToHome() {
        rule.onNodeWithText("Transform").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun inspect_backButton_returnsToHome() {
        rule.onNodeWithText("Inspect").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun messageLog_backButton_returnsToHome() {
        rule.onAllNodesWithText("Message Log").onFirst().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun settings_backButton_returnsToHome() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }
}
