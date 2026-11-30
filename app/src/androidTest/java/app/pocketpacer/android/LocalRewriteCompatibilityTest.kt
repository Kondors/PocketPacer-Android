package app.pocketpacer.android

import app.pocketpacer.android.ai.LocalSessionPipeline
import app.pocketpacer.android.plan.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Synthetic responses test Android's actual JSON implementation; no live AI is claimed. */
class LocalRewriteCompatibilityTest {
    private val plan = Plan(SessionType.LONG, 9.5, "Synthetic plan.",
        Stats(10.0, 40.0, 44.0, 40.0, 10.0, null, null, null, null, null, null, null, null, emptyList(), emptyList()),
        SessionType.entries.associateWith { it.label }, 450.0, Slot.MORNING, 7)
    private val fixed = Session(SessionType.EASY, 8.0, "Mild discomfort calls for a slightly shorter easy run.", "Synthetic fixture", "illness_or_pain")

    @Test fun androidJsonAcceptsEchoedSessionLabelsNumbersAndExtraMetadata(): Unit = runBlocking {
        var writes = 0
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, app.pocketpacer.android.ai.RecommendationTone.NEUTRAL,
            choose = { _, _ -> fixed }, explain = { _, _ ->
                writes++
                """{"reason":"Your knee feels uncomfortable, so keep an easy 8 km.","session_type":"Easy run","distance_km":"8.0","note_type":"illness_or_pain","extra":{"unused":true}}"""
            })
        assertEquals(1, writes)
        assertEquals(SessionType.EASY, result.type)
        assertEquals(8.0, result.km, 0.0)
        assertFalse(result.reasonByCode)
    }

    @Test fun missingExplanationPreservesWorkoutAndCanRegenerateWithoutReroll(): Unit = runBlocking {
        val pipeline = LocalSessionPipeline()
        var choices = 0
        val fallback = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, app.pocketpacer.android.ai.RecommendationTone.NEUTRAL,
            choose = { _, _ -> choices++; fixed }, explain = { _, _ -> """{"session_type":"rest","distance_km":0}""" })
        assertEquals(8.0, fallback.km, 0.0)
        assertTrue(fallback.reasonByCode)
        val fresh = pipeline.recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, app.pocketpacer.android.ai.RecommendationTone.RUDE,
            choose = { _, _ -> choices++; fixed }, explain = { _, _ -> """{"explanation":"Your knee hurts a bit, so stick to an easy 8 km.","tone":"cheeky"}""" })
        assertEquals(1, choices)
        assertEquals(8.0, fresh.km, 0.0)
        assertFalse(fresh.reasonByCode)
        assertEquals("Synthetic fixture", fresh.source)
    }

    @Test fun conflictingEchoedWorkoutCannotAlterTheValidatedSession(): Unit = runBlocking {
        val result = LocalSessionPipeline().recommend(plan, CheckIn.GREAT, "knee hurts a bit", null, app.pocketpacer.android.ai.RecommendationTone.NEUTRAL,
            choose = { _, _ -> fixed }, explain = { _, _ ->
                """{"reason":"Run 20 km instead.","session_type":"tempo","distance_km":20}"""
            })
        assertEquals(fixed.type, result.type)
        assertEquals(fixed.km, result.km, 0.0)
        assertTrue(result.reasonByCode)
        assertFalse(result.reason.contains("20 km"))
    }
}
