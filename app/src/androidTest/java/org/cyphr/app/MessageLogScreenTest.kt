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
class MessageLogScreenTest {
    private val composePair = createCyphrComposeRule()
    val rule = composePair.first
    @get:Rule val chain = composePair.second

    @Test
    fun messageLogShowsEmptyState() {
        rule.onNodeWithText("Message Log").performClick()
        rule.onNodeWithText("No saved messages").assertIsDisplayed()
    }

    @Test
    fun backFromMessageLog_returnsToHome() {
        rule.onNodeWithText("Message Log").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }
}
