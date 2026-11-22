package app.pocketpacer.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class PacerSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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
        org.junit.Assume.assumeTrue(BuildConfig.FIREBASE_APP_ID.isBlank())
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
}
