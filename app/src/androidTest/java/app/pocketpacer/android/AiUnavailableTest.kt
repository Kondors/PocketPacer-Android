package app.pocketpacer.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.pocketpacer.android.ui.AiUnavailableDialog
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AiUnavailableTest {
    @get:Rule val compose = createComposeRule()

    @Test fun failureExplainsOfflineResultAndOffersRetryWithOptionalDiagnostics() {
        var retried = false
        compose.setContent {
            AiUnavailableDialog(
                "Firebase App Check could not obtain a token. Diagnostic: APP_CHECK_TOKEN_FAILED. This recommendation uses offline safety rules.",
                cloudAllowed = true,
                onRetry = { retried = true }, onDismiss = {})
        }
        compose.onNodeWithText("AI is not available").assertIsDisplayed()
        compose.onNodeWithText("Firebase App Check could not obtain a token.").assertIsDisplayed()
        compose.onNodeWithText("Local AI and Cloud AI are currently unavailable on this device.").assertIsDisplayed()
        compose.onNodeWithText("Use logic-based fallback").assertIsDisplayed()
        compose.onNodeWithText("APP_CHECK_TOKEN_FAILED.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Show details").performClick()
        compose.onNodeWithText("APP_CHECK_TOKEN_FAILED.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Retry AI").performClick()
        compose.runOnIdle { assertTrue(retried) }
    }

    @Test fun disabledCloudIsExplainedAndFallbackCanBeAccepted() {
        var dismissed = false
        compose.setContent {
            AiUnavailableDialog("The local model is unavailable.", cloudAllowed = false,
                onRetry = {}, onDismiss = { dismissed = true })
        }
        compose.onNodeWithText("Local AI is currently unavailable on this device. Cloud AI is turned off.").assertIsDisplayed()
        compose.onNodeWithText("Use logic-based fallback").performClick()
        compose.runOnIdle { assertTrue(dismissed) }
    }

    @Test fun rejectedAiResponseIsNotReportedAsUnavailable() {
        compose.setContent {
            AiUnavailableDialog("The AI answered, but its recommendation didn't pass the app's format or safety checks after a retry. Diagnostic: INVALID_JSON.",
                cloudAllowed = false, responseRejected = true, onRetry = {}, onDismiss = {})
        }
        compose.onNodeWithText("AI response could not be used").assertIsDisplayed()
        compose.onNodeWithText("AI responded, but the recommendation could not be validated.").assertIsDisplayed()
        compose.onNodeWithText("Local AI is currently unavailable on this device. Cloud AI is turned off.").assertDoesNotExist()
    }
}
