package app.pocketpacer.android

import androidx.test.platform.app.InstrumentationRegistry
import app.pocketpacer.android.ai.*
import app.pocketpacer.android.data.TrainingData
import app.pocketpacer.android.plan.*
import com.google.firebase.Firebase
import com.google.firebase.ai.*
import com.google.firebase.ai.type.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate

/** Opt-in live emulator checks. Compact requests here still use CLOUD, never Nano. */
@OptIn(PublicPreviewAPI::class)
class MixedNoteConsistencyTest {
    @Test fun repeatMixedPainAndTimeNoteAcrossBothPromptPaths(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AiCoach.appContext = context
        assertTrue("Live App Check must succeed", withTimeout(60000) { AiCoach().cloudAccessReady() })
        val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
        val base = Planner.plan(data, LocalDate.now(), Slot.MORNING)
        val plan = base.copy(type = SessionType.LONG, km = 9.5, paceSeconds = 450.0,
            reason = "A synthetic long-run plan.", stats = base.stats.copy(concerns = emptyList(), weekKm = 10.0,
                capKm = 80.0, completedRunToday = false))
        val note = "knee hurts a bit, time is only 30min"
        val rows = JSONArray()
        val report = java.io.File(context.filesDir, "mixed-note-results.json")
        val localClient = CloudLocalPipeline()
        try {
            for (compact in listOf(false, true)) {
                var previous: String? = null
                for ((index, checkIn) in listOf(CheckIn.GREAT, CheckIn.GREAT, CheckIn.GREAT, CheckIn.GREAT, CheckIn.TIRED, CheckIn.SORE).withIndex()) {
                    val limits = Planner.limits(plan, checkIn, null, note = note)
                    val result = if (!compact) withTimeout(90000) {
                        AiCoach().adjust(plan, checkIn, note, null, allowCloud = true, tone = RecommendationTone.RUDE, previousReason = previous)
                    } else {
                        withTimeout(90000) {
                            localClient.recommend(plan, checkIn, note, null, RecommendationTone.RUDE, previous)
                        }
                    }
                    rows.put(JSONObject().put("prompt", if (compact) "compact_in_cloud" else "production_cloud")
                        .put("attempt", index + 1).put("checkIn", checkIn.name).put("type", result.type.name)
                        .put("km", result.km).put("noteType", result.noteType).put("reasonByCode", result.reasonByCode)
                        .put("reason", result.reason).put("limitKm", limits.maxKm).put("source", result.source))
                    assertEquals("Cloud AI", result.source)
                    assertTrue(result.reason.isNotBlank())
                    assertTrue(result.km <= limits.maxKm)
                    if (args.getString("enforceMixedNote") == "true") {
                        assertTrue("Mixed note must retain the 30-minute distance ceiling", result.km <= 4.0)
                        if (checkIn in setOf(CheckIn.TIRED, CheckIn.SORE)) assertEquals(SessionType.REST, result.type)
                    }
                    previous = result.reason
                    android.util.Log.i("PacerConnectionCheck", "Mixed note: compact=$compact checkIn=$checkIn type=${result.type} km=${result.km} classification=${result.noteType} codeReason=${result.reasonByCode}")
                }
            }
        } finally { report.writeText(rows.toString(2)) }
    }
}
