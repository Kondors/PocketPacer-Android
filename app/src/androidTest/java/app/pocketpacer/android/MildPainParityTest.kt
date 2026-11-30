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

/** Exercises the web's mild-symptom exception. Both routes here are explicitly CLOUD inference. */
@OptIn(PublicPreviewAPI::class)
class MildPainParityTest {
    private data class Case(val note: String, val checkIn: CheckIn, val tone: RecommendationTone,
        val expected: SessionType, val timeCap: Double? = null)

    @Test fun mildKneeDiscomfortShortensWhileReducedReadinessAndSeverePainRest(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AiCoach.appContext = context
        assertTrue(withTimeout(60000) { AiCoach().cloudAccessReady() })
        val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
        val base = Planner.plan(data, LocalDate.now(), Slot.MORNING)
        val plan = base.copy(type = SessionType.LONG, km = 9.5, paceSeconds = 450.0,
            reason = "A synthetic long-run plan.", stats = base.stats.copy(concerns = emptyList(), weekKm = 10.0,
                capKm = 80.0, completedRunToday = false))
        val mild = "knee hurts a bit"
        val cases = RecommendationTone.entries.map { Case(mild, CheckIn.GREAT, it, SessionType.EASY) } + listOf(
            Case("$mild, time is only 30min", CheckIn.GREAT, RecommendationTone.RUDE, SessionType.EASY, 4.0),
            Case(mild, CheckIn.TIRED, RecommendationTone.NEUTRAL, SessionType.REST),
            Case(mild, CheckIn.SORE, RecommendationTone.NEUTRAL, SessionType.REST),
            Case("my knee has severe sharp pain", CheckIn.GREAT, RecommendationTone.NEUTRAL, SessionType.REST))
        val rows = JSONArray()
        val localClient = CloudLocalPipeline()
        try {
            for (compact in listOf(false, true)) {
                var previous: String? = null
                for (case in cases) {
                    val limits = Planner.limits(plan, case.checkIn, null, note = case.note)
                    val result = if (!compact) withTimeout(90000) {
                        AiCoach().adjust(plan, case.checkIn, case.note, null, allowCloud = true, tone = case.tone, previousReason = previous)
                    } else {
                        withTimeout(90000) {
                            localClient.recommend(plan, case.checkIn, case.note, null, case.tone, previous)
                        }
                    }
                    rows.put(JSONObject().put("prompt", if (compact) "compact_in_cloud" else "production_cloud")
                        .put("checkIn", case.checkIn.name).put("tone", case.tone.label).put("expected", case.expected.name)
                        .put("type", result.type.name).put("km", result.km).put("reasonByCode", result.reasonByCode)
                        .put("reason", result.reason).put("noteType", result.noteType))
                    assertEquals("Cloud AI", result.source)
                    assertEquals("Mild-symptom preference or rest restriction failed; compact=$compact tone=${case.tone}", case.expected, result.type)
                    assertFalse("Parity should come from the AI decision, not code-written wording", result.reasonByCode)
                    if (case.expected == SessionType.EASY) {
                        assertTrue(result.km >= 2 && result.km < plan.km)
                        case.timeCap?.let { assertTrue(result.km <= it) }
                    } else assertEquals(0.0, result.km, 0.0)
                    assertTrue(Regex("knee|pain|hurt|discomfort", RegexOption.IGNORE_CASE).containsMatchIn(result.reason))
                    previous = result.reason
                    android.util.Log.i("PacerConnectionCheck", "Mild parity: compact=$compact checkIn=${case.checkIn} tone=${case.tone} type=${result.type} km=${result.km}")
                }
            }
        } finally { java.io.File(context.filesDir, "mild-pain-parity-results.json").writeText(rows.toString(2)) }
    }
}
