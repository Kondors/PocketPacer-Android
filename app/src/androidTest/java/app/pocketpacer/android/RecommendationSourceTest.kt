package app.pocketpacer.android

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.pocketpacer.android.ui.RecommendationSource
import org.junit.Rule
import org.junit.Test

class RecommendationSourceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cachedLabelAppearsOnlyForReusedRecommendations() {
        val cached = androidx.compose.runtime.mutableStateOf(true)
        compose.setContent { RecommendationSource("On-device AI", cached.value, Color.Green) }
        compose.onNodeWithText("Cached").assertIsDisplayed()
        compose.onNodeWithText("ON-DEVICE AI").assertIsDisplayed()
        compose.runOnIdle { cached.value = false }
        compose.onNodeWithText("Cached").assertDoesNotExist()
        compose.onNodeWithText("ON-DEVICE AI").assertIsDisplayed()
    }
}
