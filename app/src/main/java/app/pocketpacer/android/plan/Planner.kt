package app.pocketpacer.android.plan

import app.pocketpacer.android.data.TrainingData
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.*
import java.util.Locale

enum class SessionType(val label: String, val rank: Int) {
    REST("Rest & recover", 0), EASY("Easy run", 1), LONG("Long run", 2), STRIDES("Easy run + strides", 2), TEMPO("Tempo run", 3)
}
enum class CheckIn(val label: String) { GREAT("Great"), OK("OK"), TIRED("Tired"), SORE("Sore") }
enum class Slot(val label: String, val hour: Int) {
    MORNING("Morning", 7), MIDDAY("Midday", 12), EVENING("Evening", 18);
    companion object {
        fun current(time: LocalTime): Slot? = when (time.hour) { in 5..11 -> MORNING; in 12..16 -> MIDDAY; in 17..23 -> EVENING; else -> null }
    }
}
data class Stats(val weekKm: Double, val targetKm: Double, val capKm: Double, val lastWeekKm: Double,
    val last7Km: Double, val sleepMin: Double?, val sleepNeed: Double?, val hrv: Double?, val hrvLow: Double?,
    val hrvHigh: Double?, val restingHr: Double?, val rhrAverage: Double?, val battery: Double?,
    val concerns: List<String>, val normal: List<String>)
data class Plan(val type: SessionType, val km: Double, val reason: String, val stats: Stats,
    val targets: Map<SessionType, String>, val paceSeconds: Double?, val slot: Slot,
    val startHour: Int, val bedtime: Int = 22) {
    val target get() = targets.getValue(type)
    val durationMin get() = if (km == 0.0) 0 else (km * (paceSeconds ?: 390.0) / 60).roundToInt()
}
data class Limits(val types: Set<SessionType>, val minKm: Double, val maxKm: Double)
data class Session(val type: SessionType, val km: Double, val reason: String, val source: String,
    val noteType: String = "none")
data class Weather(val temperature: Double, val wind: Double, val rain: Double, val code: Int,
    val hour: Int, val fetchedAt: Long, val city: String) {
    val storm get() = code >= 95
    val warnings: List<String> get() = buildList {
        if (storm) add("Thunderstorm: rest instead of running outdoors.")
        if (temperature >= 28) add("Heat: reduce effort and distance.")
        if (temperature <= 0) add("Cold or ice: consider resting.")
        if (wind >= 40) add("Strong wind: reduce effort.")
        if (rain >= 5) add("Heavy rain: consider resting.")
    }
    val summary get() = "${temperature.roundToInt()}°C · ${wind.roundToInt()} km/h wind · ${rain} mm rain"
}

object Planner {
    const val POLICY_VERSION = "android-1"
    private fun half(n: Double) = floor(n * 2) / 2
    private fun median(xs: List<Double>): Double? {
        if (xs.isEmpty()) return null
        val a = xs.sorted(); return (a[(a.size - 1) / 2] + a[a.size / 2]) / 2
    }
    fun plan(data: TrainingData, date: LocalDate, slot: Slot, bedtime: Int = 22): Plan {
        val weekday = date.dayOfWeek.value - 1
        val runs = data.activities.filter { it.type == "running" && it.day <= 0 }
        val before = runs.filter { it.day < 0 }
        val recent = before.filter { it.day >= -28 }
        val weeks = (1..4).map { -weekday - 7 * it }.filter { it >= data.fromDay }.map { start ->
            runs.filter { it.day in start..start + 6 }.sumOf { it.km }
        }
        val lastWeek = weeks.firstOrNull() ?: 0.0
        val cap = max(10.0, lastWeek * 1.1)
        val target = min(max(weeks.takeIf { it.isNotEmpty() }?.average() ?: 0.0, lastWeek).takeIf { it > 0 } ?: cap, cap)
        val weekKm = runs.filter { it.day >= -weekday }.sumOf { it.km }
        val remaining = max(0.0, target - weekKm)
        val easy = median(recent.filter { Regex("easy|recovery|base", RegexOption.IGNORE_CASE).containsMatchIn(it.name) }.map { it.km })
            ?: median(recent.map { it.km }) ?: 6.0
        val consecutive = generateSequence(-1) { it - 1 }.takeWhile { day -> before.any { it.day == day } }.count()
        val sinceHard = before.filter { it.hard }.maxOfOrNull { it.day }?.let { -it }
        val sinceLong = before.filter { it.km >= max(12.0, easy * 1.5) }.maxOfOrNull { it.day }?.let { -it }
        var type: SessionType
        var reason: String
        when {
            runs.any { it.day == 0 } -> { type = SessionType.REST; reason = "You already ran today. Give that training time to settle." }
            remaining < 3 -> { type = SessionType.REST; reason = "This week's distance target is already covered." }
            consecutive >= 3 -> { type = SessionType.REST; reason = "You've run $consecutive days in a row. Make room for recovery." }
            sinceHard == 1 -> { type = SessionType.EASY; reason = "Yesterday was a hard session, so today stays easy." }
            weekday >= 5 && (sinceLong == null || sinceLong >= 6) -> { type = SessionType.LONG; reason = "The weekend leaves room for a patient, easy long run." }
            sinceHard == null || sinceHard >= 3 -> {
                type = if (recent.any { it.day >= -10 && it.name.contains("stride", true) }) SessionType.TEMPO else SessionType.STRIDES
                reason = "Your recent easy days leave room for some quality work." }
            else -> { type = SessionType.EASY; reason = "Keep an easy day between harder efforts." }
        }
        var km = when (type) {
            SessionType.REST -> 0.0
            SessionType.LONG -> min(max(easy * 1.5, target * .35), (recent.maxOfOrNull { it.km } ?: easy * 1.5) * 1.1)
            SessionType.TEMPO -> max(easy, 6.0)
            else -> easy
        }
        km = half(min(km, remaining))
        if (type == SessionType.LONG && km < easy * 1.2) type = SessionType.EASY
        if (km < 3) { type = SessionType.REST; km = 0.0 }
        if (slot != Slot.MORNING && type != SessionType.REST) {
            km = half(km * if (slot == Slot.MIDDAY) .9 else .75)
            type = if (km >= 2) SessionType.EASY else SessionType.REST
            if (type == SessionType.REST) km = 0.0
            reason = "A shorter, easy ${slot.label.lowercase()} alternative. $reason"
        }
        val usualHour = median(recent.map { it.startHour.toDouble() })?.roundToInt()
        val startHour = usualHour?.takeIf { Slot.current(LocalTime.of(it, 0)) == slot } ?: slot.hour
        val targets = SessionType.entries.associateWith { t ->
            if (t == SessionType.REST) "No running. A gentle walk or mobility is fine."
            else if (data.zones.size == 5) {
                if (t == SessionType.TEMPO) "Zone 3–4 · ${(data.zones[2] + data.zones[3]) / 2}–${(data.zones[3] + data.zones[4]) / 2} bpm"
                else "Zone 2 · ${data.zones[1]}–${data.zones[2] - 1} bpm · conversational"
            } else if (t == SessionType.TEMPO) "Comfortably hard; a few words at a time." else "Easy, conversational effort."
        }
        // Same pace/HR regression as the website. Never infer pace from workout names.
        val points = before.filter { it.day >= -56 && it.km >= 3 && it.hr != null && it.pace != null }
        val pace = if (points.size >= 6 && data.zones.size == 5) {
            val mx = points.map { it.hr!! }.average(); val my = points.map { it.pace!! }.average()
            val xx = points.sumOf { (it.hr!! - mx).pow(2) }
            val slope = if (xx > 0) points.sumOf { (it.hr!! - mx) * (it.pace!! - my) } / xx else 0.0
            val intercept = my - slope * mx
            val total = points.sumOf { (it.pace!! - my).pow(2) }
            val error = points.sumOf { (it.pace!! - (intercept + slope * it.hr!!)).pow(2) }
            if (slope < 0 && total > 0 && 1 - error / total >= .2)
                (intercept + slope * ((data.zones[1] + data.zones[2] - 1) / 2.0)).takeIf { it in 120.0..1200.0 } else null
        } else null
        // Four-hour bedtime exclusion also handles shift workers' morning bedtime.
        val finish = startHour + km * (pace ?: 390.0) / 3600
        val untilBed = ((bedtime - finish) % 24 + 24) % 24
        if (type.rank >= 2 && type != SessionType.LONG && untilBed < 4) {
            type = SessionType.EASY; reason = "An easy alternative keeps quality work clear of your stated bedtime."
        }
        val sleep = data.sleep.firstOrNull { it.day == 0 }
        val recovery = data.recovery.firstOrNull { it.day == 0 }
        val daily = data.daily.firstOrNull { it.day == 0 }
        val avgHr = data.daily.filter { it.day in -27..0 }.mapNotNull { it.restingHr }.takeIf { it.isNotEmpty() }?.average()
        val concerns = mutableListOf<String>(); val normal = mutableListOf<String>()
        if (recovery?.hrv != null && recovery.low != null) {
            if (recovery.hrv < recovery.low) concerns.add("HRV ${recovery.hrv} ms is BELOW the personal baseline ${recovery.low}–${recovery.high} ms.")
            else normal.add("HRV ${recovery.hrv} ms is within or above the personal baseline ${recovery.low}–${recovery.high} ms.")
        }
        if (sleep != null && sleep.need != null) {
            if (sleep.minutes < sleep.need - 60) concerns.add("Sleep ${sleep.minutes.toInt()} min is WELL UNDER the need ${sleep.need.toInt()} min.")
            else normal.add("Sleep ${sleep.minutes.toInt()} min is near or above the need ${sleep.need.toInt()} min.")
        }
        if (daily?.restingHr != null && avgHr != null) {
            if (daily.restingHr >= avgHr + 3) concerns.add("Resting HR ${daily.restingHr} bpm is HIGHER than the 28-day average ${decimal(avgHr)}.")
            else normal.add("Resting HR ${daily.restingHr} bpm is normal for the 28-day average ${decimal(avgHr)}.")
        }
        daily?.battery?.let { if (it < 50) concerns.add("Body Battery only reached $it of 100.") else normal.add("Body Battery reached $it of 100.") }
        val stats = Stats(weekKm, target, cap, lastWeek, runs.filter { it.day > -7 }.sumOf { it.km },
            sleep?.minutes, sleep?.need, recovery?.hrv, recovery?.low, recovery?.high, daily?.restingHr, avgHr, daily?.battery, concerns, normal)
        return Plan(type, km, reason, stats, targets, pace, slot, startHour, bedtime)
    }

    fun limits(plan: Plan, checkIn: CheckIn, weather: Weather?): Limits {
        if (plan.type == SessionType.REST || weather?.storm == true) return Limits(setOf(SessionType.REST), 0.0, 0.0)
        var types = SessionType.entries.filter { it == plan.type || it == SessionType.REST || (it.rank < plan.type.rank && it != SessionType.LONG) }.toSet()
        var maxKm = half(min(plan.km, max(0.0, plan.stats.capKm - plan.stats.weekKm)))
        val poor = checkIn == CheckIn.SORE || plan.stats.concerns.size >= 2
        if (poor) { types = types.filter { it == SessionType.REST || it == SessionType.EASY }.toSet(); maxKm = half(min(maxKm, plan.km / 2)) }
        if (checkIn == CheckIn.TIRED) types = types - setOf(SessionType.TEMPO, SessionType.STRIDES)
        val mild = checkIn == CheckIn.TIRED || plan.stats.concerns.isNotEmpty()
        if (mild && !poor) maxKm = half(maxKm * .85)
        val minKm = if (weather?.warnings?.isNotEmpty() == true || poor) 0.0 else half(plan.km * if (mild) .5 else .85)
        return Limits(types, min(minKm, maxKm), maxKm)
    }

    fun enforce(plan: Plan, proposal: Session, checkIn: CheckIn, weather: Weather?): Session {
        val limits = limits(plan, checkIn, weather)
        var type = if (proposal.type in limits.types) proposal.type else if (SessionType.EASY in limits.types) SessionType.EASY else SessionType.REST
        var km = half(if (proposal.km.isFinite()) proposal.km.coerceIn(0.0, limits.maxKm) else 0.0)
        if (proposal.noteType == "illness_or_pain" && (checkIn in setOf(CheckIn.TIRED, CheckIn.SORE) || plan.stats.concerns.isNotEmpty())) type = SessionType.REST
        if (km < 2) type = SessionType.REST
        if (type == SessionType.REST) km = 0.0
        val changed = type != proposal.type || km != proposal.km
        val reason = when {
            weather?.storm == true -> "A thunderstorm is forecast. Rest instead of running outdoors."
            changed -> "Today's recovery and training limits keep this session ${if (type == SessionType.REST) "a rest day" else "easy and at ${decimal(km)} km"}."
            else -> proposal.reason
        }
        return proposal.copy(type = type, km = km, reason = reason)
    }
    fun fallback(plan: Plan, checkIn: CheckIn, weather: Weather?) = enforce(plan,
        Session(plan.type, plan.km, plan.reason, "Safety rules"), checkIn, weather)
}

fun decimal(n: Double) = String.format(Locale.US, "%.1f", n)
fun hours(minutes: Double?) = minutes?.roundToInt()?.let { "${it / 60}h ${it % 60}m" } ?: "—"
