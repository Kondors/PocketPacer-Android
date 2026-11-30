package app.pocketpacer.android.data

import org.json.JSONObject
import java.time.LocalDate

data class Activity(val day: Int, val name: String, val type: String, val km: Double,
    val minutes: Double, val hr: Double?, val pace: Double?, val load: Double, val hard: Boolean,
    val startHour: Int, val easyLabel: Boolean = false)
data class Sleep(val day: Int, val minutes: Double, val need: Double?)
data class Recovery(val day: Int, val hrv: Double?, val low: Double?, val high: Double?)
data class Daily(val day: Int, val restingHr: Double?, val battery: Double?)
data class TrainingData(val activities: List<Activity>, val sleep: List<Sleep>,
    val recovery: List<Recovery>, val daily: List<Daily>, val zones: List<Int>, val maxHr: Int?,
    val fromDay: Int) {
    companion object {
        fun parse(json: String, today: LocalDate = LocalDate.now()): TrainingData {
            val root = JSONObject(json)
            require(root.getInt("version") == 1) { "Use a Pocket Pacer version 1 training export." }
            val shift = if (root.has("anchorDate"))
                java.time.temporal.ChronoUnit.DAYS.between(today, LocalDate.parse(root.getString("anchorDate"))).toInt() else 0
            fun rows(key: String): List<JSONObject> {
                val array = root.getJSONArray(key)
                require(array.length() <= 10000) { "Training export is too large." }
                return List(array.length()) { array.getJSONObject(it) }
            }
            fun day(o: JSONObject) = o.getInt("day").also { require(it <= 0 && it >= -3650) } + shift
            val zones = root.optJSONObject("hrZones")
            val floors = zones?.getJSONArray("floors")?.let { a -> List(a.length()) { a.getInt(it) } } ?: emptyList()
            require(floors.isEmpty() || (floors.size == 5 && floors.zipWithNext().all { it.first < it.second }))
            return TrainingData(
                rows("activities").map { o ->
                    val km = o.getDouble("distanceKm"); val minutes = o.getDouble("durationMin")
                    require(km.isFinite() && km in 0.0..1000.0 && minutes.isFinite() && minutes >= 0)
                    Activity(day(o), o.getString("name").take(200), o.getString("type"), km, minutes,
                        o.number("avgHr"), o.number("avgGradeAdjustedPaceSecPerKm") ?: o.number("avgPaceSecPerKm"),
                        o.number("trainingLoad") ?: 0.0,
                        o.optString("trainingEffectLabel") in setOf("TEMPO", "LACTATE_THRESHOLD", "VO2MAX", "ANAEROBIC_CAPACITY", "SPEED") ||
                            (o.number("aerobicTrainingEffect") ?: 0.0) >= 3.5 || (o.number("anaerobicTrainingEffect") ?: 0.0) >= 2,
                        o.getInt("startHour").also { require(it in 0..23) },
                        o.optString("trainingEffectLabel") in setOf("RECOVERY", "AEROBIC_BASE"))
                },
                rows("sleep").map { Sleep(day(it), it.getDouble("totalMin").also { n -> require(n in 0.0..1440.0) }, it.number("needMin")) },
                rows("hrv").map { Recovery(day(it), it.number("lastNightAvg"), it.number("baselineLow"), it.number("baselineHigh")) },
                rows("daily").map { Daily(day(it), it.number("restingHr"), it.number("bodyBatteryMax")) },
                floors, zones?.optInt("max"), root.getJSONObject("range").getInt("fromDay") + shift)
        }
    }
}

fun JSONObject.number(key: String): Double? = if (isNull(key) || !has(key)) null else getDouble(key).also { require(it.isFinite()) }
