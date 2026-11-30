package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RecommendationParityTest {
    @Test fun runRequestPreservesExistingNoteAndRefusesToDiscardSymptoms() {
        val full = "a".repeat(180) + " I have chest pain."
        assertNull(appendEasyRunRequest(full))
        val existing = "My calf feels tight."
        val combined = appendEasyRunRequest(existing)!!
        assertTrue(combined.startsWith(existing))
        assertTrue(combined.contains("short easy run"))
        assertEquals(combined, appendEasyRunRequest(combined))
    }

    private fun plan(concerns: Boolean = false, rest: Boolean = false): Plan {
        val stats = Stats(20.0, 40.0, 44.0, 40.0, 20.0, 480.0, 480.0, if (concerns) 30.0 else 65.0, 55.0, 75.0,
            if (concerns) 60.0 else 50.0, 50.0, 85.0,
            if (concerns) listOf("HRV 30 ms is BELOW baseline.", "Resting HR is HIGHER than usual.") else emptyList(), emptyList(), typicalEasyKm = 8.0)
        return Plan(if (rest) SessionType.REST else SessionType.EASY, if (rest) 0.0 else 8.0, "A synthetic plan.", stats,
            SessionType.entries.associateWith { it.label }, 360.0, Slot.MORNING, 7)
    }

    @Test fun promptIncludesWebRulesBoundsExamplesToneAndBlockerWithoutLocation() {
        val prompt = recommendationPrompt(plan(concerns = true, rest = true), CheckIn.GREAT, "I want to run today.", null, RecommendationTone.STRICT)
        assertTrue(prompt.contains("extra_run_not_allowed_because"))
        assertTrue(prompt.contains("your HRV is below your baseline"))
        assertTrue(prompt.contains("8) planned rest day"))
        assertTrue(prompt.contains("Firm"))
        assertTrue(prompt.contains("muscle_tightness"))
        assertTrue(prompt.contains("easy_km_in_minutes"))
        assertFalse(prompt.contains("latitude"))
        assertFalse(prompt.contains("anchorDate"))
    }

    @Test fun noteOpensLowerBoundAndTimeConversionsUsePersonalPace() {
        val p = plan()
        assertEquals(7.0, Planner.limits(p, CheckIn.GREAT, null).minKm, 0.0)
        assertEquals(0.0, Planner.limits(p, CheckIn.GREAT, null, true).minKm, 0.0)
        val prompt = recommendationPrompt(p, CheckIn.GREAT, "Only 30 minutes.", null, RecommendationTone.NEUTRAL)
        assertTrue(prompt.contains("\"30 min\":5"))
    }

    @Test fun contradictoryHealthDirectionsAreRejectedButCorrectClausesPass() {
        val p = plan(concerns = true)
        val wrong = Session(SessionType.EASY, 3.0, "Your HRV is high and your resting heart rate is low.", "Cloud AI")
        assertEquals("REASON_RHR_DIRECTION", (runCatching { validateReason(wrong, p, "") }.exceptionOrNull() as RecommendationValidationException).code)
        validateReason(wrong.copy(reason = "Your HRV is below baseline and your resting heart rate is higher, so keep it easy."), p, "")
    }

    @Test fun inventedDistanceIsRejectedButNoteAndPlannedDistancesAreAllowed() {
        val p = plan()
        assertEquals("REASON_DISTANCE_MISMATCH", (runCatching {
            validateReason(Session(SessionType.EASY, 4.0, "Run 12 km today.", "On-device AI"), p, "")
        }.exceptionOrNull() as RecommendationValidationException).code)
        validateReason(Session(SessionType.EASY, 4.0, "Instead of your planned 8 km, run 4 km.", "On-device AI"), p, "")
    }

    @Test fun distanceErrorGetsOneRetryThenWebStyleClamping() = runBlocking {
        val p = plan(); var calls = 0
        val limits = Limits(setOf(SessionType.EASY, SessionType.REST), 0.0, 6.0)
        val result = validatedRecommendation(limits, true, p, "Only 30 minutes.", CheckIn.OK) {
            calls++; Session(SessionType.EASY, 9.0, "Keep it easy.", "Cloud AI", "time_limit")
        }
        assertEquals(2, calls); assertEquals(6.0, result.km, 0.0)
        assertTrue(result.distanceClamped); assertTrue(result.reasonByCode)
        assertEquals("Cloud AI", result.source)
    }

    @Test fun validChoiceWithBadWordingGetsCodeExplanationAfterRetry() = runBlocking {
        val p = plan(concerns = true); val limits = Planner.limits(p, CheckIn.TIRED, null, true)
        val result = validatedRecommendation(limits, true, p, "My muscles feel tight.", CheckIn.TIRED) {
            Session(SessionType.EASY, 3.0, "Your HRV is high and resting heart rate is low.", "On-device AI", "muscle_tightness")
        }
        assertTrue(result.reasonByCode); assertFalse(result.distanceClamped)
        assertTrue(result.reason.contains("below")); assertTrue(result.reason.contains("higher")); assertTrue(result.reason.contains("tired"))
    }

    @Test fun invalidTypeNeverBecomesAnAcceptedAIAnswer() = runBlocking {
        val failure = runCatching { validatedRecommendation(Limits(setOf(SessionType.REST), 0.0, 0.0), false) {
            Session(SessionType.TEMPO, 4.0, "Go hard.", "Cloud AI")
        } }.exceptionOrNull()
        assertEquals("SESSION_NOT_ALLOWED", (failure as RecommendationValidationException).code)
    }

    @Test fun noteClassificationsMatchWebAndLegacyTightnessIsNormalized() {
        for (type in listOf("time_limit", "muscle_tightness", "illness_or_pain", "wants_more", "other")) {
            val raw = "{\"session_type\":\"rest\",\"distance_km\":0,\"reason\":\"Rest today.\",\"note_type\":\"$type\"}"
            assertEquals(type, RecommendationParser.decode(raw, "Cloud AI", true).noteType)
        }
        assertEquals("muscle_tightness", RecommendationParser.decode("{\"session_type\":\"rest\",\"distance_km\":0,\"reason\":\"Rest today.\",\"note_type\":\"tightness\"}", "On-device AI", true).noteType)
    }
}
