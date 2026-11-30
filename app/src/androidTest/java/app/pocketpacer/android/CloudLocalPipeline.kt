package app.pocketpacer.android

import app.pocketpacer.android.ai.*
import app.pocketpacer.android.plan.*
import com.google.firebase.Firebase
import com.google.firebase.ai.*
import com.google.firebase.ai.type.*
import org.junit.Assert.assertEquals

/** Cloud surrogate of the production local pipeline. Verifies IN_CLOUD, never claims Nano. */
@OptIn(PublicPreviewAPI::class)
internal class CloudLocalPipeline {
    private val pipeline = LocalSessionPipeline()

    suspend fun recommend(plan: Plan, checkIn: CheckIn, note: String, weather: Weather?, tone: RecommendationTone,
        previousReason: String? = null): Session = pipeline.recommend(plan, checkIn, note, weather, tone, previousReason,
        choose = { prompt, _ ->
            CloudInferencePacing.beforeRequest()
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = "gemini-3.5-flash-lite", onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
                systemInstruction = content { text(LOCAL_DECISION_INSTRUCTION) },
                generationConfig = generationConfig { temperature = 0f; maxOutputTokens = 350 })
            val response = model.generateContent(prompt)
            assertEquals(InferenceSource.IN_CLOUD, response.inferenceSource)
            RecommendationParser.decode(response.text, "Cloud AI", note.isNotBlank(), requireNoteUse = true)
        }, explain = { prompt, instruction ->
            CloudInferencePacing.beforeRequest()
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = "gemini-3.5-flash-lite", onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_IN_CLOUD),
                systemInstruction = content { text(instruction) },
                generationConfig = generationConfig { temperature = .7f; maxOutputTokens = 250 })
            val response = model.generateContent(prompt)
            assertEquals(InferenceSource.IN_CLOUD, response.inferenceSource)
            response.text ?: throw RecommendationValidationException("EMPTY_RESPONSE")
        })
}
