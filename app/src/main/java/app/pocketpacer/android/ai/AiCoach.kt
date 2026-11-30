package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.*
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.resume
import com.google.firebase.ai.ai
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.type.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import android.os.Build
import app.pocketpacer.android.BuildConfig
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

class AiCoach {
    private val localPipeline = LocalSessionPipeline()
    val configured get() = FirebaseApp.getApps(appContext).isNotEmpty()

    suspend fun cloudAccessReady(): Boolean {
        if (!configured) return false
        if (!BuildConfig.DEBUG && BuildConfig.RECAPTCHA_SITE_KEY.isBlank()) return false
        return suspendCancellableCoroutine { continuation ->
            FirebaseAppCheck.getInstance().getAppCheckToken(false).addOnCompleteListener { task ->
                if (continuation.isActive) continuation.resume(task.isSuccessful && task.result.token.isNotBlank())
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun deviceAvailability(): String {
        if (!configured) return "Local AI needs Firebase configuration. Logic-based fallback is available."
        if (isEmulator()) return "On-device AI unavailable on this emulator. Logic-based fallback is available."
        val extension = model().onDeviceExtension ?: return "On-device AI unavailable. Logic-based fallback is available."
        return when (extension.checkStatus()) {
            OnDeviceModelStatus.AVAILABLE -> "On-device AI ready. Run the device test to verify inference."
            OnDeviceModelStatus.DOWNLOADABLE -> "Model download required. Use Check / download below."
            OnDeviceModelStatus.DOWNLOADING -> "Model download in progress."
            OnDeviceModelStatus.UNAVAILABLE -> "On-device AI unavailable. Logic-based fallback is available."
            else -> "On-device AI status is unknown. You can use logic-based fallback."
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun prepareDevice(update: (String) -> Unit) {
        if (!configured) { update("Add this Android app's Firebase configuration before preparing AI. Offline planning is ready."); return }
        if (isEmulator()) { update(EMULATOR_MESSAGE); return }
        val extension = model().onDeviceExtension ?: run { update("The on-device SDK isn't available. Reinstall the latest Pocket Pacer build."); return }
        suspend fun ready() {
            val name = runCatching { extension.getModelName() }.getOrNull()
                ?.takeIf { it.matches(Regex("[A-Za-z0-9._ -]{1,80}")) } ?: "AICore model"
            update("Ready: $name (stable). Tap Test on-device AI to verify local inference.")
        }
        when (extension.checkStatus()) {
            OnDeviceModelStatus.AVAILABLE -> ready()
            OnDeviceModelStatus.UNAVAILABLE -> update(UNAVAILABLE_MESSAGE)
            OnDeviceModelStatus.DOWNLOADING -> update("AICore is downloading the stable model. Let it finish on Wi-Fi, then check again.")
            OnDeviceModelStatus.DOWNLOADABLE -> extension.download().collect { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> update("Downloading the on-device model…")
                    is DownloadStatus.DownloadInProgress -> update("Model download: ${status.totalBytesDownloaded / 1_000_000} MB")
                    is DownloadStatus.DownloadCompleted -> {
                        if (extension.checkStatus() == OnDeviceModelStatus.AVAILABLE) ready()
                        else update("Download finished; AICore is still preparing the model. Check again shortly.")
                    }
                    is DownloadStatus.DownloadFailed -> update(DeviceAiDiagnostics.describe(status.exception))
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun testDevice(update: (String) -> Unit): Boolean {
        if (!configured) { update("Add the Android Firebase configuration before testing on-device AI."); return false }
        if (isEmulator()) { update(EMULATOR_MESSAGE); return false }
        val local = model() // Always ONLY_ON_DEVICE, regardless of the cloud preference.
        val extension = local.onDeviceExtension ?: run { update("The on-device SDK isn't available."); return false }
        when (extension.checkStatus()) {
            OnDeviceModelStatus.UNAVAILABLE -> { update(UNAVAILABLE_MESSAGE); return false }
            OnDeviceModelStatus.DOWNLOADABLE -> { update("The stable model needs a download. Tap Check / download on-device model first."); return false }
            OnDeviceModelStatus.DOWNLOADING -> { update("The stable model is downloading. Wait for it to finish, then retry."); return false }
            OnDeviceModelStatus.AVAILABLE -> Unit
        }
        update("Running a small on-device test. Keep Pocket Pacer open; the first start can take about a minute.")
        withTimeout(90000) {
            val limits = Limits(setOf(SessionType.REST), 0.0, 0.0)
            localRecommendation(local, "The planned session is rest, distance 0. There is no user note.", limits, false)
        }
        val name = runCatching { extension.getModelName() }.getOrNull()
            ?.takeIf { it.matches(Regex("[A-Za-z0-9._ -]{1,80}")) } ?: "AICore model"
        update("On-device test passed · $name (stable). No training data or cloud request was used.")
        return true
    }

    private fun isEmulator() = Build.HARDWARE in setOf("goldfish", "ranchu") || Build.MODEL.startsWith("sdk_gphone")

    @OptIn(PublicPreviewAPI::class)
    private fun model(cloudOnly: Boolean = false, seed: Int? = null, instruction: String? = null, creative: Boolean = true) = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = "gemini-3.5-flash-lite",
        onDeviceConfig = onDeviceConfig(cloudOnly, seed, creative),
        systemInstruction = instruction?.let { content { text(it) } },
        generationConfig = generationConfig { maxOutputTokens = 350 })

    @OptIn(PublicPreviewAPI::class)
    suspend fun adjust(plan: Plan, checkIn: CheckIn, note: String, weather: Weather?, allowCloud: Boolean, tone: RecommendationTone = RecommendationTone.NEUTRAL,
        previousReason: String? = null, previousLocalDecision: Session? = null): Session {
        check(configured) { "Firebase setup is needed for AI. Your offline plan is ready." }
        val cleanNote = note.trim().take(NOTE_MAX_LENGTH)
        val limits = Planner.limits(plan, checkIn, weather, cleanNote.isNotBlank(), cleanNote)
        val prompt = recommendationPrompt(plan, checkIn, cleanNote, weather, tone, previousReason = previousReason)
        val answer = localFirst(allowCloud, local = {
            localPipeline.recommend(plan, checkIn, cleanNote, weather, tone, previousReason, previousLocalDecision,
                    choose = { decisionPrompt, seed ->
                        val selector = model(seed = seed, instruction = LOCAL_DECISION_INSTRUCTION, creative = false)
                        val response = withTimeoutOrNull(90000) { selector.generateContent(decisionPrompt) } ?: throw LocalRecommendationTimeout()
                        if (response.inferenceSource != InferenceSource.ON_DEVICE) throw RecommendationValidationException("UNKNOWN_SOURCE")
                        RecommendationParser.decode(response.text, "On-device AI", cleanNote.isNotBlank(), requireNoteUse = true)
                    }, explain = { wordingPrompt, instruction ->
                        val writer = model(seed = nextInferenceSeed(), instruction = instruction)
                        val response = withTimeoutOrNull(90000) { writer.generateContent(wordingPrompt) } ?: throw LocalRecommendationTimeout()
                        if (response.inferenceSource != InferenceSource.ON_DEVICE) throw RecommendationValidationException("UNKNOWN_SOURCE")
                        response.text ?: throw RecommendationValidationException("EMPTY_RESPONSE")
                    })
        }, cloud = {
            withTimeout(90000) {
                if (!BuildConfig.DEBUG && BuildConfig.RECAPTCHA_SITE_KEY.isBlank()) throw CloudAppCheckConfigurationMissing()
                val tokenFailure = suspendCancellableCoroutine<Throwable?> { continuation ->
                    FirebaseAppCheck.getInstance().getAppCheckToken(false).addOnCompleteListener { task ->
                        if (continuation.isActive) {
                            continuation.resume(if (task.isSuccessful && task.result.token.isNotBlank()) null
                                else task.exception ?: IllegalStateException("Empty App Check token"))
                        }
                    }
                }
                if (tokenFailure != null) throw CloudAppCheckFailure(tokenFailure)
                val cloudModel = model(cloudOnly = true)
                validatedRecommendation(limits, cleanNote.isNotBlank(), plan, cleanNote, checkIn) { feedback ->
                    val output = try {
                        val response = cloudModel.generateObject(RecommendationOutput.firebaseAISchema(), prompt + feedback)
                        if (response.response.inferenceSource != InferenceSource.IN_CLOUD)
                            throw RecommendationValidationException("UNKNOWN_SOURCE")
                        response.getObject() ?: throw RecommendationValidationException("EMPTY_RESPONSE")
                    } catch (_: SerializationException) {
                        throw RecommendationValidationException("INVALID_FORMAT")
                    }
                    val json = JSONObject().put("session_type", output.session_type.name).put("distance_km", output.distance_km)
                        .put("reason", output.reason).put("note_type", output.note_type.name)
                    RecommendationParser.decode(json.toString(), "Cloud AI", cleanNote.isNotBlank())
                }
            }
        })
        return Planner.enforce(plan, answer, checkIn, weather, cleanNote)
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun localRecommendation(model: GenerativeModel, prompt: String, limits: Limits, hasNote: Boolean, plan: Plan? = null, note: String = "", checkIn: CheckIn? = null): Session {
        return validatedRecommendation(limits, hasNote, plan, note, checkIn) { feedback ->
            val response = model.generateContent(prompt + "\n" + LOCAL_RECOMMENDATION_FORMAT + feedback)
            if (response.inferenceSource != InferenceSource.ON_DEVICE)
                throw RecommendationValidationException("UNKNOWN_SOURCE")
            RecommendationParser.decode(response.text, "On-device AI", hasNote, requireNoteUse = true)
                .also { validateLocalNoteChoice(it, hasNote) }
        }
    }

    companion object {
        const val CACHE_VERSION = "stable-local-decision-12"
        private val inferenceSeed = AtomicInteger(Random.nextInt(1, Int.MAX_VALUE))
        internal fun nextInferenceSeed(): Int = inferenceSeed.updateAndGet { if (it == Int.MAX_VALUE) 1 else it + 1 }
        const val EMULATOR_MESSAGE = "On-device AI requires a supported physical phone; this Android emulator cannot run Gemini Nano. Cloud AI and offline planning remain available."
        private const val UNAVAILABLE_MESSAGE = "AICore isn't offering a stable model to this app yet. Update Android AICore and Google Play system software, restart the phone and retry. Phone hardware support alone doesn't mean its model is ready."

        @OptIn(PublicPreviewAPI::class)
        internal fun onDeviceConfig(cloudOnly: Boolean, seed: Int? = null, creative: Boolean = true) = OnDeviceConfig(
            mode = if (cloudOnly) InferenceMode.ONLY_IN_CLOUD else InferenceMode.ONLY_ON_DEVICE,
            modelOption = OnDeviceModelOption.STABLE, maxOutputTokens = 512, enableThinking = false,
            temperature = if (creative) .7f else 0f, topK = if (creative) 40 else 1, seed = seed)
        // Application context only; never hold an Activity in a model request.
        lateinit var appContext: android.content.Context
    }
}

internal fun recommendationRetryFeedback(code: String, limits: Limits, hasNote: Boolean): String {
    val instruction = when (code) {
        "INVALID_NOTE_TYPE" -> if (hasNote)
            "Classify the note as exactly one of time_limit, muscle_tightness, illness_or_pain, wants_more, other."
        else "There is no note. Set note_type to none."
        "INVALID_SESSION_TYPE", "SESSION_NOT_ALLOWED" ->
            "Set session_type to one of: ${limits.types.joinToString { it.name.lowercase() }}."
        "INVALID_DISTANCE", "DISTANCE_OUT_OF_RANGE" ->
            "For a run, distance_km must be a number from ${limits.minKm} to ${limits.maxKm}. For rest, distance_km must be 0."
        "INVALID_REASON" -> "Provide a short reason of 1 to 400 characters based on the supplied facts."
        "REASON_DISTANCE_MISMATCH" -> "Only mention the selected distance, the original planned distance or a distance from the athlete note."
        "REASON_RHR_DIRECTION" -> "The resting heart rate is HIGHER than usual. Never call it low or normal."
        "REASON_HRV_DIRECTION" -> "HRV is BELOW baseline. Never call it high or normal."
        "REASON_FALSE_REDUCTION" -> "The chosen workout was not reduced. Do not claim it is shorter or dialled back unless distance or effort is actually lower. Describe the choice honestly."
        "NOTE_IGNORED" -> "A current athlete_note exists. Classify it, adapt the workout to its constraint and explain its concrete effect. Do not classify it as none."
        "NOTE_REQUIRES_EASY" -> "The note describes time limits, tightness or pain. Choose only easy or rest inside the supplied limits; do not keep a long, tempo or strides session."
        "INVALID_REWRITE" -> "Return only a JSON object with reason. The workout is fixed; do not return session_type, distance_km or note_type."
        else -> "Return a single JSON object with session_type, distance_km, reason and note_type."
    }
    return "\nThe previous response failed validation. $instruction Return a complete corrected response."
}

internal class CloudAppCheckFailure(cause: Throwable) : Exception(cause)
internal class CloudAppCheckConfigurationMissing : Exception()
internal class LocalRecommendationTimeout : Exception()

internal suspend fun <T> localFirst(allowCloud: Boolean, local: suspend () -> T, cloud: suspend () -> T): T {
    return try {
        local()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        if (!allowCloud) throw failure
        currentCoroutineContext().ensureActive()
        cloud()
    }
}
