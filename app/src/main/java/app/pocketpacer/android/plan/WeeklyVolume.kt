package app.pocketpacer.android.plan

import kotlin.math.max
import kotlin.math.min

data class WeeklyVolume(val usualKm: Double, val targetKm: Double, val capKm: Double, val comeback: Boolean)

/** Web weekly.ts policy: most recent full calendar week first, up to four weeks. */
fun weeklyVolume(fullWeeksKm: List<Double>): WeeklyVolume {
    if (fullWeeksKm.isEmpty()) return WeeklyVolume(0.0, 10.0, 10.0, false)
    require(fullWeeksKm.all { it.isFinite() && it >= 0 })
    val weeks = fullWeeksKm.take(4)
    val sorted = weeks.sorted()
    val usual = (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2
    val last = weeks.first()
    val comeback = usual > 0 && last < .7 * usual
    if (comeback) return WeeklyVolume(usual, min(usual, max(last * 1.1, .75 * usual)), max(10.0, usual), true)
    val cap = max(10.0, max(last, usual) * 1.1)
    return WeeklyVolume(usual, min(max(usual, last).takeIf { it > 0 } ?: cap, cap), cap, false)
}
