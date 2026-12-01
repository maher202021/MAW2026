package com.serviseyem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun testMainActivityLaunchesWithoutCrash() {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.activityRule.scenario.onActivity { activity ->
            assertNotNull(activity)
        }
        composeRule.onNodeWithTag("yemen_splash_screen").assertIsDisplayed()

        // Advance past YemenSplashScreen auto-dismiss (2200ms + 400ms fadeOut)
        composeRule.mainClock.advanceTimeBy(3000L)
        composeRule.mainClock.advanceTimeByFrame()
    }
}
