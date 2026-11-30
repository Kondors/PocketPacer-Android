package app.pocketpacer.android

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.pocketpacer.android.plan.*
import app.pocketpacer.android.ui.RestDayRequest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RestDayRequestTest {
    @get:Rule val compose = createComposeRule()
    private fun plan(concerns: List<String> = emptyList()) = Plan(SessionType.REST, 0.0, "Planned rest.",
        Stats(20.0, 40.0, 44.0, 40.0, 20.0, null, null, null, null, null, null, null, null, concerns, emptyList()),
        SessionType.entries.associateWith { it.label }, 360.0, Slot.MORNING, 7)

    @Test fun runAnywayOnlySubmitsARequestAndExplainsTheNextStep() {
        var requests = 0
        compose.setContent { Column { RestDayRequest(plan(), CheckIn.GREAT, null, "", false, false, { requests++ }) } }
        compose.onNodeWithText("Run anyway").performClick()
        compose.runOnIdle { assertEquals(1, requests) }
        compose.onNodeWithText("Adds a request to your note.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("AI can decline", substring = true).assertIsDisplayed()
    }

    @Test fun reducedRecoveryExplainsWhyRequestCannotBypassRest() {
        compose.setContent { Column { RestDayRequest(plan(listOf("HRV is BELOW baseline.")), CheckIn.GREAT, null, "I want to run.", false, false, {}) } }
        compose.onNodeWithText("Today stays a rest day because your HRV is below your baseline.").assertIsDisplayed()
    }

    @Test fun logicModeDoesNotPromiseAnAIRecommendation() {
        compose.setContent { Column { RestDayRequest(plan(), CheckIn.OK, null, "", true, false, {}) } }
        compose.onNodeWithText("logic-based fallback keeps the rest day", substring = true).assertIsDisplayed()
    }
}
