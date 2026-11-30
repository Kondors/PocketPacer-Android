package app.pocketpacer.android.ai

import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import kotlinx.serialization.Serializable

@Serializable
enum class NoteClassification { none, time_limit, muscle_tightness, illness_or_pain, wants_more, other }

@Serializable
enum class RecommendedType { rest, easy, long, strides, tempo }

@Serializable
@Generable(description = "A single running recommendation within the stated limits")
data class RecommendationOutput(
    @Guide(description = "One allowed workout type") val session_type: RecommendedType,
    @Guide(description = "Distance in kilometres, zero for rest") val distance_km: Double,
    @Guide(description = "One short sentence explaining the recommendation") val reason: String,
    @Guide(description = "Classification of the user note, or none when there is no note") val note_type: NoteClassification,
) { companion object }
