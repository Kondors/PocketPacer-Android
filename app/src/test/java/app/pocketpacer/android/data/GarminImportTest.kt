package app.pocketpacer.android.data

import app.pocketpacer.android.plan.Planner
import app.pocketpacer.android.plan.Slot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class GarminImportTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource("garmin/$name.json")!!.readText()
    private val today = LocalDate.of(2026, 11, 22)
    private fun raw() = JSONObject(fixture("synthetic-raw"))
    private fun canonical(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> value.keys().asSequence().sorted().associateWith { canonical(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { canonical(value.get(it)) }
        is Number -> java.math.BigDecimal(value.toString()).stripTrailingZeros()
        else -> value
    }

    @Test fun conversionMatchesTheOriginalWebsiteAllowlistAndUnits() {
        val expected = JSONObject(fixture("website-expected"))
        val actual = JSONObject(GarminAnonymizer.convert(raw()))
        assertEquals("Kotlin conversion must match the website's reference output", canonical(expected), canonical(actual))
        val run = (0 until actual.getJSONArray("activities").length()).map { actual.getJSONArray("activities").getJSONObject(it) }.first { it.getString("type") == "running" }
        assertEquals("Easy Run", run.getString("name"))
        assertEquals(8.94, run.getDouble("distanceKm"), .0001)
        assertEquals(50.7, run.getDouble("movingMin"), .0001)
        assertEquals(-2, run.getInt("day"))
        assertEquals(21, run.getInt("startHour"))
    }

    @Test fun personalFieldsAndUnknownFutureFieldsCannotCrossTheBoundary() {
        val raw = raw().put("futurePrivateField", "PRIVATE_FUTURE")
        raw.getJSONArray("activities").getJSONObject(0).put("newField", JSONObject().put("gpsTrack", "PRIVATE_GPS"))
        val clean = GarminAnonymizer.convert(raw)
        assertFalse(clean.contains("PRIVATE_"))
        listOf("activityId", "userId", "deviceId", "startLatitude", "startLongitude", "locationName", "fullName", "weight", "bmi", "readings", "newField", "futurePrivateField").forEach {
            assertFalse("Forbidden raw field $it", clean.contains("\"$it\""))
        }
        val data = TrainingData.parse(clean, today)
        Slot.entries.forEach { assertFalse(Planner.plan(data, today, it).toString().contains("PRIVATE_")) }
    }

    @Test fun importedRecoveryKeepsItsRealAge() {
        val clean = GarminAnonymizer.convert(raw())
        val plan = Planner.plan(TrainingData.parse(clean, today.plusDays(2)), today.plusDays(2), Slot.MORNING)
        assertNull(plan.stats.sleepMin); assertNull(plan.stats.hrv)
    }

    private data class Call(val method: String, val path: String, val auth: String, val accept: String)
    private fun transport(calls: MutableList<Call>) = GarminTransport { method, path, auth, accept ->
        calls.add(Call(method, path, auth, accept))
        when {
            method == "POST" -> GarminResponse(200, "test-bearer")
            path.startsWith("/activitylist-service") -> GarminResponse(200, raw().getJSONArray("activities").toString())
            path.startsWith("/biometric-service") -> GarminResponse(200, raw().getJSONArray("heartRateZones").toString())
            !path.contains("2026-11-22") -> GarminResponse(200, "[]")
            else -> {
                val key = when {
                    path.startsWith("/usersummary-service") -> "dailySummaries"
                    path.startsWith("/sleep-service") -> "sleepSummaries"
                    path.startsWith("/hrv-service") -> "hrvSummaries"
                    else -> "vo2max"
                }
                GarminResponse(200, raw().getJSONArray(key).toString())
            }
        }
    }

    @Test fun repositoryOnlyReturnsAnonymizedDataAndUsesTheKeyOnlyForExchange(): Unit = runBlocking {
        val calls = mutableListOf<Call>(); val progress = mutableListOf<GarminProgress>()
        val clean = GarminRepository(transport(calls)).import("GCDC_test-only", today, progress::add)
        assertEquals(canonical(JSONObject(fixture("website-expected"))), canonical(JSONObject(clean)))
        assertEquals(15, calls.size)
        assertEquals("POST", calls.first().method)
        assertEquals("ApiKey GCDC_test-only", calls.first().auth)
        assertTrue(calls.drop(1).all { it.method == "GET" && it.auth == "Bearer test-bearer" })
        assertTrue(calls.all { !it.path.contains("GCDC_test-only") && !it.path.contains("test-bearer") })
        assertFalse(clean.contains("GCDC_test-only")); assertFalse(clean.contains("test-bearer"))
        assertEquals(15, progress.last().done)
        assertTrue(calls.filter { it.path.startsWith("/sleep-service") }.all {
            val s = LocalDate.parse(it.path.substringAfter("startDate=").substringBefore('&'))
            val e = LocalDate.parse(it.path.substringAfter("endDate="))
            java.time.temporal.ChronoUnit.DAYS.between(s, e) <= 27
        })
    }

    @Test fun rejectedKeyDoesNotLeakResponseOrCredential(): Unit = runBlocking {
        val repository = GarminRepository(GarminTransport { _, _, _, _ -> GarminResponse(403, "PRIVATE_RESPONSE GCDC_secret") })
        try { repository.import("GCDC_secret", today) {}; fail("Expected rejection") }
        catch (e: GarminImportException) { assertTrue(e.message!!.contains("rejected")); assertFalse(e.message!!.contains("GCDC_secret")); assertFalse(e.message!!.contains("PRIVATE_RESPONSE")) }
    }

    @Test fun malformedKeyIsRejectedBeforeAnyNetworkCall(): Unit = runBlocking {
        var called = false
        val repository = GarminRepository(GarminTransport { _, _, _, _ -> called = true; error("No network expected") })
        listOf("", "GCDC_…", "GCDC_key\r\nInjected: value").forEach { key ->
            try { repository.import(key, today) {}; fail("Expected invalid key") } catch (_: GarminImportException) { }
        }
        assertFalse(called)
    }

    @Test fun rateLimitRetriesAreBoundedAndUseServerWait(): Unit = runBlocking {
        val calls = mutableListOf<Call>(); val base = transport(calls); val waits = mutableListOf<Long>(); var attempts = 0
        val retrying = GarminTransport { method, path, auth, accept ->
            if (method == "POST" && attempts++ < 2) GarminResponse(429, "{\"retryInSeconds\":2}") else base.request(method, path, auth, accept)
        }
        val clean = GarminRepository(retrying) { waits.add(it) }.import("GCDC_test", today) {}
        assertFalse(clean.contains("PRIVATE_")); assertEquals(listOf(2500L, 2500L), waits)
        var limitedCalls = 0
        val limited = GarminRepository(GarminTransport { _, _, _, _ -> limitedCalls++; GarminResponse(429, "{}") }) {}
        try { limited.import("GCDC_test", today) {}; fail("Expected rate limit") } catch (_: GarminImportException) { }
        assertEquals(4, limitedCalls)
    }

    @Test fun cancellationStopsTheImport(): Unit = runBlocking {
        val repository = GarminRepository(GarminTransport { _, _, _, _ -> throw CancellationException("Cancelled") })
        try { repository.import("GCDC_test", today) {}; fail("Expected cancellation") } catch (_: CancellationException) { }
    }

    @Test fun emptyAccountIsNotInstalledAsAnImport(): Unit = runBlocking {
        val repository = GarminRepository(GarminTransport { method, _, _, _ -> if (method == "POST") GarminResponse(200, "token") else GarminResponse(204, "") })
        try { repository.import("GCDC_test", today) {}; fail("Expected empty import rejection") }
        catch (e: GarminImportException) { assertTrue(e.message!!.contains("no activities or daily data")) }
    }
}
