package org.cyphr.app

import android.content.Context
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class SkipOnboardingRule : TestWatcher() {
    override fun starting(description: Description) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (!AppSettings.isOnboardingCompleted(context)) {
            AppSettings.setOnboardingCompleted(context, true)
        }
    }
}

fun createCyphrComposeRule(): Pair<AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>, TestRule> {
    val composeRule = createAndroidComposeRule<MainActivity>()
    val chain = RuleChain.outerRule(SkipOnboardingRule()).around(composeRule)
    return composeRule to chain
}
