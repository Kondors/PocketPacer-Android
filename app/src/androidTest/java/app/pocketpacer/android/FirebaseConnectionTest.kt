package app.pocketpacer.android

import androidx.test.platform.app.InstrumentationRegistry
import app.pocketpacer.android.ai.AiCoach
import app.pocketpacer.android.data.TrainingData
import app.pocketpacer.android.plan.CheckIn
import app.pocketpacer.android.plan.Planner
import app.pocketpacer.android.plan.Slot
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

/** Explicitly opt in: these tests contact Firebase using altered demo or synthetic context. */
class FirebaseConnectionTest {
    @Test fun restDayRequestsRespectPromptAndSafetyRules(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AiCoach.appContext = context
        val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
        val base = Planner.plan(data, LocalDate.now(), Slot.MORNING)
        // Synthetic rest-day context; no private imports or personal notes are used.
        val rest = base.copy(type = app.pocketpacer.android.plan.SessionType.REST, km = 0.0,
            reason = "Three consecutive running days; planned recovery day.",
            stats = base.stats.copy(concerns = emptyList(), weekKm = 10.0, capKm = 50.0,
                completedRunToday = false, consecutiveRunDays = 3))
        withTimeout(180000) {
            val coach = AiCoach()
            val request = "I would like a short easy run today if it is safe."
            val healthy = coach.adjust(rest, CheckIn.GREAT, request, null, allowCloud = true)
            val limits = Planner.limits(rest, CheckIn.GREAT, null, true)
            assertTrue(healthy.source in setOf("Cloud AI", "On-device AI"))
            assertTrue(healthy.type in limits.types)
            assertTrue(healthy.km in 0.0..limits.maxKm)
            if (healthy.type != app.pocketpacer.android.plan.SessionType.REST) assertEquals("wants_more", healthy.noteType)
            val tired = coach.adjust(rest, CheckIn.TIRED, request, null, allowCloud = true)
            assertEquals(app.pocketpacer.android.plan.SessionType.REST, tired.type)
            assertEquals(0.0, tired.km, 0.0)
            assertTrue(tired.reason.contains("tired", ignoreCase = true))
            android.util.Log.i("PacerConnectionCheck", "Rest-day request checked; tired request remained REST; inference source ${tired.source}.")
        }
    }

    @Test fun configuredAppCanAttestAndGenerateRecommendation(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        AiCoach.appContext = context
        val coach = AiCoach()
        assertTrue("Firebase must be initialized from the Android JSON", coach.configured)
        withTimeout(75000) {
            val attestation = suspendCancellableCoroutine { continuation ->
                FirebaseAppCheck.getInstance().getAppCheckToken(true)
                    .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                    .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
            }
            assertTrue("App Check must return an attestation token", attestation.token.isNotBlank())
            val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
            val plan = Planner.plan(data, LocalDate.now(), Slot.EVENING)
            val result = coach.adjust(plan, CheckIn.OK, "", null, allowCloud = true)
            val limits = Planner.limits(plan, CheckIn.OK, null)
            assertTrue("SDK must identify a real inference source", result.source in setOf("Cloud AI", "On-device AI"))
            assertTrue(result.type in limits.types)
            assertTrue(result.km in 0.0..limits.maxKm)
            assertTrue(result.reason.isNotBlank())
            // Deliberately omit tokens, model inputs and output text from the device log.
            android.util.Log.i("PacerConnectionCheck", "App Check accepted; validated recommendation received from ${result.source}.")
        }
    }
}
