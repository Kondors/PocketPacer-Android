package app.pocketpacer.android.plan

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WebPolicyParityTest {
    private val fixture = JSONObject(javaClass.getResource("/parity/web-policy.json")!!.readText())
    private fun plan(type: SessionType = SessionType.TEMPO, concerns: Int = 0, weekKm: Double = 20.0, completed: Boolean = false, consecutive: Int = 0): Plan {
        val facts = listOf("HRV is BELOW baseline.", "Sleep is WELL UNDER need.").take(concerns)
        val stats = Stats(weekKm, 40.0, 60.0, 40.0, 20.0, null, null, null, null, null, null, null, null,
            facts, emptyList(), 40.0, false, 8.0, consecutive, completed)
        return Plan(type, if (type == SessionType.REST) 0.0 else 8.0, "Training history plan.", stats,
            SessionType.entries.associateWith { it.label }, 360.0, Slot.MORNING, 7)
    }

    @Test fun weeklyVolumeMatchesWebFixtures() {
        val cases = fixture.getJSONArray("weekly")
        repeat(cases.length()) { i ->
            val row = cases.getJSONObject(i); val weeks = row.getJSONArray("weeks")
            val result = weeklyVolume(List(weeks.length()) { weeks.getDouble(it) }); val e = row.getJSONObject("expected")
            assertEquals("usual case $i", e.getDouble("usualKm"), result.usualKm, .00001)
            assertEquals("target case $i", e.getDouble("targetKm"), result.targetKm, .00001)
            assertEquals("cap case $i", e.getDouble("capKm"), result.capKm, .00001)
            assertEquals(e.getBoolean("comeback"), result.comeback)
        }
    }

    @Test fun currentDemoPlansMatchWebAcrossAllSlots() {
        val data = app.pocketpacer.android.data.TrainingData.parse(java.io.File("src/main/assets/demo.json").readText())
        val cases = fixture.getJSONArray("demoPlans")
        repeat(cases.length()) { i ->
            val row = cases.getJSONObject(i)
            val plan = Planner.plan(data, java.time.LocalDate.parse(row.getString("date")), Slot.valueOf(row.getString("slot").uppercase()))
            assertEquals(row.getString("slot"), row.getString("type").uppercase(), plan.type.name)
            assertEquals(row.getString("slot"), row.getDouble("km"), plan.km, .00001)
            assertEquals(row.getDouble("target"), plan.stats.targetKm, .051)
            assertEquals(row.getDouble("cap"), plan.stats.capKm, .051)
            assertEquals(row.getDouble("week"), plan.stats.weekKm, .051)
        }
    }

    @Test fun noteAndReadinessBoundsMatchWebFixtures() {
        val cases = fixture.getJSONArray("bounds")
        repeat(cases.length()) { i ->
            val row = cases.getJSONObject(i); val e = row.getJSONObject("expected")
            val p = plan(SessionType.valueOf(row.getString("type").uppercase()), row.optInt("concerns"), row.optDouble("weekKm", 20.0), row.optBoolean("completed"), row.optInt("consecutive"))
            val weather = if (row.optBoolean("warning")) Weather(30.0, 0.0, 0.0, 0, 7, 0, "Synthetic") else null
            val actual = Planner.limits(p, CheckIn.valueOf(row.getString("checkIn").uppercase()), weather, row.optBoolean("hasNote"))
            val types = e.getJSONArray("types")
            assertEquals(row.getString("name"), List(types.length()) { SessionType.valueOf(types.getString(it).uppercase()) }.toSet(), actual.types)
            assertEquals(row.getString("name"), e.getDouble("minKm"), actual.minKm, .00001)
            assertEquals(row.getString("name"), e.getDouble("maxKm"), actual.maxKm, .00001)
            assertEquals(e.getString("readiness").uppercase(), actual.readiness.name)
        }
    }

    @Test fun restRunNeedsANoteAndAIClassification() {
        val p = plan(SessionType.REST)
        val proposal = Session(SessionType.EASY, 6.0, "A short easy run.", "On-device AI", "wants_more")
        assertEquals(SessionType.REST, Planner.enforce(p, proposal, CheckIn.GREAT, null).type)
        assertEquals(SessionType.EASY, Planner.enforce(p, proposal, CheckIn.GREAT, null, "I want to run.").type)
        assertEquals(SessionType.REST, Planner.enforce(p, proposal.copy(noteType = "other"), CheckIn.GREAT, null, "A note.").type)
        assertEquals(SessionType.REST, Planner.fallback(p, CheckIn.GREAT, null).type)
    }

    @Test fun requestCannotBypassRecoveryCompletedRunStormIllnessOrWeeklyCap() {
        val p = plan(SessionType.REST)
        val proposal = Session(SessionType.EASY, 6.0, "Easy request.", "Cloud AI", "wants_more")
        for (blocked in listOf(plan(SessionType.REST, concerns = 1), plan(SessionType.REST, completed = true), plan(SessionType.REST, weekKm = 59.0)))
            assertEquals(SessionType.REST, Planner.enforce(blocked, proposal, CheckIn.GREAT, null, "I want to run.").type)
        assertEquals(SessionType.REST, Planner.enforce(p, proposal, CheckIn.TIRED, null, "I want to run.").type)
        assertEquals(SessionType.REST, Planner.enforce(p, proposal, CheckIn.GREAT, null, "I want to run but my knee hurts.").type)
        assertEquals(SessionType.REST, Planner.enforce(p, proposal, CheckIn.GREAT, Weather(20.0, 0.0, 0.0, 95, 7, 0, "Synthetic"), "I want to run.").type)
        val capped = Planner.enforce(plan(SessionType.REST, weekKm = 58.0), proposal, CheckIn.GREAT, null, "I want to run.")
        assertEquals(2.0, capped.km, 0.0)
    }

    @Test fun blockersExplainWhyRestStands() {
        assertTrue(Planner.optionalRunBlocker(plan(SessionType.REST, concerns = 1), CheckIn.GREAT)!!.contains("HRV"))
        assertTrue(Planner.optionalRunBlocker(plan(SessionType.REST, completed = true), CheckIn.GREAT)!!.contains("already ran"))
        assertTrue(Planner.optionalRunBlocker(plan(SessionType.REST, weekKm = 59.0), CheckIn.GREAT)!!.contains("safe limit"))
    }
}
