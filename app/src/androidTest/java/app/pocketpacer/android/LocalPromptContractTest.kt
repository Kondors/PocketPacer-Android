package app.pocketpacer.android

import androidx.test.platform.app.InstrumentationRegistry
import app.pocketpacer.android.ai.*
import app.pocketpacer.android.data.TrainingData
import app.pocketpacer.android.plan.*
import com.google.firebase.Firebase
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.*
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Cloud check of the compact prompt contract; this is explicitly NOT a Gemini Nano test. */
@OptIn(PublicPreviewAPI::class)
class LocalPromptContractTest {
    @Test fun compactToneAndRegenerationInstructionsWorkThroughFirebase(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AiCoach.appContext = context
        val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
        val base = Planner.plan(data, LocalDate.now(), Slot.MORNING)
        val plan = base.copy(type = SessionType.LONG, km = 14.5, reason = "A synthetic long-run plan.",
            stats = base.stats.copy(concerns = emptyList(), weekKm = 10.0, capKm = 80.0, completedRunToday = false))
        val tone = RecommendationTone.RUDE
        val note = "Leg hurts"
        val client = CloudLocalPipeline()
        withTimeout(90000) {
            val attestation = suspendCancellableCoroutine { continuation ->
                FirebaseAppCheck.getInstance().getAppCheckToken(false)
                    .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                    .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
            }
            assertTrue("App Check must authorize this live test", attestation.token.isNotBlank())
            suspend fun generate(previous: String?): Session = client.recommend(plan, CheckIn.GREAT, note, null, tone, previous)
            val first = generate(null)
            val second = generate(first.reason)
            assertFalse("Tone test must use AI wording", first.reasonByCode)
            assertFalse("Regeneration test must use AI wording", second.reasonByCode)
            assertTrue("Cheeky style should be evident in the response", Regex("\\b(damn|hell|hero|bullshit)\\b", RegexOption.IGNORE_CASE).containsMatchIn(first.reason))
            assertNotEquals("The regeneration instruction should produce fresh wording", first.reason, second.reason)
            android.util.Log.i("PacerConnectionCheck", "Compact prompt and rephrasing contract passed with Cloud AI; no on-device inference claimed.")
        }
    }

    @Test fun compactPromptHonoursThirtyMinuteNoteInsteadOfNinePointFiveKm(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
        val base = Planner.plan(data, LocalDate.now(), Slot.MORNING)
        val plan = base.copy(type = SessionType.LONG, km = 9.5, paceSeconds = 450.0,
            reason = "A synthetic long-run plan.", stats = base.stats.copy(concerns = emptyList(), weekKm = 10.0, capKm = 80.0, completedRunToday = false))
        val note = "Time is only 30mins."
        val tone = RecommendationTone.RUDE
        val client = CloudLocalPipeline()
        withTimeout(90000) {
            val result = client.recommend(plan, CheckIn.GREAT, note, null, tone)
            assertEquals("time_limit", result.noteType)
            assertEquals(SessionType.EASY, result.type)
            assertTrue(result.km > 0 && result.km <= 4)
            assertFalse("Model should honour the note without code repair", result.reasonByCode)
            assertTrue("Reason should acknowledge the time limit", result.reason.contains("30") || result.reason.contains("time", true))
            android.util.Log.i("PacerConnectionCheck", "30-minute note respected in compact cloud prompt; no on-device inference claimed.")
        }
    }
}
