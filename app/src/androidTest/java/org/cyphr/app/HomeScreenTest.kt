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
class HomeScreenTest {
    private val composePair = createCyphrComposeRule()
    val rule = composePair.first
    @get:Rule val chain = composePair.second

    @Test
    fun heroSectionShowsAppName() {
        rule.onNodeWithText("Cyphr").assertIsDisplayed()
    }

    @Test
    fun tappingProfiles_navigatesToProfiles() {
        rule.onAllNodesWithText("Profiles").onFirst().performClick()
        rule.onNodeWithText("Active profile").assertIsDisplayed()
    }

    @Test
    fun tappingMyIdentity_navigatesToMyIdentity() {
        rule.onNodeWithText("My Identity").performClick()
        rule.onNodeWithText("Your public key fingerprint").assertIsDisplayed()
    }

    @Test
    fun tappingContacts_navigatesToContacts() {
        rule.onAllNodesWithText("Contacts").onFirst().performClick()
        rule.onNodeWithText("Add a contact").assertIsDisplayed()
    }

    @Test
    fun tappingTransform_navigatesToTransform() {
        rule.onNodeWithText("Transform").performClick()
        rule.onNodeWithText("Transform text").assertIsDisplayed()
    }

    @Test
    fun tappingInspect_navigatesToInspect() {
        rule.onNodeWithText("Inspect").performClick()
        rule.onNodeWithText("Inspect payload").assertIsDisplayed()
    }

    @Test
    fun tappingMessageLog_navigatesToMessageLog() {
        rule.onAllNodesWithText("Message Log").onFirst().performClick()
        rule.onNodeWithText("Message log").assertIsDisplayed()
    }

    @Test
    fun tappingSettings_navigatesToSettings() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Require biometric unlock").assertIsDisplayed()
    }
}
