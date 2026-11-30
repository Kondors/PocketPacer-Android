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
    val concerns: List<String>, val normal: List<String>, val usualKm: Double = 0.0,
    val comeback: Boolean = false, val typicalEasyKm: Double = 6.0,
    val consecutiveRunDays: Int = 0, val completedRunToday: Boolean = false)
data class Plan(val type: SessionType, val km: Double, val reason: String, val stats: Stats,
    val targets: Map<SessionType, String>, val paceSeconds: Double?, val slot: Slot,
    val startHour: Int, val bedtime: Int = 22) {
    val target get() = targets.getValue(type)
    val durationMin get() = if (km == 0.0) 0 else (km * (paceSeconds ?: 390.0) / 60).roundToInt()
}
enum class Readiness { GOOD, MILD, POOR }
data class Limits(val types: Set<SessionType>, val minKm: Double, val maxKm: Double,
    val readiness: Readiness = Readiness.GOOD, val typical: List<String> = emptyList())
data class Session(val type: SessionType, val km: Double, val reason: String, val source: String,
    val noteType: String = "none", val reasonByCode: Boolean = false, val distanceClamped: Boolean = false)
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
    const val POLICY_VERSION = "mixed-note-constraints-4"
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
        val volume = weeklyVolume(weeks)
        val cap = volume.capKm
        val target = volume.targetKm
        val weekKm = runs.filter { it.day >= -weekday }.sumOf { it.km }
        val remaining = max(0.0, target - weekKm)
        val easy = median(recent.filter { it.easyLabel || Regex("easy|recovery|base", RegexOption.IGNORE_CASE).containsMatchIn(it.name) }.map { it.km })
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
            sleep?.minutes, sleep?.need, recovery?.hrv, recovery?.low, recovery?.high, daily?.restingHr, avgHr, daily?.battery, concerns, normal,
            volume.usualKm, volume.comeback, easy, consecutive, runs.any { it.day == 0 })
        return Plan(type, km, reason, stats, targets, pace, slot, startHour, bedtime)
    }

    fun optionalRunBlocker(plan: Plan, checkIn: CheckIn): String? {
        if (plan.type != SessionType.REST) return null
        val s = plan.stats
        if (s.completedRunToday) return "you already ran today"
        if (checkIn in setOf(CheckIn.TIRED, CheckIn.SORE)) return "you said you feel ${checkIn.label.lowercase()}"
        if (s.concerns.isNotEmpty()) return s.concerns.joinToString(" and ") {
            when {
                it.startsWith("HRV") -> "your HRV is below your baseline"
                it.startsWith("Resting") -> "your resting heart rate is higher than usual"
                it.startsWith("Sleep") || it.startsWith("Slept") -> "you slept well under your need"
                it.startsWith("Body Battery") -> "your Body Battery is low"
                else -> it.removeSuffix(".")
            }
        }
        if (optionalKm(plan) < 2) return "this week's distance is already at its safe limit"
        return null
    }

    private fun optionalKm(plan: Plan) = half(min(plan.stats.typicalEasyKm *
        if (plan.stats.consecutiveRunDays >= 3) .5 else .75, max(0.0, plan.stats.capKm - plan.stats.weekKm)))

    fun optionalRunKm(plan: Plan, checkIn: CheckIn): Double =
        if (plan.type != SessionType.REST || optionalRunBlocker(plan, checkIn) != null) 0.0 else optionalKm(plan)

    fun readiness(plan: Plan, checkIn: CheckIn) = when {
        checkIn == CheckIn.SORE || plan.stats.concerns.size >= 2 -> Readiness.POOR
        checkIn == CheckIn.TIRED || plan.stats.concerns.size == 1 -> Readiness.MILD
        else -> Readiness.GOOD
    }

    fun limits(plan: Plan, checkIn: CheckIn, weather: Weather?, hasNote: Boolean = false, note: String = ""): Limits {
        var base = baseLimits(plan, checkIn, weather, hasNote || note.isNotBlank())
        // A single model note_type must not hide pain behind a second constraint such as time.
        if (illnessOrPain(note)) {
            if (base.readiness != Readiness.GOOD) return base.copy(types = setOf(SessionType.REST), minKm = 0.0, maxKm = 0.0,
                typical = listOf("Rest day: pain or illness with reduced recovery"))
            base = base.copy(types = base.types.intersect(setOf(SessionType.EASY, SessionType.REST)), minKm = 0.0)
        }
        val minutes = NoteConstraints.timeLimitMinutes(note) ?: return base
        if (base.types == setOf(SessionType.REST)) return base
        val pace = plan.paceSeconds?.takeIf { it.isFinite() && it > 0 } ?: 390.0
        val maxKm = half(min(base.maxKm, minutes * 60 / pace))
        if (maxKm < 2) return base.copy(types = setOf(SessionType.REST), minKm = 0.0, maxKm = 0.0, typical = listOf("Rest day: not enough time for a short easy run"))
        return base.copy(types = base.types.intersect(setOf(SessionType.EASY, SessionType.REST)), minKm = 0.0,
            maxKm = maxKm, typical = listOf("Easy run up to $maxKm km within the available time", "Rest day"))
    }

    private fun baseLimits(plan: Plan, checkIn: CheckIn, weather: Weather?, hasNote: Boolean): Limits {
        val readiness = readiness(plan, checkIn)
        if (weather?.storm == true || plan.stats.completedRunToday) return Limits(setOf(SessionType.REST), 0.0, 0.0, readiness)
        if (plan.type == SessionType.REST) {
            val optional = if (hasNote) optionalRunKm(plan, checkIn) else 0.0
            return Limits(if (optional >= 2) setOf(SessionType.REST, SessionType.EASY) else setOf(SessionType.REST), 0.0, optional, readiness,
                if (optional >= 2) listOf("Rest day as planned", "If you want to run: easy $optional km") else listOf("Rest day as planned"))
        }
        var types = SessionType.entries.filter { it == plan.type || it == SessionType.REST || (it.rank < plan.type.rank && it != SessionType.LONG) }.toSet()
        var maxKm = half(min(plan.km, max(0.0, plan.stats.capKm - plan.stats.weekKm)))
        val poor = readiness == Readiness.POOR
        if (poor) { types = types.filter { it == SessionType.REST || it == SessionType.EASY }.toSet(); maxKm = half(min(maxKm, plan.km / 2)) }
        if (checkIn == CheckIn.TIRED) types = types - setOf(SessionType.TEMPO, SessionType.STRIDES)
        val mild = readiness == Readiness.MILD
        if (mild && !poor) maxKm = half(min(plan.km * .85, maxKm))
        val flexible = hasNote || weather?.warnings?.isNotEmpty() == true
        var minKm = if (flexible || poor) 0.0 else ceil(plan.km * (if (mild) .5 else .85) * 2) / 2
        if (minKm < 2) minKm = 0.0
        if (readiness == Readiness.GOOD && !flexible) types = types - SessionType.REST
        if (maxKm < 2) types = setOf(SessionType.REST)
        val typical = when (readiness) {
            Readiness.GOOD -> listOf("Keep the planned ${plan.type.label.lowercase()}: $maxKm km", "Slightly shorter: ${half(plan.km * .85)} km")
            Readiness.MILD -> listOf("Shorter ${plan.type.label.lowercase()}: ${half(plan.km * .75)} km", "Easy run: ${half(plan.km * .6)} km", "Rest day")
            Readiness.POOR -> listOf("Easy run at half the distance: ${half(plan.km * .5)} km", "Short easy run: ${half(plan.km * .35)} km", "Rest day")
        }
        return Limits(types, min(minKm, maxKm), maxKm, readiness, typical.filterNot { it.endsWith(" 0.0 km") })
    }

    fun enforce(plan: Plan, proposal: Session, checkIn: CheckIn, weather: Weather?, note: String = ""): Session {
        val limits = limits(plan, checkIn, weather, note.isNotBlank(), note)
        var type = if (proposal.type == SessionType.REST || proposal.type in limits.types) proposal.type else if (SessionType.EASY in limits.types) SessionType.EASY else SessionType.REST
        var km = half(if (proposal.km.isFinite()) proposal.km.coerceIn(0.0, limits.maxKm) else 0.0)
        if ((proposal.noteType == "illness_or_pain" || illnessOrPain(note)) && (checkIn in setOf(CheckIn.TIRED, CheckIn.SORE) || plan.stats.concerns.isNotEmpty())) type = SessionType.REST
        if (plan.type == SessionType.REST && (note.isBlank() || proposal.noteType != "wants_more" || illnessOrPain(note))) type = SessionType.REST
        if (km < 2) type = SessionType.REST
        if (type == SessionType.REST) km = 0.0
        val changed = type != proposal.type || km != proposal.km
        val reason = when {
            weather?.storm == true -> "A thunderstorm is forecast. Rest instead of running outdoors."
            plan.type == SessionType.REST && type == SessionType.REST && note.isNotBlank() -> when {
                illnessOrPain(note) -> "Your note mentions illness or pain, so today stays a rest day."
                optionalRunBlocker(plan, checkIn) != null -> "Today stays a rest day because ${optionalRunBlocker(plan, checkIn)}."
                proposal.noteType != "wants_more" -> "Today stays a rest day; your note did not ask for an easy run."
                else -> proposal.reason
            }
            changed && type == SessionType.REST && limits.readiness != Readiness.GOOD && (proposal.noteType == "illness_or_pain" || illnessOrPain(note)) ->
                "Your note mentions pain or illness, and ${if (checkIn in setOf(CheckIn.TIRED, CheckIn.SORE)) "you feel ${checkIn.label.lowercase()}" else "your recovery is reduced"}, so today stays a rest day."
            changed && NoteConstraints.timeLimitMinutes(note) != null -> "Your available time and today's training limits keep this session ${if (type == SessionType.REST) "a rest day" else "easy and at ${decimal(km)} km"}."
            changed -> "Today's recovery and training limits keep this session ${if (type == SessionType.REST) "a rest day" else "easy and at ${decimal(km)} km"}."
            else -> proposal.reason
        }
        return proposal.copy(type = type, km = km, reason = reason, reasonByCode = proposal.reasonByCode || reason != proposal.reason)
    }
    fun fallback(plan: Plan, checkIn: CheckIn, weather: Weather?, note: String = "") = enforce(plan,
        Session(plan.type, plan.km, plan.reason, "Safety rules"), checkIn, weather, note)

    fun illnessOrPain(note: String): Boolean {
        val symptoms = Regex("\\b(pain|hurt|ache|headache|ill|sick|fever|injur|chest|nausea|dizz|sore throat)\\w*", RegexOption.IGNORE_CASE)
        return symptoms.findAll(note).any { match ->
            val before = note.substring(0, match.range.first).split(Regex("[,;.!?\\n]|\\b(?:but|however)\\b", RegexOption.IGNORE_CASE)).last()
            val after = note.substring(match.range.last + 1)
            val negated = Regex("\\b(?:no|without)(?:\\s+(?:any|current|knee|leg|calf|joint|muscle|chest|head|throat|body)){0,3}\\s*$|\\b(?:not|never|don't|do not|doesn't|does not|isn't|is not|aren't|are not)(?:\\s+(?:have|feel))?(?:\\s+any)?\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(before)
            !negated && !Regex("^[ -]free\\b", RegexOption.IGNORE_CASE).containsMatchIn(after)
        }
    }
}

fun decimal(n: Double) = String.format(Locale.US, "%.1f", n)
fun hours(minutes: Double?) = minutes?.roundToInt()?.let { "${it / 60}h ${it % 60}m" } ?: "—"
