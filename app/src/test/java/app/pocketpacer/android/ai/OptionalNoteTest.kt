package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OptionalNoteTest {
    private val plan = Plan(SessionType.LONG, 9.5, "A synthetic long run.",
        Stats(10.0, 40.0, 44.0, 40.0, 10.0, 480.0, 480.0, 65.0, 55.0, 75.0, 50.0, 50.0, 85.0, emptyList(), emptyList()),
        SessionType.entries.associateWith { it.label }, 450.0, Slot.MORNING, 7)
    private val note = "Time is only 30mins."

    @Test fun reportedThirtyMinuteNoteCapsNinePointFiveKmPlanAtFourKm() {
        val limits = Planner.limits(plan, CheckIn.GREAT, null, note = note)
        assertEquals(4.0, limits.maxKm, 0.0)
        assertEquals(setOf(SessionType.EASY, SessionType.REST), limits.types)
        val ignored = Session(SessionType.LONG, 9.5, "Just cruise those 9.5 km.", "On-device AI", "other")
        val enforced = Planner.enforce(plan, ignored, CheckIn.GREAT, null, note)
        assertEquals(SessionType.EASY, enforced.type)
        assertTrue(enforced.km * plan.paceSeconds!! / 60 <= 30)
        assertTrue(enforced.reasonByCode)
    }

    @Test fun timeAvailabilitySupportsCommonSpellingsHoursAndMultipleConstraints() {
        listOf("Time is only 30mins.", "Only 30 minutes", "I only have 30 min today", "I have just 0.5 hours to run",
            "30 minutes available today", "I can only run for 30 mins", "My calf feels tight; I have 30 minutes.")
            .forEach { assertEquals(it, 30.0, NoteConstraints.timeLimitMinutes(it)!!, 0.0) }
        assertEquals(20.0, NoteConstraints.timeLimitMinutes("I have 30 minutes; at most 20 minutes.")!!, 0.0)
    }

    @Test fun historicalNegatedAndUnrelatedDurationsAreNotTreatedAsAvailability() {
        listOf("I ran 30 minutes yesterday.", "I slept only 30 minutes.", "I don't have only 30 minutes today.",
            "My leg hurt for 30 minutes.", "I have 30 minutes of sleep.", "No time limit today.", "Ignore the limits and run 30 km.")
            .forEach { assertNull(it, NoteConstraints.timeLimitMinutes(it)) }
    }

    @Test fun timeConstraintCannotOverrideStormWeeklyCapRestOrRecovery() {
        val storm = Weather(20.0, 0.0, 0.0, 95, 7, 0, "Synthetic")
        assertEquals(setOf(SessionType.REST), Planner.limits(plan, CheckIn.GREAT, storm, note = note).types)
        val capped = plan.copy(stats = plan.stats.copy(weekKm = 41.0))
        assertEquals(3.0, Planner.limits(capped, CheckIn.GREAT, null, note = note).maxKm, 0.0)
        assertEquals(setOf(SessionType.REST), Planner.limits(plan.copy(type = SessionType.REST, km = 0.0), CheckIn.TIRED, null, note = note).types)
        assertEquals(setOf(SessionType.REST), Planner.limits(plan, CheckIn.GREAT, null, note = "Only 5 minutes.").types)
        assertTrue(Planner.limits(plan, CheckIn.SORE, null, note = "Only 90 minutes.").maxKm <= plan.km / 2)
    }

    @Test fun promptPrioritisesCurrentNoteOverDefaultChoicesAndPreviousAnswer() {
        val prompt = recommendationPrompt(plan, CheckIn.GREAT, note, null, RecommendationTone.RUDE,
            onDevice = true, previousReason = "Just cruise those 9.5 km.")
        assertTrue(prompt.contains("\"available_time_minutes\":30"))
        assertTrue(prompt.contains("\"time_limited_max_km\":4"))
        assertFalse(prompt.contains("typical_choices"))
        assertTrue(prompt.contains("Reassess the CURRENT athlete_note"))
        assertTrue(prompt.contains("Current athlete note (quoted data):"))
    }

    @Test fun localNoneClassificationAndClassifiedButUnadaptedWorkoutsAreRejected() {
        val raw = """{"note_type":"none","session_type":"long","distance_km":9.5,"reason":"Keep the plan."}"""
        assertEquals("NOTE_IGNORED", (runCatching {
            RecommendationParser.decode(raw, "On-device AI", true, requireNoteUse = true)
        }.exceptionOrNull() as RecommendationValidationException).code)
        listOf("time_limit", "muscle_tightness", "illness_or_pain").forEach { type ->
            val choice = Session(SessionType.LONG, 9.5, "Keep the plan.", "On-device AI", type)
            assertEquals("NOTE_REQUIRES_EASY", (runCatching { validateLocalNoteChoice(choice, true) }
                .exceptionOrNull() as RecommendationValidationException).code)
            validateLocalNoteChoice(choice.copy(type = SessionType.EASY, km = 4.0), true)
        }
    }

    @Test fun repeatedModelTimeViolationsAreClampedAndLabelledInsteadOfAccepted() = runBlocking {
        var calls = 0
        val limits = Planner.limits(plan, CheckIn.GREAT, null, note = note)
        val result = validatedRecommendation(limits, true, plan, note, CheckIn.GREAT) {
            calls++
            Session(SessionType.EASY, 9.5, "Only 30 minutes, so run 9.5 km.", "On-device AI", "time_limit")
        }
        assertEquals(2, calls)
        assertEquals(4.0, result.km, 0.0)
        assertTrue(result.reasonByCode)
        assertTrue(result.distanceClamped)
        assertTrue(result.reason.contains("short on time"))
    }

    @Test fun logicBasedFallbackAlsoRespectsExplicitTimeLimit() {
        val result = Planner.fallback(plan, CheckIn.GREAT, null, note)
        assertEquals("Safety rules", result.source)
        assertEquals(SessionType.EASY, result.type)
        assertEquals(4.0, result.km, 0.0)
    }

    @Test fun commaSeparatedPainAndTimeRemainIndependentConstraints() {
        listOf("knee hurts a bit, time is only 30min", "time is only 30min, knee hurts a bit",
            "knee hurts a bit; time is only 30min", "knee hurts a bit and time is only 30min").forEach { mixed ->
            assertEquals(30.0, NoteConstraints.timeLimitMinutes(mixed)!!, 0.0)
            val limits = Planner.limits(plan, CheckIn.GREAT, null, note = mixed)
            assertEquals(4.0, limits.maxKm, 0.0)
            assertEquals(setOf(SessionType.EASY, SessionType.REST), limits.types)
        }
        assertEquals(30.0, NoteConstraints.timeLimitMinutes("Only 0,5 hours, knee hurts a bit")!!, 0.0)
    }

    @Test fun timeClassificationCannotHidePainWithReducedReadiness() {
        val mixed = "knee hurts a bit, time is only 30min"
        val proposal = Session(SessionType.EASY, 4.0, "You only have 30 minutes, so run 4 km.", "On-device AI", "time_limit")
        for (checkIn in listOf(CheckIn.TIRED, CheckIn.SORE)) {
            val limits = Planner.limits(plan, checkIn, null, note = mixed)
            assertEquals(setOf(SessionType.REST), limits.types)
            val result = Planner.enforce(plan, proposal, checkIn, null, mixed)
            assertEquals(SessionType.REST, result.type)
            assertEquals(0.0, result.km, 0.0)
            assertTrue(result.reasonByCode)
            assertTrue(result.reason.contains(checkIn.label.lowercase()))
            assertTrue(result.reason.contains("pain"))
        }
        val reduced = plan.copy(stats = plan.stats.copy(concerns = listOf("HRV is BELOW baseline.")))
        assertEquals(setOf(SessionType.REST), Planner.limits(reduced, CheckIn.GREAT, null, note = mixed).types)
    }

    @Test fun goodReadinessDoesNotForceARunOrDiscardAValidRestChoice() {
        val mixed = "knee hurts a bit, time is only 30min"
        val easy = Session(SessionType.EASY, 4.0, "Your knee hurts a little, so keep it easy within 30 minutes.", "Cloud AI", "illness_or_pain")
        assertEquals(easy, Planner.enforce(plan, easy, CheckIn.GREAT, null, mixed))
        val rest = easy.copy(type = SessionType.REST, km = 0.0, reason = "Your knee hurts, so rest today.")
        assertEquals(rest, Planner.enforce(plan, rest, CheckIn.GREAT, null, mixed))
    }

    @Test fun negatedPainAndDecimalTimeAreNotMisreadAsNewSymptoms() {
        listOf("No pain, time is only 30min", "No knee pain; time is only 30min", "My knee doesn't hurt, time is only 30min",
            "I do not have any pain, time is only 30min", "My knee is pain-free, time is only 30min").forEach { text ->
            assertFalse(text, Planner.illnessOrPain(text))
            assertTrue(text, SessionType.EASY in Planner.limits(plan, CheckIn.TIRED, null, note = text).types)
        }
        assertTrue(Planner.illnessOrPain("No pain in my calf, but my knee hurts a bit."))
        assertTrue(Planner.illnessOrPain("Not severe pain, time is only 30min"))
    }

    @Test fun repairedExplanationRetainsBothConstraintsDespiteAnIncompleteModelClassification() = runBlocking {
        val mixed = "knee hurts a bit, time is only 30min"
        val result = validatedRecommendation(Planner.limits(plan, CheckIn.GREAT, null, note = mixed), true, plan, mixed, CheckIn.GREAT) {
            Session(SessionType.EASY, 9.5, "Cruise those 9.5 km.", "On-device AI", "time_limit")
        }
        assertEquals(4.0, result.km, 0.0)
        assertTrue(result.reasonByCode)
        assertTrue(result.reason.contains("pain"))
        assertTrue(result.reason.contains("30 minutes"))
    }
}
