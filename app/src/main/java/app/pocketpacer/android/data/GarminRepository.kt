package app.pocketpacer.android.data

import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URI
import java.time.LocalDate

class GarminImportException(message: String) : Exception(message)
data class GarminProgress(val done: Int, val total: Int, val step: String)
internal data class GarminResponse(val status: Int, val body: String)
internal fun interface GarminTransport {
    suspend fun request(method: String, path: String, authorization: String, accept: String): GarminResponse
}

/** The only credential destination. Native Android requests do not require the website's CORS relay. */
internal class GarminHttpsTransport : GarminTransport {
    override suspend fun request(method: String, path: String, authorization: String, accept: String): GarminResponse = withContext(Dispatchers.IO) {
        require(path.startsWith('/') && !path.startsWith("//"))
        val connection = URI("https://personal.connectapi.garmin.com$path").toURL().openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.instanceFollowRedirects = false // Never forward credentials to a redirect target.
        connection.useCaches = false
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("Authorization", authorization)
        connection.setRequestProperty("Accept", accept)
        try {
            currentCoroutineContext().ensureActive()
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val result = StringBuilder(); val buffer = CharArray(8192)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = reader.read(buffer); if (count < 0) break
                    if (result.length + count > 10_000_000) throw GarminImportException("Garmin returned too much data. Try again later.")
                    result.append(buffer, 0, count)
                }
                result.toString()
            } ?: ""
            currentCoroutineContext().ensureActive()
            GarminResponse(status, body)
        } catch (e: CancellationException) { throw e }
        catch (e: GarminImportException) { throw e }
        catch (_: Exception) { throw GarminImportException("Couldn't reach Garmin. Check your connection and try again.") }
        finally { connection.disconnect() }
    }
}

class GarminRepository internal constructor(
    private val transport: GarminTransport,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    constructor() : this(GarminHttpsTransport())

    /** Returns only allowlisted JSON. Raw responses, the API key and bearer token are never persisted. */
    suspend fun import(apiKey: String, today: LocalDate = LocalDate.now(), progress: (GarminProgress) -> Unit): String = withTimeout(180000) {
        val key = apiKey.trim()
        if (key.isEmpty() || key.length > 4096 || key.any { it.code !in 33..126 })
            throw GarminImportException("Copy the complete personal API key from Garmin Connect; it must contain no spaces or line breaks.")
        suspend fun call(method: String, path: String, auth: String, accept: String): GarminResponse {
            repeat(4) { attempt ->
                currentCoroutineContext().ensureActive()
                val response = transport.request(method, path, auth, accept)
                if (response.status != 429) return response
                if (attempt == 3) throw GarminImportException("Garmin is limiting requests. Wait a few minutes, then try again.")
                val seconds = runCatching { JSONObject(response.body).optInt("retryInSeconds", 20) }.getOrDefault(20).coerceIn(1, 60)
                progress(GarminProgress(0, 15, "Garmin rate limit; retrying in ${seconds}s"))
                pause(seconds * 1000L + 500)
            }
            error("Unreachable")
        }
        val exchange = call("POST", "/personalapitoken-service/personal-api/personal-api-key/token", "ApiKey $key", "*/*")
        if (exchange.status in setOf(400, 401, 403)) throw GarminImportException("Garmin rejected this personal API key. Check that it is complete and hasn't expired.")
        if (exchange.status !in 200..299) throw GarminImportException("Garmin couldn't sign in (HTTP ${exchange.status}). Try again later.")
        val token = exchange.body.trim()
        if (token.isEmpty() || token.any { it.code !in 33..126 }) throw GarminImportException("Garmin returned an invalid sign-in response.")
        var done = 0
        fun step(label: String) = progress(GarminProgress(++done, 15, label))
        step("Signed in")
        suspend fun get(path: String): Any? {
            val response = call("GET", path, "Bearer $token", "application/json")
            if (response.status == 204) return null
            if (response.status in setOf(401, 403)) throw GarminImportException("Garmin refused access to training data. Check the key's access and expiry, then try again.")
            if (response.status !in 200..299) throw GarminImportException("Garmin couldn't read training data (HTTP ${response.status}). Try again later.")
            return try { if (response.body.isBlank()) null else JSONTokener(response.body).nextValue() }
            catch (_: Exception) { throw GarminImportException("Garmin returned an unreadable response. Try again later.") }
        }
        val start = today.minusDays(83)
        val chunks = generateSequence(start) { it.plusDays(28) }.takeWhile { !it.isAfter(today) }
            .map { it to minOf(it.plusDays(27), today) }.toList()
        val activities = JSONArray()
        for (offset in 0 until 300 step 100) {
            val page = get("/activitylist-service/activities/search/activities?start=$offset&limit=100&startDate=$start&endDate=$today")
            if (page == null) break
            if (page !is JSONArray) throw GarminImportException("Garmin returned an unreadable activity list. Try again later.")
            for (i in 0 until page.length()) activities.put(page.getJSONObject(i))
            if (page.length() < 100) break
        }
        step("Activities")
        suspend fun ranged(label: String, path: (LocalDate, LocalDate) -> String): JSONArray {
            val out = JSONArray()
            chunks.forEach { (s, e) ->
                when (val value = get(path(s, e))) {
                    is JSONArray -> for (i in 0 until value.length()) out.put(value.getJSONObject(i))
                    is JSONObject -> out.put(value)
                    null, JSONObject.NULL -> Unit
                    else -> throw GarminImportException("Garmin returned unreadable $label data. Try again later.")
                }
                step(label)
            }
            return out
        }
        val raw = JSONObject().put("start", start.toString()).put("end", today.toString()).put("activities", activities)
            .put("dailySummaries", ranged("Daily summaries") { s, e -> "/usersummary-service/v2/dailysummaries?startDate=$s&endDate=$e" })
            .put("sleepSummaries", ranged("Sleep") { s, e -> "/sleep-service/sleep/dailySleepSummariesByDate?startDate=$s&endDate=$e" })
            .put("hrvSummaries", ranged("HRV") { s, e -> "/hrv-service/hrv/daily/$s/$e" })
            .put("vo2max", ranged("VO2 max") { s, e -> "/metrics-service/metrics/maxmet/daily/$s/$e" })
        val zones = get("/biometric-service/heartRateZones/v2")
        if (zones != null && zones != JSONObject.NULL && zones !is JSONArray) throw GarminImportException("Garmin returned unreadable heart-rate zones.")
        raw.put("heartRateZones", zones ?: JSONArray())
        step("Anonymising on this device")
        currentCoroutineContext().ensureActive()
        val clean = try { GarminAnonymizer.convert(raw) }
            catch (_: Exception) { throw GarminImportException("Garmin data couldn't be safely imported. Your previous data is unchanged.") }
        val parsed = TrainingData.parse(clean, today)
        if (parsed.activities.isEmpty() && parsed.daily.isEmpty()) throw GarminImportException("Garmin returned no activities or daily data for the last 12 weeks.")
        clean
    }
}
