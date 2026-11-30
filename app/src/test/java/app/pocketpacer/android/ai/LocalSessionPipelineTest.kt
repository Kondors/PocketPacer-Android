package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.*
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

@OptIn(PublicPreviewAPI::class)
class LocalSessionPipelineTest {
    private val plan = Plan(SessionType.LONG, 9.5, "A synthetic plan.",
        Stats(10.0, 40.0, 44.0, 40.0, 10.0, 480.0, 480.0, 65.0, 55.0, 75.0, 50.0, 50.0, 85.0, emptyList(), emptyList()),
        SessionType.entries.associateWith { it.label }, 450.0, Slot.MORNING, 7)
    private val selected = Session(SessionType.EASY, 8.0, "Mild discomfort calls for a slightly shorter easy run.", "On-device AI", "illness_or_pain")

    @Test fun regenerationAndAllTonesReuseOneWorkoutButPerformFreshWordingInference() = runBlocking {
        val pipeline = LocalSessionPipeline()
        var choices = 0; var explanations = 0
        var previous: String? = null
        for (tone in RecommendationTone.entries + RecommendationTone.entries) {
            val result = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, tone, previous,
                choose = { _, _ -> choices++; selected },
                explain = { _, _ -> explanations++; JSONObject().put("reason", "You feel great; keep an easy 8 km today, version $explanations.").toString() })
            assertEquals(SessionType.EASY, result.type)
            assertEquals(8.0, result.km, 0.0)
            assertNotEquals(previous, result.reason)
            previous = result.reason
        }
        assertEquals(1, choices)
        assertEquals(8, explanations)
    }

    @Test fun decisionInputAndSeedExcludeToneAndPriorWording() {
        val prompt = localDecisionPrompt(plan, CheckIn.GREAT, "knee hurts a bit", null)
        assertFalse(prompt.contains("response_tone"))
        assertFalse(prompt.contains("previous_reason_to_rephrase"))
        assertEquals(localDecisionSeed(prompt), localDecisionSeed(prompt))
        assertNotEquals(localDecisionKey(prompt), localDecisionKey(localDecisionPrompt(plan, CheckIn.SORE, "knee hurts a bit", null)))
        val config = AiCoach.onDeviceConfig(false, localDecisionSeed(prompt), creative = false)
        assertEquals(0f, config.temperature!!, 0f)
        assertEquals(1, config.topK)
    }

    @Test fun changedNoteWeatherReadinessAndPlanRequireFreshDecisions() = runBlocking {
        val pipeline = LocalSessionPipeline(); var choices = 0
        suspend fun run(p: Plan = plan, c: CheckIn = CheckIn.GREAT, n: String = "knee hurts a bit", w: Weather? = null) {
            pipeline.recommend(p, c, n, w, RecommendationTone.NEUTRAL,
                choose = { _, _ -> choices++; Session(SessionType.REST, 0.0, "Rest for the supplied constraints.", "On-device AI", "illness_or_pain") },
                explain = { _, _ -> """{"reason":"You mention discomfort, so rest today."}""" })
        }
        run(); run(); assertEquals(1, choices)
        run(n = "knee hurts badly"); run(c = CheckIn.SORE)
        run(w = Weather(30.0, 0.0, 0.0, 0, 7, 0, "Synthetic")); run(p = plan.copy(km = 8.0))
        assertEquals(5, choices)
    }

    @Test fun writerCannotChangeWorkoutThroughExtraJsonFields() = runBlocking {
        var writes = 0
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.RUDE,
            choose = { _, _ -> selected }, explain = { _, _ ->
                writes++
                if (writes == 1) """{"reason":"Rest instead.","session_type":"rest","distance_km":0}"""
                else """{"reason":"You feel great but your knee hurts a bit; stick to an easy 8 km."}"""
            })
        assertEquals(2, writes)
        assertEquals(selected.type, result.type)
        assertEquals(selected.km, result.km, 0.0)
    }

    @Test fun restoredAcceptedDecisionIsNotRerolledAfterActivityProcessRestart() = runBlocking {
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            previousDecision = selected, choose = { _, _ -> fail("Should reuse the current accepted decision"); selected },
            explain = { _, _ -> """{"reason":"Keep the slightly shorter easy 8 km because your knee feels uncomfortable."}""" })
        assertEquals(selected.km, result.km, 0.0)
    }

    @Test fun timeAndPainRestrictionsStillRejectUnsafeDecisionBeforeWording() = runBlocking {
        var writes = 0
        val error = runCatching {
            LocalSessionPipeline().recommend(plan, CheckIn.SORE, "knee hurts a bit, time is only 30min", null, RecommendationTone.NEUTRAL,
                choose = { _, _ -> selected }, explain = { _, _ -> writes++; """{"reason":"Run 8 km."}""" })
        }.exceptionOrNull()
        assertTrue(error is RecommendationValidationException)
        assertEquals(0, writes)
    }

    @Test fun differentWordingCannotInventDistanceAndFallsBackToLabelledCodeReason() = runBlocking {
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            choose = { _, _ -> selected }, explain = { _, _ -> """{"reason":"Run 18 km today."}""" })
        assertEquals(8.0, result.km, 0.0)
        assertTrue(result.reasonByCode)
        assertFalse(result.reason.contains("18 km"))
    }

    @Test fun malformedExplanationRetryDoesNotAskWriterToSelectAnotherWorkout() = runBlocking {
        var writes = 0
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            choose = { _, _ -> selected }, explain = { prompt, _ ->
                writes++
                if (writes == 1) "not JSON" else {
                    assertTrue(prompt.contains("Return ONLY JSON with reason"))
                    assertFalse(prompt.contains("Return a single JSON object with session_type"))
                    """{"reason":"Your knee feels uncomfortable, so keep a slightly shorter easy 8 km."}"""
                }
            })
        assertEquals(2, writes)
        assertEquals(8.0, result.km, 0.0)
    }

    @Test fun harmlessMetadataAndEchoedMatchingWorkoutAreAcceptedWithoutRetry() = runBlocking {
        var writes = 0
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.RUDE,
            choose = { _, _ -> selected }, explain = { _, _ ->
                writes++
                """{"reason":"Your knee hurts a bit, so stick to an easy 8 km.","session_type":"easy","distance_km":8,"note_type":"illness_or_pain","tone":"cheeky","metadata":{"unused":true}}"""
            })
        assertEquals(1, writes)
        assertEquals(selected.type, result.type)
        assertEquals(selected.km, result.km, 0.0)
        assertFalse(result.reasonByCode)
    }

    @Test fun explanationFieldIsAcceptedAndExtraDataNeverBecomesWorkoutInput() = runBlocking {
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            choose = { _, _ -> selected }, explain = { _, _ ->
                """{"explanation":"You mention knee discomfort, so keep the easy 8 km.","workout":{"session_type":"tempo","distance_km":30}}"""
            })
        assertEquals(SessionType.EASY, result.type)
        assertEquals(8.0, result.km, 0.0)
        assertFalse(result.reasonByCode)
    }

    @Test fun repeatedFormatFailureKeepsAiDecisionAndLabelsCodeExplanationThenRecovers() = runBlocking {
        val pipeline = LocalSessionPipeline()
        var choices = 0; var writes = 0
        val result = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            choose = { _, _ -> choices++; selected }, explain = { _, _ -> writes++; """{"session_type":"rest","distance_km":0}""" })
        assertEquals(2, writes)
        assertEquals("On-device AI", result.source)
        assertEquals(8.0, result.km, 0.0)
        assertTrue(result.reasonByCode)
        val recovered = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.RUDE,
            choose = { _, _ -> choices++; selected }, explain = { _, _ -> """{"reason":"Your knee hurts a bit; keep it to an easy 8 km."}""" })
        assertEquals(1, choices)
        assertEquals(8.0, recovered.km, 0.0)
        assertFalse(recovered.reasonByCode)
    }

    @Test fun repeatedConflictingWorkoutFieldsCannotOverrideTheAcceptedDecision() = runBlocking {
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            choose = { _, _ -> selected }, explain = { _, _ ->
                """{"reason":"Rest instead.","session_type":"rest","distance_km":0}"""
            })
        assertEquals(selected.type, result.type)
        assertEquals(8.0, result.km, 0.0)
        assertTrue(result.reasonByCode)
        assertFalse(result.reason.contains("Rest instead"))
    }

    @Test fun repeatedMalformedJsonAlsoKeepsTheValidatedWorkout() = runBlocking {
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
            choose = { _, _ -> selected }, explain = { _, _ -> "not JSON" })
        assertEquals(8.0, result.km, 0.0)
        assertTrue(result.reasonByCode)
    }

    @Test fun sdkAvailabilityAndWrongInferenceSourceErrorsAreNotHiddenByFormatRecovery() = runBlocking {
        val sdkFailure = IllegalStateException("Synthetic availability failure")
        val error = runCatching {
            LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
                choose = { _, _ -> selected }, explain = { _, _ -> throw sdkFailure })
        }.exceptionOrNull()
        assertSame(sdkFailure, error)
        val wrongSource = runCatching {
            LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, RecommendationTone.NEUTRAL,
                choose = { _, _ -> selected }, explain = { _, _ -> throw RecommendationValidationException("UNKNOWN_SOURCE") })
        }.exceptionOrNull() as RecommendationValidationException
        assertEquals("UNKNOWN_SOURCE", wrongSource.code)
    }
}
