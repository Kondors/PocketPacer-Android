package app.pocketpacer.android.ai

enum class RecommendationTone(val label: String, val instruction: String) {
    CALM("Supportive", "Write gently and reassuringly, with warm encouragement."),
    NEUTRAL("Matter-of-fact", "Write plainly and objectively, without cheerleading or insults."),
    STRICT("Firm", "Write in a firm, direct, no-nonsense coaching voice, using concise instructions."),
    RUDE("Cheeky (Explicit)", "Write as a cheeky, blunt coach. Use irreverent language and, where natural, mild profanity. Keep it playful.");

    fun prompt() = "Selected tone for the reason: $label. $instruction Apply it to the actual wording, not the workout. Never dismiss pain or fatigue, target personal traits, or encourage unsafe exercise."

    fun localInstruction(): String {
        val style = when (this) {
            CALM -> "Use warm encouragement and reassuring words, such as 'you have got this'."
            NEUTRAL -> "Use plain, objective wording. Avoid encouragement, banter and profanity."
            STRICT -> "Use concise coaching commands, such as 'stick to today’s limit'. Be firm and direct."
            RUDE -> "Use playful, blunt banter and a mild swear such as 'damn' where natural, for example 'skip the damn hero act'. A neutral clinical sentence does not match this tone."
        }
        return "The required writing style for reason is $label. $instruction $style Style affects only reason, never the workout or limits. Never ridicule pain, fatigue or personal traits, and never encourage ignoring symptoms or limits."
    }
}
