package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.*
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

@OptIn(PublicPreviewAPI::class)
class LocalRegenerationTest {
    private val plan = Plan(SessionType.LONG, 14.5, "A planned long run.",
        Stats(10.0, 40.0, 44.0, 40.0, 10.0, 480.0, 480.0, 65.0, 55.0, 75.0, 50.0, 50.0, 85.0, emptyList(), emptyList()),
        SessionType.entries.associateWith { it.label }, 450.0, Slot.MORNING, 7)

    @Test fun freshLocalRequestsHaveDistinctExplicitSeedsAndSampling() {
        val seeds = List(20) { AiCoach.nextInferenceSeed() }
        assertEquals(20, seeds.toSet().size)
        seeds.forEach { seed ->
            val config = AiCoach.onDeviceConfig(false, seed)
            assertEquals(seed, config.seed)
            assertEquals(.7f, config.temperature!!, .00001f)
            assertEquals(40, config.topK)
        }
    }

    @Test fun bothLocalStagesStayCompactAndOnlyWordingReceivesTone() {
        val decision = localDecisionPrompt(plan, CheckIn.GREAT, "Leg hurts", null)
        val fixed = Session(SessionType.REST, 0.0, "Rest for pain.", "On-device AI", "illness_or_pain")
        val wording = localWordingPrompt(plan, CheckIn.GREAT, "Leg hurts", null, fixed, null)
        val style = localWordingInstruction(RecommendationTone.RUDE)
        assertFalse(decision.contains("Cheeky"))
        assertTrue(style.contains("Cheeky (Explicit)"))
        assertTrue(style.contains("damn"))
        assertTrue(decision.length + LOCAL_DECISION_INSTRUCTION.length < 4500)
        assertTrue(wording.length + style.length < 4500)
        assertTrue(decision.contains("Leg hurts"))
        assertTrue(decision.contains("distance_km_range"))
        assertFalse(wording.contains("allowed_session_types"))
    }

    @Test fun regenerationReferencesPriorWordingAsQuotedDataAndKeepsBoundsIdentical() {
        val original = recommendationPrompt(plan, CheckIn.GREAT, "Leg hurts", null, RecommendationTone.RUDE, onDevice = true)
        val fresh = recommendationPrompt(plan, CheckIn.GREAT, "Leg hurts", null, RecommendationTone.RUDE,
            onDevice = true, previousReason = "The old \"reason\".")
        assertNotEquals(original, fresh)
        assertTrue(fresh.contains("previous_reason_to_rephrase"))
        assertTrue(fresh.contains("The old \\\"reason\\\"."))
        assertTrue(fresh.contains("safe workout may remain the same"))
        assertTrue(fresh.contains("never change facts or loosen limits"))
        val range = Regex("\"distance_km_range\":\"([^\"]+)\"")
        assertEquals(range.find(original)!!.value, range.find(fresh)!!.value)
    }

    @Test fun eachToneHasDistinctNativeInstruction() {
        val styles = RecommendationTone.entries.map(::localWordingInstruction)
        assertEquals(4, styles.toSet().size)
        assertTrue(localWordingInstruction(RecommendationTone.NEUTRAL).contains("Avoid encouragement, banter and profanity"))
    }

    @Test fun screenshotClaimOfDialingBackUnchangedLongRunIsRejected() {
        val answer = Session(SessionType.LONG, 14.5,
            "You feel great, but your leg hurts, so we're dialing back the long run to 14.5 km today.", "On-device AI", "illness_or_pain")
        val error = runCatching { validateReason(answer, plan, "Leg hurts") }.exceptionOrNull()
        assertEquals("REASON_FALSE_REDUCTION", (error as RecommendationValidationException).code)
        validateReason(answer.copy(type = SessionType.EASY, km = 8.0,
            reason = "Your leg hurts, so we're dialing back to an easy 8 km."), plan, "Leg hurts")
        validateReason(answer.copy(reason = "Keep the planned 14.5 km; no need to shorten it."), plan, "")
    }

    @Test fun shorterClaimRequiresShorterDistanceEvenWhenSessionTypeIsEasier() {
        val answer = Session(SessionType.EASY, 14.5, "Choose a shorter 14.5 km easy run.", "On-device AI")
        assertEquals("REASON_FALSE_REDUCTION", (runCatching { validateReason(answer, plan, "") }.exceptionOrNull() as RecommendationValidationException).code)
    }

    @Test fun contradictoryRepeatedWordingIsReplacedWithAnHonestLabelledCodeReason() = runBlocking {
        var attempts = 0
        val repaired = validatedRecommendation(Planner.limits(plan, CheckIn.GREAT, null, true), true, plan, "Leg hurts", CheckIn.GREAT) {
            attempts++
            Session(SessionType.LONG, 14.5, "We are dialing back to 14.5 km.", "On-device AI", "illness_or_pain")
        }
        assertEquals(2, attempts)
        assertTrue(repaired.reasonByCode)
        assertFalse(repaired.reason.contains("dialing back"))
        assertEquals("On-device AI", repaired.source)
    }
}
