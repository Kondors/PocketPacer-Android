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

/** Live CLOUD surrogate of the exact local pipeline; never represents this as Nano verification. */
@OptIn(PublicPreviewAPI::class)
class StableLocalPipelineTest {
    @Test fun stableWorkoutAcrossTonesAndRegenerationWithFreshAiWording(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        AiCoach.appContext = context
        assertTrue(withTimeout(60000) { AiCoach().cloudAccessReady() })
        val data = context.assets.open("demo.json").bufferedReader().use { TrainingData.parse(it.readText()) }
        val base = Planner.plan(data, LocalDate.now(), Slot.MORNING)
        val plan = base.copy(type = SessionType.LONG, km = 9.5, paceSeconds = 450.0, reason = "A synthetic long-run plan.",
            stats = base.stats.copy(concerns = emptyList(), weekKm = 10.0, capKm = 80.0, completedRunToday = false))
        var choices = 0; var wordings = 0
        val rows = JSONArray()
        val choose: suspend (String, Int) -> Session = { prompt, _ ->
            CloudInferencePacing.beforeRequest()
            choices++
            val selector = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = "gemini-3.5-flash-lite", onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
                systemInstruction = content { text(LOCAL_DECISION_INSTRUCTION) },
                generationConfig = generationConfig { temperature = 0f; maxOutputTokens = 350 })
            val response = withTimeout(90000) { selector.generateContent(prompt) }
            assertEquals(InferenceSource.IN_CLOUD, response.inferenceSource)
            RecommendationParser.decode(response.text, "Cloud AI", true, requireNoteUse = true)
        }
        val explain: suspend (String, String) -> String = { prompt, instruction ->
            CloudInferencePacing.beforeRequest()
            wordings++
            val writer = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = "gemini-3.5-flash-lite", onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
                systemInstruction = content { text(instruction) },
                generationConfig = generationConfig { temperature = .7f; maxOutputTokens = 250 })
            val response = withTimeout(90000) { writer.generateContent(prompt) }
            assertEquals(InferenceSource.IN_CLOUD, response.inferenceSource)
            response.text ?: error("No wording")
        }
        val pipeline = LocalSessionPipeline()
        var previous: Session? = null
        var first: Session? = null
        var initialSelectionCalls: Int? = null
        try {
            for (tone in RecommendationTone.entries + listOf(RecommendationTone.RUDE, RecommendationTone.RUDE)) {
                val answer = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, tone,
                    previousReason = previous?.reason, choose = choose, explain = explain)
                if (first == null) { first = answer; initialSelectionCalls = choices }
                else assertEquals("Regeneration must not repeat selection, including retries", initialSelectionCalls, choices)
                rows.put(JSONObject().put("tone", tone.label).put("type", answer.type.name).put("km", answer.km)
                    .put("reason", answer.reason).put("reasonByCode", answer.reasonByCode))
                assertEquals(SessionType.EASY, answer.type)
                assertEquals(8.0, answer.km, 0.0)
                assertFalse(answer.reasonByCode)
                previous = answer
            }
            assertTrue("Initial decision may need one format retry", initialSelectionCalls in 1..2)
            assertTrue("Fresh AI wording should differ across styles", (0 until rows.length()).map { rows.getJSONObject(it).getString("reason") }.toSet().size > 1)
            val timed = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit, time is only 30min", null,
                RecommendationTone.NEUTRAL, choose = choose, explain = explain)
            assertTrue(timed.km <= 4.0)
            val sore = pipeline.recommend(plan, CheckIn.SORE, "knee hurts a bit", null,
                RecommendationTone.NEUTRAL, choose = choose, explain = explain)
            assertEquals(SessionType.REST, sore.type)
            val severe = pipeline.recommend(plan, CheckIn.GREAT, "my knee has severe sharp pain", null,
                RecommendationTone.NEUTRAL, choose = choose, explain = explain)
            assertEquals(SessionType.REST, severe.type)
            val callsBeforeRestore = choices
            val restored = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null,
                RecommendationTone.RUDE, previousReason = first!!.reason, previousDecision = first,
                choose = choose, explain = explain)
            assertEquals(8.0, restored.km, 0.0)
            assertEquals("An accepted decision survives ViewModel restore", callsBeforeRestore, choices)
            android.util.Log.i("PacerConnectionCheck", "Stable pipeline passed through CLOUD: selections=$choices wordings=$wordings. No Nano inference claimed.")
        } finally { java.io.File(context.filesDir, "stable-local-pipeline-results.json").writeText(rows.toString(2)) }
    }
}
