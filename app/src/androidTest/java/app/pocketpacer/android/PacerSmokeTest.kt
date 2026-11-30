package app.pocketpacer.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString

class PacerSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun weatherCitySearchIsAccessibleAlongsideToneInTopOptions() {
        compose.onNodeWithContentDescription("AI recommendation options").performClick()
        compose.onNodeWithText("Weather location").assertIsDisplayed()
        compose.onNodeWithTag("tone-selector").assertIsDisplayed()
        compose.onNodeWithText("Find city").assertIsNotEnabled()
        compose.onNodeWithTag("weather-city-query").performTextReplacement("Ri")
        compose.onNodeWithText("Find city").assertIsEnabled()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Connect", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Your data. Your call.").assertIsDisplayed()
    }

    @Test fun toneSelectionPersistsAcrossActivityRecreation() {
        compose.onNodeWithContentDescription("AI recommendation options").performClick()
        compose.onNodeWithTag("tone-selector").performClick()
        compose.onNodeWithText("Firm").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithContentDescription("AI recommendation options").performClick()
        compose.onNodeWithTag("tone-selector").assertTextContains("Firm")
        compose.onNodeWithTag("tone-selector").performClick()
        compose.onNodeWithContentDescription("Selected").assertExists()
        compose.onNodeWithText("Matter-of-fact").performClick()
    }

    @Test fun navigateNativeScreens() {
        compose.onNodeWithText("Find your pace.").assertIsDisplayed()
        compose.onNodeWithText("Evening").performClick()
        compose.onNodeWithText("Data", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Your training.").assertIsDisplayed()
        compose.onNodeWithText("Activities").performClick()
        compose.onNodeWithText("Connect", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Your data. Your call.").assertIsDisplayed()
        compose.onNodeWithText("Today", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Find your pace.").assertIsDisplayed()
    }

    @Test fun adjustmentShowsHonestOfflineSource() {
        org.junit.Assume.assumeTrue(!BuildConfig.FIREBASE_CONFIGURED)
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Adjust today's run"))
        compose.waitUntil(25000) {
            compose.onAllNodes(hasText("Adjust today's run") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Adjust today's run").performClick()
        compose.onNodeWithText("Keep it on-device").performClick()
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("YOUR ADJUSTED SESSION"))
        compose.onNodeWithText("YOUR ADJUSTED SESSION").assertIsDisplayed()
        compose.onNodeWithText("Offline recommendation · no AI used").performScrollTo().assertIsDisplayed()
    }

    @Test fun garminKeyIsClearedAfterInvalidInputAndNeverSavedAcrossScreens() {
        compose.onNodeWithText("Connect", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("connect-list").performScrollToNode(hasTestTag("garmin-key"))
        compose.onNodeWithTag("garmin-key").performTextInput("GCDC_…")
        compose.onNodeWithTag("connect-list").performScrollToNode(hasText("Connect and import"))
        compose.onNodeWithText("Connect and import").performClick()
        compose.waitUntil(5000) { compose.onAllNodes(hasText("Copy the complete personal API key", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("garmin-key").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Today", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Connect", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("connect-list").performScrollToNode(hasTestTag("garmin-key"))
        compose.onNodeWithTag("garmin-key").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Connect and import").assertIsNotEnabled()
    }

    @Test fun emulatorOnDeviceCheckReportsPhysicalDeviceRequirement() {
        org.junit.Assume.assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        org.junit.Assume.assumeTrue(android.os.Build.HARDWARE in setOf("goldfish", "ranchu"))
        compose.onNodeWithText("Connect", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("connect-list").performScrollToNode(hasText("Test on-device AI"))
        compose.onNodeWithText("Test on-device AI").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodes(hasText("this Android emulator cannot run Gemini Nano", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Test on-device AI").assertIsEnabled()
    }
}
