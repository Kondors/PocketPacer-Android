package app.pocketpacer.android.ai

import com.google.mlkit.genai.common.GenAiException

/** Surface actionable SDK codes, never exception messages that may contain prompts or tokens. */
object DeviceAiDiagnostics {
    fun describeCloud(error: Throwable): String {
        if (error is CloudAppCheckConfigurationMissing)
            return "This build is missing its reCAPTCHA App Check configuration. Ask the demo team for an updated APK. Diagnostic: APP_CHECK_NOT_CONFIGURED."
        if (error is RecommendationValidationException) return describe(error)
        if (error is CloudAppCheckFailure) {
            val rejected = generateSequence(error.cause) { it.cause }.take(8).any {
                it is com.google.firebase.FirebaseException &&
                    Regex("\\bcode:\\s*403\\b").containsMatchIn(it.message.orEmpty())
            }
            if (rejected) {
                val action = if (app.pocketpacer.android.BuildConfig.DEBUG)
                    "Ask the demo team to register this installation's debug token in the correct Firebase project."
                else "Check this app's Firebase App Check registration."
                return "Firebase rejected this device's App Check request. $action Diagnostic: APP_CHECK_REJECTED_403."
            }
            val action = if (app.pocketpacer.android.BuildConfig.DEBUG)
                "Check your connection and register this installation's debug token in Firebase App Check."
            else "Check your connection and this app's Android reCAPTCHA App Check registration."
            return "Firebase App Check could not obtain a token. $action Diagnostic: APP_CHECK_TOKEN_FAILED."
        }
        if (error is com.google.firebase.ai.type.ServerException) {
            val status = Regex("\\b(INVALID_ARGUMENT|PERMISSION_DENIED|UNAUTHENTICATED|RESOURCE_EXHAUSTED|NOT_FOUND|UNAVAILABLE|INTERNAL)\\b")
                .find(error.message.orEmpty())?.value ?: "SERVER_ERROR"
            return "The cloud AI service returned an error after the App Check token check. Diagnostic: $status."
        }
        val name = error.javaClass.simpleName.replace(Regex("[^A-Za-z0-9_]"), "").take(64).ifBlank { "UNKNOWN" }
        return "AI could not complete the request with cloud fallback enabled. Check your connection and Firebase App Check setup, then retry. Diagnostic: $name."
    }

    fun describe(error: Throwable): String {
        if (error is LocalRecommendationTimeout) return "On-device AI timed out after 90 seconds. Keep Pocket Pacer open and retry."
        if (error is RecommendationValidationException)
            return "The AI answered, but its recommendation didn't pass the app's format or safety checks after a retry. Try again. Diagnostic: ${error.code}."
        val chain = generateSequence(error) { it.cause }.take(8).toList()
        val local = chain.filterIsInstance<GenAiException>().firstOrNull()
        if (local != null) return forCode(local.errorCode) + " Diagnostic: MLKIT_${local.errorCode}, AICORE_${local.aiCoreErrorCode}."
        if (chain.any { it.javaClass.simpleName.contains("NotAvailable") })
            return "AICore has no ready stable model for this app. Update Android AICore and Google Play system software, then check/download the model again. Diagnostic: MODEL_NOT_AVAILABLE."
        if (error is IllegalArgumentException)
            return "The model response didn't match the required format or limits. Try regenerating the recommendation. Diagnostic: RESPONSE_VALIDATION."
        return "On-device AI couldn't complete the request. Update Android AICore, keep Pocket Pacer in the foreground and retry. Diagnostic: ${error.javaClass.simpleName.replace(Regex("[^A-Za-z0-9_]"), "").take(64)}."
    }

    internal fun forCode(code: Int): String = when (code) {
        GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE, GenAiException.ErrorCode.AICORE_INCOMPATIBLE ->
            "Update Android AICore and Google Play system software, restart the phone, then retry."
        GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE ->
            "AICore needs more free storage to download its model. Free some space, then check/download again."
        GenAiException.ErrorCode.BACKGROUND_USE_BLOCKED ->
            "Keep Pocket Pacer open in the foreground and the phone unlocked while using on-device AI."
        GenAiException.ErrorCode.BUSY, GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED ->
            "AICore is busy or its device quota is reached. Wait a little, let the phone cool down if needed, then retry with Pocket Pacer open."
        GenAiException.ErrorCode.NOT_AVAILABLE, GenAiException.ErrorCode.NOT_SUPPORTED ->
            "AICore isn't offering the stable model to this app yet. Update Android AICore and Google Play system software, then check/download again."
        GenAiException.ErrorCode.REQUEST_TOO_LARGE ->
            "The request exceeded the local model's input limit. Shorten the optional note and retry."
        GenAiException.ErrorCode.STRUCTURED_OUTPUT_MAX_TOKENS_ERROR ->
            "The local model reached its response limit. Retry the recommendation."
        else -> "AICore couldn't complete this request. Keep Pocket Pacer open and retry; check for Android AICore updates if it continues."
    }
}
