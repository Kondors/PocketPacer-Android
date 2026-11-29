package app.pocketpacer.android.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class SetupAiOptions(val localReady: Boolean, val cloudReady: Boolean)

// Model presence is not proof of inference. Both probes run independently, and a
// transient failure must not prevent the user from seeing the other choices.
internal suspend fun checkSetupAiOptions(
    verifyLocalInference: suspend () -> Boolean,
    verifyCloudAccess: suspend () -> Boolean,
): SetupAiOptions {
    suspend fun probe(check: suspend () -> Boolean): Boolean = try {
        check()
    } catch (_: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        false
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
        false
    }
    val localReady = probe(verifyLocalInference)
    val cloudReady = probe(verifyCloudAccess)
    return SetupAiOptions(localReady, cloudReady)
}
