package app.pocketpacer.android.plan

import app.pocketpacer.android.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PlannerTest {
    private val date = LocalDate.of(2026, 11, 25) // Wednesday
    private val activities = (1..56).filter { it % 2 == 0 }.map { day ->
        Activity(-day, "Easy run", "running", 8.0, 48.0, 135.0, 360.0, 90.0, false, 7)
    }
    private fun data(activities: List<Activity> = this.activities, poor: Boolean = false) = TrainingData(activities,
        listOf(Sleep(0, if (poor) 300.0 else 480.0, 480.0)),
        listOf(Recovery(0, if (poor) 30.0 else 65.0, 55.0, 75.0)),
        listOf(Daily(0, 50.0, 85.0)), listOf(100, 119, 139, 160, 180), 198, -84)

    @Test fun slotBoundaries() {
        assertNull(Slot.current(LocalTime.of(4, 59)))
        assertEquals(Slot.MORNING, Slot.current(LocalTime.of(5, 0)))
        assertEquals(Slot.MORNING, Slot.current(LocalTime.of(11, 59)))
        assertEquals(Slot.MIDDAY, Slot.current(LocalTime.of(12, 0)))
        assertEquals(Slot.MIDDAY, Slot.current(LocalTime.of(16, 59)))
        assertEquals(Slot.EVENING, Slot.current(LocalTime.of(17, 0)))
        assertEquals(Slot.EVENING, Slot.current(LocalTime.of(23, 59)))
        assertNull(Slot.current(LocalTime.MIDNIGHT))
    }
    @Test fun eveningNeverPromotesQuality() {
        val morning = Planner.plan(data(), date, Slot.MORNING)
        val evening = Planner.plan(data(), date, Slot.EVENING)
        assertTrue(morning.type.rank >= evening.type.rank)
        assertEquals(SessionType.EASY, evening.type)
        assertTrue(evening.km <= morning.km)
        assertEquals(morning.stats, evening.stats)
        val malicious = Session(SessionType.TEMPO, 200.0, "Go harder", "Cloud AI")
        val safe = Planner.enforce(evening, malicious, CheckIn.GREAT, null)
        assertEquals(SessionType.EASY, safe.type)
        assertTrue(safe.km <= evening.km)
    }
    @Test fun soreAndPoorRecoveryHalveDistance() {
        val plan = Planner.plan(data(), date, Slot.MORNING)
        val sore = Planner.enforce(plan, Session(SessionType.TEMPO, 100.0, "More", "AI"), CheckIn.SORE, null)
        assertTrue(sore.km <= plan.km / 2)
        assertTrue(sore.type in setOf(SessionType.EASY, SessionType.REST))
        val poor = Planner.plan(data(poor = true), date, Slot.MORNING)
        assertEquals(2, poor.stats.concerns.size)
        assertTrue(Planner.limits(poor, CheckIn.OK, null).maxKm <= poor.km / 2)
    }
    @Test fun tiredCannotHaveTempoOrStrides() {
        val limits = Planner.limits(Planner.plan(data(), date, Slot.MORNING), CheckIn.TIRED, null)
        assertFalse(SessionType.TEMPO in limits.types)
        assertFalse(SessionType.STRIDES in limits.types)
    }
    @Test fun completedRunRemainsRestAcrossSlots() {
        val data = data(activities + Activity(0, "Already ran", "running", 5.0, 30.0, null, null, 0.0, false, 7))
        Slot.entries.forEach { assertEquals(SessionType.REST, Planner.plan(data, date, it).type) }
    }
    @Test fun weeklyCapAndNonFiniteOutputs() {
        val plan = Planner.plan(data(), date, Slot.MORNING)
        assertTrue(plan.stats.targetKm <= plan.stats.lastWeekKm * 1.1 + .001)
        val absurd = Planner.enforce(plan, Session(SessionType.LONG, Double.NaN, "Run", "AI"), CheckIn.OK, null)
        assertEquals(SessionType.REST, absurd.type)
        assertEquals(0.0, absurd.km, 0.0)
        val long = Planner.enforce(plan, Session(plan.type, 500.0, "Run", "AI"), CheckIn.OK, null)
        assertTrue(long.km <= plan.km)
        assertTrue(plan.stats.weekKm + long.km <= plan.stats.capKm + .001)
    }
    @Test fun thunderstormForcesRest() {
        val p = Planner.plan(data(), date, Slot.MORNING)
        val storm = Weather(15.0, 10.0, 5.0, 95, 7, 0, "Test city")
        val safe = Planner.enforce(p, Session(p.type, p.km, "Run", "AI"), CheckIn.GREAT, storm)
        assertEquals(SessionType.REST, safe.type)
        assertTrue(safe.reason.contains("thunderstorm"))
    }
    @Test fun illnessWithReducedReadinessForcesRest() {
        val p = Planner.plan(data(), date, Slot.MORNING)
        val safe = Planner.enforce(p, Session(SessionType.EASY, 3.0, "Try easy", "AI", "illness_or_pain"), CheckIn.TIRED, null)
        assertEquals(SessionType.REST, safe.type)
    }
    @Test fun shiftWorkerBedtimeExcludesQuality() {
        val p = Planner.plan(data(), date, Slot.MORNING, bedtime = 10)
        assertTrue(p.type in setOf(SessionType.EASY, SessionType.REST))
    }
    @Test fun staleRecoveryIsNotCalledLastNight() {
        val stale = data().copy(sleep = listOf(Sleep(-3, 300.0, 480.0)), recovery = listOf(Recovery(-1, 20.0, 55.0, 75.0)))
        val p = Planner.plan(stale, date, Slot.MORNING)
        assertNull(p.stats.sleepMin); assertNull(p.stats.hrv)
        assertEquals(0, p.stats.concerns.size)
    }
}
