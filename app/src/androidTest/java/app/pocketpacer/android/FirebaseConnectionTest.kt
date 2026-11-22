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

/** Explicitly opt in: this test contacts Firebase and generates one real AI recommendation. */
class FirebaseConnectionTest {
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
