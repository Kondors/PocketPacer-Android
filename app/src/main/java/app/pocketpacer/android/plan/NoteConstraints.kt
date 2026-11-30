package app.pocketpacer.android.plan

/** Recognise explicit availability statements only; other prose still needs the model's interpretation. */
internal object NoteConstraints {
    private const val amount = "(\\d+(?:[.,]\\d+)?)\\s*(minutes?|mins?|hours?|hrs?|h)"
    private const val suffix = "(?:\\s+(?:today|available|free|to\\s+(?:run|train)))*"
    private val before = Regex("^(?:time(?:\\s+available)?(?:\\s+is)?\\s*[:=]?\\s*(?:only|just)?|(?:i\\s+)?(?:only\\s+)?(?:have(?:\\s+got)?|got)\\s*(?:only|just)?|only|just|at most|no more than|(?:i\\s+)?can\\s+(?:only\\s+)?run(?:\\s+for)?)\\s*$amount$suffix$", RegexOption.IGNORE_CASE)
    private val after = Regex("^$amount\\s+(?:available|free)(?:\\s+today)?$", RegexOption.IGNORE_CASE)

    fun timeLimitMinutes(note: String): Double? = note.split(Regex(",(?!\\d)|[;!\\n]|[.?](?:\\s+|$)|\\band\\b", RegexOption.IGNORE_CASE))
        .mapNotNull { clause ->
            val text = clause.trim()
            val match = before.matchEntire(text) ?: after.matchEntire(text) ?: return@mapNotNull null
            val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
            val minutes = value * if (match.groupValues[2].startsWith("h", true)) 60 else 1
            minutes.takeIf { it.isFinite() && it in 0.0..1440.0 }
        }.minOrNull()
}
