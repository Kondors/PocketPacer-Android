package app.pocketpacer.android.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class SetupAiOptionsTest {
    @Test fun failedLocalInferenceStillFindsCloud() = runBlocking {
        val result = checkSetupAiOptions({ throw IllegalStateException("model present but cannot infer") }, { true })
        assertFalse(result.localReady)
        assertTrue(result.cloudReady)
    }

    @Test fun successfulLocalInferenceDoesNotSkipCloudCheck() = runBlocking {
        var cloudChecked = false
        val result = checkSetupAiOptions({ true }, { cloudChecked = true; true })
        assertTrue(cloudChecked)
        assertTrue(result.localReady)
        assertTrue(result.cloudReady)
    }

    @Test fun localUnavailableAndCloudUnauthorizedLeaveLogicFallback() = runBlocking {
        val result = checkSetupAiOptions({ false }, { false })
        assertFalse(result.localReady)
        assertFalse(result.cloudReady)
    }

    @Test fun localTimeoutStillChecksCloud() = runBlocking {
        val result = checkSetupAiOptions({ withTimeout(1) { awaitCancellation() } }, { true })
        assertFalse(result.localReady)
        assertTrue(result.cloudReady)
    }

    @Test fun cloudFailureDoesNotHideVerifiedLocalInference() = runBlocking {
        val result = checkSetupAiOptions({ true }, { throw IllegalStateException("network") })
        assertTrue(result.localReady)
        assertFalse(result.cloudReady)
    }

    @Test fun retryCanRecoverCloudWithoutChangingLocalResult() = runBlocking {
        assertFalse(checkSetupAiOptions({ false }, { false }).cloudReady)
        val retry = checkSetupAiOptions({ false }, { true })
        assertFalse(retry.localReady)
        assertTrue(retry.cloudReady)
    }

    @Test fun cancellationStopsBothChecks() = runBlocking {
        var cloudChecked = false
        val cancelled = CancellationException()
        val result = runCatching {
            checkSetupAiOptions({ throw cancelled }, { cloudChecked = true; true })
        }
        assertSame(cancelled, result.exceptionOrNull())
        assertFalse(cloudChecked)
    }
}
