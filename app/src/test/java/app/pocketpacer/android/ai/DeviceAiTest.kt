package app.pocketpacer.android.ai

import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.mlkit.genai.common.GenAiException
import org.junit.Assert.*
import org.junit.Test

@OptIn(PublicPreviewAPI::class)
class DeviceAiTest {
    @Test fun localOnlyUsesStableAndCannotFallBackToCloud() {
        val config = AiCoach.onDeviceConfig(false)
        assertEquals(OnDeviceModelOption.STABLE, config.modelOption)
        assertEquals(InferenceMode.ONLY_ON_DEVICE, config.mode)
        assertEquals(false, config.enableThinking)
        assertTrue(config.maxOutputTokens!! >= 512)
    }

    @Test fun consentStillPrefersTheStableDeviceModel() {
        val config = AiCoach.onDeviceConfig(true)
        assertEquals(OnDeviceModelOption.STABLE, config.modelOption)
        assertEquals(InferenceMode.PREFER_ON_DEVICE, config.mode)
    }

    @Test fun wrappedAicoreErrorsGiveActionsWithoutLeakingMessages() {
        val privateMessage = "PRIVATE_NOTE PRIVATE_API_KEY PRIVATE_ACTIVITY"
        val error = IllegalStateException(privateMessage, GenAiException(Exception(privateMessage), GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE))
        val diagnostic = DeviceAiDiagnostics.describe(error)
        assertTrue(diagnostic.contains("storage"))
        assertTrue(diagnostic.contains("MLKIT_501"))
        assertFalse(diagnostic.contains("PRIVATE_"))
    }

    @Test fun updateAndForegroundFailuresAreActionable() {
        assertTrue(DeviceAiDiagnostics.forCode(GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE).contains("Update Android AICore"))
        assertTrue(DeviceAiDiagnostics.forCode(GenAiException.ErrorCode.BACKGROUND_USE_BLOCKED).contains("foreground"))
        assertTrue(DeviceAiDiagnostics.forCode(GenAiException.ErrorCode.BUSY).contains("Wait"))
        assertTrue(DeviceAiDiagnostics.forCode(GenAiException.ErrorCode.NOT_AVAILABLE).contains("stable model"))
    }

    @Test fun validationAndUnknownFailuresNeverEchoInputText() {
        assertTrue(DeviceAiDiagnostics.describe(IllegalArgumentException("PRIVATE_NOTE")).contains("RESPONSE_VALIDATION"))
        val diagnostic = DeviceAiDiagnostics.describe(IllegalStateException("PRIVATE_NOTE PRIVATE_TOKEN"))
        assertTrue(diagnostic.contains("IllegalStateException"))
        assertFalse(diagnostic.contains("PRIVATE_"))
    }
}
