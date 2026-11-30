package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.*

/** A classified constraint must affect the workout, not only its prose. */
internal fun validateLocalNoteChoice(session: Session, hasNote: Boolean) {
    if (hasNote && session.noteType in setOf("time_limit", "muscle_tightness", "illness_or_pain") &&
        session.type !in setOf(SessionType.EASY, SessionType.REST)) throw RecommendationValidationException("NOTE_REQUIRES_EASY")
}

internal fun validateReason(session: Session, plan: Plan, note: String) {
    val reduction = Regex("\\b(shorter|shorten(?:ed|ing)?|reduc(?:ed|ing)|dial(?:l?ing|l?ed)? back|cut(?:ting)? back|trim(?:med|ming))\\b", RegexOption.IGNORE_CASE)
    val sameDistance = session.km >= plan.km - .01
    val falseReduction = sameDistance && reduction.findAll(session.reason).any { match ->
        val prefix = session.reason.substring(0, match.range.first).takeLast(32)
        val negated = Regex("\\b(not|don't|doesn't|isn't|no need to)\\b[^,;:.!?]*$", RegexOption.IGNORE_CASE).containsMatchIn(prefix)
        !negated && (match.value.startsWith("short", ignoreCase = true) || session.type.rank >= plan.type.rank)
    }
    if (falseReduction) throw RecommendationValidationException("REASON_FALSE_REDUCTION")
    val km = Regex("(\\d+(?:\\.\\d+)?)\\s?(?:km|kilometers?)\\b", RegexOption.IGNORE_CASE)
    val allowed = listOf(session.km, plan.km) + km.findAll(note).map { it.groupValues[1].toDouble() }.toList()
    if (km.findAll(session.reason).any { match -> allowed.none { kotlin.math.abs(it - match.groupValues[1].toDouble()) < .25 } })
        throw RecommendationValidationException("REASON_DISTANCE_MISMATCH")
    val clauses = session.reason.split(Regex("[,;.]|\\b(?:and|but|so|while|although|though)\\b", RegexOption.IGNORE_CASE))
    fun says(subject: String, words: String) = clauses.any {
        Regex(subject, RegexOption.IGNORE_CASE).containsMatchIn(it) && Regex(words, RegexOption.IGNORE_CASE).containsMatchIn(it)
    }
    val s = plan.stats
    if (s.restingHr != null && s.rhrAverage != null && s.restingHr > s.rhrAverage + 2 &&
        says("resting (hr|heart rate)", "\\b(lower|low|below|down|normal)\\b")) throw RecommendationValidationException("REASON_RHR_DIRECTION")
    if (s.hrv != null && s.hrvLow != null && s.hrv < s.hrvLow &&
        says("\\bHRV\\b", "\\b(high|higher|above|good|normal|fine)\\b")) throw RecommendationValidationException("REASON_HRV_DIRECTION")
}

/** One retry, then the web policy: salvage a valid choice or clamp a range error inside code limits. */
internal suspend fun validatedRecommendation(
    limits: Limits, hasNote: Boolean, plan: Plan? = null, note: String = "", checkIn: CheckIn? = null,
    feedbackFor: ((String) -> String)? = null,
    request: suspend (String) -> Session,
): Session {
    var wordingRejected: Session? = null
    var outOfRange: Session? = null
    var last = RecommendationValidationException("INVALID_FORMAT")
    var feedback = ""
    repeat(2) {
        try {
            val session = request(feedback)
            try { RecommendationParser.validateChoice(session, limits) }
            catch (e: RecommendationValidationException) {
                if (session.type in limits.types) outOfRange = session
                throw e
            }
            try { if (plan != null) validateReason(session, plan, note) }
            catch (e: RecommendationValidationException) { wordingRejected = session; throw e }
            return session
        } catch (e: RecommendationValidationException) {
            last = e
            feedback = feedbackFor?.invoke(e.code) ?: recommendationRetryFeedback(e.code, limits, hasNote)
        }
    }
    val candidate = wordingRejected ?: outOfRange ?: throw last
    val km = if (candidate.type == SessionType.REST) 0.0 else candidate.km.coerceIn(limits.minKm, limits.maxKm)
    val repaired = candidate.copy(km = km, reasonByCode = true, distanceClamped = wordingRejected == null)
    return repaired.copy(reason = if (plan != null) codeReason(plan, repaired, note, checkIn) else
        "Keep today's session within the supplied training limits.")
}

internal fun codeReason(plan: Plan, session: Session, note: String, checkIn: CheckIn? = null): String {
    val facts = mutableListOf<String>()
    if (checkIn != null) facts += "you feel ${checkIn.label.lowercase()}"
    val symptoms = Planner.illnessOrPain(note)
    val minutes = NoteConstraints.timeLimitMinutes(note)
    if (symptoms) facts += "you mention feeling unwell or in pain"
    if (minutes != null) facts += "you are short on time (${minutes.toString().removeSuffix(".0")} minutes available)"
    if (note.isNotBlank() && !symptoms && minutes == null) facts += when (session.noteType) {
        "time_limit" -> "you are short on time"
        "muscle_tightness" -> "you mention tight muscles"
        "illness_or_pain" -> "you mention feeling unwell or in pain"
        "wants_more" -> "you would like to run"
        else -> "you left a note"
    }
    facts += plan.stats.concerns.map {
        when {
            it.startsWith("HRV") -> "your HRV is below your baseline"
            it.startsWith("Resting") -> "your resting heart rate is higher than usual"
            it.startsWith("Sleep") || it.startsWith("Slept") -> "you slept well under your need"
            it.startsWith("Body Battery") -> "your Body Battery is low"
            else -> "your recovery is reduced"
        }
    }
    if (plan.stats.concerns.isEmpty()) facts += "your recovery looks normal"
    val choice = if (session.type == SessionType.REST) "a rest day" else "${session.type.label.lowercase()} of ${decimal(session.km)} km"
    return (facts.joinToString(" and ").replaceFirstChar { it.uppercase() } + ", so today: $choice.").take(400)
}
