package app.pocketpacer.android.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.pow

/** Kotlin port of the website's garminConvert.ts allowlist. Never copy arbitrary raw fields. */
object GarminAnonymizer {
    private val workoutNames = listOf("Easy Run", "Progression Run", "Stride Repeats", "Benchmark Run",
        "Long Run", "Tempo Run", "Interval Run", "Recovery Run", "Threshold Run", "Hill Repeats", "Base Run")

    fun convert(raw: JSONObject): String {
        val start = LocalDate.parse(raw.getString("start"))
        val end = LocalDate.parse(raw.getString("end"))
        require(!start.isAfter(end))
        fun offset(date: String) = ChronoUnit.DAYS.between(end, LocalDate.parse(date.take(10))).toInt()
        fun field(o: JSONObject, path: String): Any? {
            var value: Any? = o
            path.split('.').forEach { key -> value = (value as? JSONObject)?.opt(key) }
            return value?.takeUnless { it == JSONObject.NULL }
        }
        fun number(o: JSONObject, path: String): Double? = (field(o, path) as? Number)?.toDouble()?.also { require(it.isFinite()) }
        fun rounded(value: Double?, decimals: Int = 0): Any = value?.let {
            val scale = 10.0.pow(decimals); floor(it * scale + .5) / scale
        } ?: JSONObject.NULL
        fun text(o: JSONObject, path: String): Any = field(o, path) as? String ?: JSONObject.NULL
        fun rows(array: JSONArray?): List<JSONObject> = if (array == null) emptyList() else List(array.length()) { array.getJSONObject(it) }
        fun flat(key: String, child: String) = rows(raw.optJSONArray(key)).flatMap { rows(it.optJSONArray(child)) }
        fun obj(vararg pairs: Pair<String, Any?>) = JSONObject().apply { pairs.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) } }
        fun byDay(values: List<JSONObject>) = JSONArray(values.sortedBy { it.getInt("day") })

        val activities = rows(raw.optJSONArray("activities")).map { a ->
            val timestamp = a.getString("startTimeLocal")
            val type = a.getJSONObject("activityType").getString("typeKey")
            val originalName = a.optString("activityName", "")
            val name = workoutNames.firstOrNull { originalName.contains(it) }
                ?: mapOf("running" to "Run", "walking" to "Walk", "strength_training" to "Strength")[type] ?: "Activity"
            val km = (number(a, "distance") ?: 0.0) / 1000
            val moving = number(a, "movingDuration")
            val speed = number(a, "avgGradeAdjustedSpeed")
            obj("day" to offset(timestamp), "startHour" to timestamp.substring(11, 13).toInt(),
                "type" to type, "name" to name, "distanceKm" to rounded(km, 2),
                "durationMin" to rounded(a.getDouble("duration") / 60, 1),
                "movingMin" to rounded(moving?.div(60), 1),
                "avgPaceSecPerKm" to rounded(if (km > .2) moving?.div(km) else null),
                "avgGradeAdjustedPaceSecPerKm" to rounded(speed?.takeIf { it > 0 }?.let { 1000 / it }),
                "elevationGainM" to rounded(number(a, "elevationGain")),
                "avgHr" to rounded(number(a, "averageHR")), "maxHr" to rounded(number(a, "maxHR")),
                "avgCadenceSpm" to rounded(number(a, "averageRunningCadenceInStepsPerMinute")),
                "avgPowerW" to rounded(number(a, "avgPower")), "avgStrideCm" to rounded(number(a, "avgStrideLength"), 1),
                "avgGroundContactMs" to rounded(number(a, "avgGroundContactTime")),
                "avgVerticalOscillationCm" to rounded(number(a, "avgVerticalOscillation"), 1),
                "aerobicTrainingEffect" to rounded(number(a, "aerobicTrainingEffect"), 1),
                "anaerobicTrainingEffect" to rounded(number(a, "anaerobicTrainingEffect"), 1),
                "trainingEffectLabel" to text(a, "trainingEffectLabel"),
                "trainingLoad" to rounded(number(a, "activityTrainingLoad")),
                "hrZoneMin" to JSONArray((1..5).map { rounded((number(a, "hrTimeInZone_$it") ?: 0.0) / 60, 1) }),
                "moderateIntensityMin" to (number(a, "moderateIntensityMinutes") ?: 0.0),
                "vigorousIntensityMin" to (number(a, "vigorousIntensityMinutes") ?: 0.0),
                "bodyBatteryChange" to number(a, "differenceBodyBattery"), "calories" to rounded(number(a, "calories")),
                // Like the website's live import, no activity-detail/workout endpoints are requested.
                "feel" to null, "rpe" to null, "planned" to null)
        }.sortedWith(compareBy({ it.getInt("day") }, { it.getInt("startHour") }))

        val dailyPaths = mapOf("steps" to "movement.steps.value", "stepGoal" to "movement.steps.goal",
            "restingHr" to "heartRate.restingValue", "minHr" to "heartRate.minValue", "maxHr" to "heartRate.maxValue",
            "stressAvg" to "stress.avgLevel", "bodyBatteryMin" to "bodyBattery.minValue", "bodyBatteryMax" to "bodyBattery.maxValue",
            "bodyBatteryCharged" to "bodyBattery.chargedValue", "bodyBatteryDrained" to "bodyBattery.drainedValue",
            "intensityMinModerate" to "intensityMinutes.moderate", "intensityMinVigorous" to "intensityMinutes.vigorous",
            "respirationAvg" to "respiration.avgValue", "caloriesActive" to "calories.burnedActive")
        val daily = flat("dailySummaries", "data").map { d ->
            obj("day" to offset(d.getString("calendarDate")), "stressQualifier" to text(d, "stress.qualifier")).apply {
                dailyPaths.forEach { (key, path) -> put(key, number(d, path) ?: JSONObject.NULL) }
            }
        }
        val sleep = rows(raw.optJSONArray("sleepSummaries")).filter {
            it.optString("calendarDate").isNotEmpty() && (number(it, "sleepTimeSeconds") ?: 0.0) > 0
        }.map { s ->
            obj("day" to offset(s.getString("calendarDate")), "totalMin" to rounded(s.getDouble("sleepTimeSeconds") / 60),
                "deepMin" to rounded((number(s, "deepSleepSeconds") ?: 0.0) / 60),
                "lightMin" to rounded((number(s, "lightSleepSeconds") ?: 0.0) / 60),
                "remMin" to rounded((number(s, "remSleepSeconds") ?: 0.0) / 60),
                "awakeMin" to rounded((number(s, "awakeSleepSeconds") ?: 0.0) / 60),
                "awakeCount" to number(s, "awakeCount"), "score" to number(s, "sleepScores.overall.value"),
                "quality" to text(s, "sleepScores.overall.qualifierKey"), "avgHr" to number(s, "avgHeartRate"),
                "avgStress" to number(s, "avgSleepStress"), "avgRespiration" to number(s, "averageRespirationValue"),
                "needMin" to number(s, "sleepNeed.actual"), "feedback" to text(s, "sleepScoreFeedback"))
        }
        val hrv = flat("hrvSummaries", "hrvSummaries").map { h ->
            obj("day" to offset(h.getString("calendarDate")), "lastNightAvg" to number(h, "lastNightAvg"),
                "lastNight5MinHigh" to number(h, "lastNight5MinHigh"), "weeklyAvg" to number(h, "weeklyAvg"),
                "baselineLow" to number(h, "baseline.balancedLow"), "baselineHigh" to number(h, "baseline.balancedUpper"),
                "status" to text(h, "status"))
        }
        val vo2max = rows(raw.optJSONArray("vo2max")).filter { field(it, "generic.calendarDate") is String }.map { v ->
            obj("day" to offset(field(v, "generic.calendarDate") as String), "value" to number(v, "generic.vo2MaxPreciseValue"))
        }
        val z = raw.optJSONArray("heartRateZones")?.optJSONObject(0)
        val zones = z?.let { obj("method" to text(it, "trainingMethod"),
            "floors" to JSONArray((1..5).map { n -> it.getInt("zone${n}Floor") }),
            "max" to it.getInt("maxHeartRateUsed"), "lactateThreshold" to number(it, "lactateThresholdHeartRateUsed")) }
        // anchorDate is retained locally for data aging, never included in the AI's input.
        val converted = obj("version" to 1, "anchorDate" to end.toString(),
            "note" to "Anonymised Garmin import. Day offsets are relative to the export date.",
            "range" to obj("fromDay" to ChronoUnit.DAYS.between(end, start).toInt(), "toDay" to 0),
            "units" to obj("distance" to "km", "pace" to "sec/km", "duration" to "min"), "hrZones" to zones,
            "activities" to JSONArray(activities), "daily" to byDay(daily), "sleep" to byDay(sleep),
            "hrv" to byDay(hrv), "vo2max" to byDay(vo2max)).toString()
        TrainingData.parse(converted, end) // Validate the sanitised boundary before any consumer sees it.
        return converted
    }
}
