package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.Limits
import app.pocketpacer.android.plan.SessionType
import org.junit.Assert.*
import org.junit.Test

class RecommendationParserTest {
    private val limits = Limits(setOf(SessionType.REST, SessionType.EASY), 3.0, 6.0)
    @Test fun acceptsValidFencedResponse() {
        val result = RecommendationParser.parse("```json\n{\"session_type\":\"easy\",\"distance_km\":4,\"reason\":\"Keep the run easy.\"}\n```", "On-device AI", limits)
        assertEquals(SessionType.EASY, result.type); assertEquals(4.0, result.km, 0.0)
    }
    @Test fun rejectsUnsafeOrMalformedAnswersWithSafeDiagnosticCodes() {
        val cases = listOf(
            "not json" to "INVALID_JSON",
            "{\"session_type\":\"tempo\",\"distance_km\":4,\"reason\":\"Try a hard run\"}" to "SESSION_NOT_ALLOWED",
            "{\"session_type\":\"easy\",\"distance_km\":9,\"reason\":\"Try a longer run\"}" to "DISTANCE_OUT_OF_RANGE",
            "{\"session_type\":\"rest\",\"distance_km\":1,\"reason\":\"Take a rest day\"}" to "DISTANCE_OUT_OF_RANGE",
            "{\"session_type\":\"easy\",\"distance_km\":4,\"reason\":\"ok\"}" to "INVALID_REASON")
        cases.forEach { (input, code) ->
            try { RecommendationParser.parse(input, "On-device AI", limits); fail("Expected rejection") }
            catch (e: RecommendationValidationException) { assertEquals(code, e.code); assertFalse(DeviceAiDiagnostics.describe(e).contains(input)) }
        }
    }
    @Test fun noNoteIgnoresMissingNullOrSpuriousClassifications() {
        listOf("", ",\"note_type\":null", ",\"note_type\":\"unknown\"", ",\"note_type\":\"illness_or_pain\"").forEach { field ->
            val input = "{\"session_type\":\"easy\",\"distance_km\":4,\"reason\":\"Keep the run easy.\"$field}"
            assertEquals("none", RecommendationParser.parse(input, "On-device AI", limits, hasNote = false).noteType)
        }
    }
    @Test fun suppliedNoteRequiresValidClassification() {
        listOf("", ",\"note_type\":null", ",\"note_type\":\"unknown\"").forEach { field ->
            val input = "{\"session_type\":\"easy\",\"distance_km\":4,\"reason\":\"Keep the run easy.\"$field}"
            try { RecommendationParser.parse(input, "On-device AI", limits, hasNote = true); fail("Expected rejection") }
            catch (e: RecommendationValidationException) { assertEquals("INVALID_NOTE_TYPE", e.code) }
        }
        val valid = "{\"session_type\":\"easy\",\"distance_km\":4,\"reason\":\"Keep the run easy.\",\"note_type\":\"illness_or_pain\"}"
        assertEquals("illness_or_pain", RecommendationParser.parse(valid, "On-device AI", limits, hasNote = true).noteType)
    }

    @Test fun retryFeedbackUsesActualAllowedDistancesAndTypes() {
        val distance = recommendationRetryFeedback("DISTANCE_OUT_OF_RANGE", limits, false)
        assertTrue(distance.contains("3.0 to 6.0"))
        assertTrue(distance.contains("rest, distance_km must be 0"))
        val types = recommendationRetryFeedback("SESSION_NOT_ALLOWED", limits, true)
        assertTrue(types.contains("easy"))
        assertFalse(types.contains("tempo"))
        assertTrue(recommendationRetryFeedback("INVALID_NOTE_TYPE", limits, true).contains("illness_or_pain"))
    }
}
