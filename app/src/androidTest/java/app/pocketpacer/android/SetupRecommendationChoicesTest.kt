package app.pocketpacer.android

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.pocketpacer.android.ui.SetupRecommendationChoices
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SetupRecommendationChoicesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun unverifiedLocalCannotBeSelectedButCloudConsentCan() {
        var selected: Pair<Boolean, Boolean>? = null
        compose.setContent { Column { SetupRecommendationChoices(false, true) { logic, cloud -> selected = logic to cloud } } }
        compose.onNodeWithText("Use Local AI").assertIsNotEnabled()
        compose.onNodeWithText("Allow Cloud AI fallback").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(false to true, selected) }
    }

    @Test fun cloudCanBeAllowedForLaterRetryWhenInitialAccessCheckFailed() {
        var selected: Pair<Boolean, Boolean>? = null
        compose.setContent { Column { SetupRecommendationChoices(false, false) { logic, cloud -> selected = logic to cloud } } }
        compose.onNodeWithText("Cloud access is not verified yet.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Allow Cloud AI fallback").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(false to true, selected) }
    }

    @Test fun logicFallbackDoesNotEnableCloud() {
        var selected: Pair<Boolean, Boolean>? = null
        compose.setContent { Column { SetupRecommendationChoices(false, false) { logic, cloud -> selected = logic to cloud } } }
        compose.onNodeWithText("Use logic-based fallback").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(true to false, selected) }
    }

    @Test fun verifiedLocalRemainsSelectableAlongsideCloud() {
        var selected: Pair<Boolean, Boolean>? = null
        compose.setContent { Column { SetupRecommendationChoices(true, true) { logic, cloud -> selected = logic to cloud } } }
        compose.onNodeWithText("Use Local AI").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(false to false, selected) }
        compose.onNodeWithText("Allow Cloud AI fallback").assertIsEnabled()
    }
}
