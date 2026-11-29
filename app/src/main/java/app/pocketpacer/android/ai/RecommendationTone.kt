package app.pocketpacer.android.ai

enum class RecommendationTone(val label: String, val instruction: String) {
    CALM("Supportive", "Write gently and reassuringly, with warm encouragement."),
    NEUTRAL("Matter-of-fact", "Write plainly and objectively, without cheerleading or insults."),
    STRICT("Firm", "Write in a firm, direct, no-nonsense coaching voice, using concise instructions."),
    RUDE("Cheeky (Explicit)", "Write as a cheeky, blunt coach. Use irreverent language and, where natural, mild profanity. Keep it playful.");

    fun prompt() = "Selected tone for the reason: $label. $instruction Apply it to the actual wording, not the workout. Never dismiss pain or fatigue, target personal traits, or encourage unsafe exercise."
}
