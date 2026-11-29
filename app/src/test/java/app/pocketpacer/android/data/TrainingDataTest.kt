package app.pocketpacer.android.data

import app.pocketpacer.android.plan.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TrainingDataTest {
    private val json = File("src/main/assets/demo.json").readText()
    @Test fun bundledDemoDeclaresAlteredHealthValues() {
        assertTrue(JSONObject(json).getString("note").contains("Values altered from real data"))
    }
    @Test fun bundledDemoLoadsAndPlansAllSlots() {
        val data = TrainingData.parse(json)
        assertEquals(34, data.activities.size)
        assertEquals(83, data.sleep.size)
        assertEquals(84, data.recovery.size)
        Slot.entries.forEach { slot ->
            val p = Planner.plan(data, LocalDate.of(2026, 11, 22), slot)
            assertTrue(p.km.isFinite() && p.km >= 0)
            assertTrue(p.km + p.stats.weekKm <= p.stats.capKm + .001)
        }
    }
    @Test fun importedDatesAgeWithoutRejuvenatingRecovery() {
        val anchored = JSONObject(json).put("anchorDate", "2026-11-20").toString()
        val today = LocalDate.of(2026, 11, 22)
        val data = TrainingData.parse(anchored, today)
        assertTrue(data.recovery.all { it.day <= -2 })
        val plan = Planner.plan(data, today, Slot.MORNING)
        assertNull(plan.stats.hrv); assertNull(plan.stats.sleepMin)
    }
    @Test fun unknownExportVersionIsRejected() {
        val invalid = JSONObject(json).put("version", 99)
        assertThrows(IllegalArgumentException::class.java) { TrainingData.parse(invalid.toString()) }
    }
    @Test fun negativeDistanceIsRejected() {
        val invalid = JSONObject(json)
        invalid.getJSONArray("activities").getJSONObject(0).put("distanceKm", -1)
        assertThrows(IllegalArgumentException::class.java) { TrainingData.parse(invalid.toString()) }
    }
}
