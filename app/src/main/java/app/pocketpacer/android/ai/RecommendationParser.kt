package app.pocketpacer.android.ai

import app.pocketpacer.android.plan.Limits
import app.pocketpacer.android.plan.Session
import app.pocketpacer.android.plan.SessionType
import org.json.JSONObject
import java.util.Locale

/** Reasons are fixed codes: never include model output or personal data in diagnostics. */
class RecommendationValidationException(val code: String) : Exception(code)

object RecommendationParser {
    fun parse(text: String?, source: String, limits: Limits, hasNote: Boolean = false): Session {
        val raw = text?.trim()?.removePrefix("```json")?.removePrefix("```")?.removeSuffix("```")?.trim()
        if (raw.isNullOrBlank()) throw RecommendationValidationException("EMPTY_RESPONSE")
        val json = try { JSONObject(raw) } catch (_: Exception) { throw RecommendationValidationException("INVALID_JSON") }
        val type = try { SessionType.valueOf(json.getString("session_type").trim().uppercase(Locale.ROOT)) }
            catch (_: Exception) { throw RecommendationValidationException("INVALID_SESSION_TYPE") }
        val km = try { json.getDouble("distance_km") } catch (_: Exception) { throw RecommendationValidationException("INVALID_DISTANCE") }
        val reason = json.optString("reason", "").trim()
        // No note exists to classify: ignore any spurious model output for this field.
        // With a note, classification is required because it can trigger a safety rule.
        val noteType = if (!hasNote) "none" else (json.opt("note_type") as? String)
            ?.trim()?.lowercase(Locale.ROOT) ?: throw RecommendationValidationException("INVALID_NOTE_TYPE")
        if (noteType !in setOf("none", "time_limit", "tightness", "illness_or_pain", "wants_more")) throw RecommendationValidationException("INVALID_NOTE_TYPE")
        if (type !in limits.types) throw RecommendationValidationException("SESSION_NOT_ALLOWED")
        if (!km.isFinite() || km < 0 || km > limits.maxKm || (type == SessionType.REST && km != 0.0) || (type != SessionType.REST && km < limits.minKm))
            throw RecommendationValidationException("DISTANCE_OUT_OF_RANGE")
        if (reason.length !in 5..400) throw RecommendationValidationException("INVALID_REASON")
        return Session(type, km, reason, source, noteType)
    }
}
