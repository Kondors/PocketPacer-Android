# Testing Pocket Pacer for Android

Pocket Pacer adapts one planned run to training history, recovery, weather and a check-in. It uses Firebase AI Logic for local or consented cloud inference, then validates the result against limits computed in Kotlin. This guide describes the signed 0.2.12 test APK; it does not certify every device or model version.

## Install and choose data

1. Download `Pocket-Pacer-0.2.12.apk` from the [signed release](https://github.com/Kondors/PocketPacer-Android/releases/tag/v0.2.12). `SHA256SUMS` identifies the exact file. Android 8.0+ is required; local AI has additional hardware/software requirements.
2. Install the APK. An upgrade must use the same signing certificate. Do not uninstall an existing installation containing data you want to keep just to repeat onboarding; use a separate test device/emulator instead.
3. On first launch, choose **Try with demo data**. No watch, Garmin key or account is required. The bundled data has anonymised fields and altered health values. Its dates are mapped onto today.
4. Garmin import is optional. A personal key is used in memory for direct HTTPS import; only allowlisted, anonymised data is retained. Never include a personal key or raw export in a report or recording.

## Choose the available recommendation path

First choose **Check / download on-device model**. Keep the app in the foreground and allow model preparation to finish. Setup verifies actual local inference before recommending Local AI. A model being present, or a phone being new, does not by itself prove that this app can run it.

| Path | What is needed | What a successful recommendation shows |
| --- | --- | --- |
| Local AI | Supported physical phone, configured app and ready stable AICore model | On-device AI source badge |
| Cloud fallback | Explicit consent, internet, successful release reCAPTCHA App Check and available cloud service/quota | Cloud AI source badge after local inference is unavailable or fails |
| Logic-based fallback | No model or cloud access required | Clearly labelled rules-based result, never an AI badge |

An emulator cannot run the app's on-device Gemini Nano path. The owner reported `nano-v4-full` from the in-app model check on a physical Pixel 11 Pro, alongside successful local inference with cloud off in airplane mode. Other devices still require their own availability/inference checks. The signed release does not use an App Check debug token; it must pass release reCAPTCHA verification. Debug builds use a separate provider. Successful App Check verification alone is not evidence that cloud generation succeeded.

## Exercise the product

1. In **Today**, inspect the planned session and recovery information. Try morning, midday and evening; the weather forecast follows the selected workout hour.
2. Select **Great**, then generate. Change to **Tired** or **Sore** and generate again. Compare distance/type, explanation and source; do not expect identical model prose across devices.
3. With a running plan, try **only 30 minutes**, then **knee hurts a bit, only 30 minutes**. Check that time and symptom constraints are considered together. A time constraint does not promise an exact distance because the app uses an estimated personal pace. This is a training demonstration, not injury advice.
4. Change tone in the top-right **Options** menu. On-device regeneration produces a new explanation while keeping the accepted workout for unchanged training inputs. It is not intended to keep choosing new workout distances.
5. A **Cached** label identifies a saved full recommendation. To test a fresh local call in airplane mode, first disable cloud fallback, enable airplane mode, then change the check-in or note before generating. Confirm the On-device AI badge and absence of Cached on the new result.
6. On a planned rest day, **Run anyway** adds a prompt request. It cannot override tired/sore, recovery, illness/pain, completed-run, weather or weekly-cap limits. A blocked request should explain why.
7. Explore **Data**, then the weather-city and tone controls in **Options**. City search and fresh forecasts need internet; neither uses device GPS permission.

## Failure and privacy checks

If AI is unavailable or a response fails validation, a visible dialog explains the reason and offers **Retry AI** or **Use logic-based fallback**. Retry after restoring connectivity; do not interpret the logic-based result as successful inference. A retained weather cache or recommendation is not proof of a new network/model call.

For a fresh-release cloud test, use a separate installation with internet, allow cloud fallback and generate an actual recommendation. Record version, source badge, whether Cached is shown, and any safe diagnostic code. No debug token should be registered for this release installation. Do not publish raw prompts, personal health data, credentials or unrestricted logs.

## Reproduce from source

Follow [README setup](../README.md#run-it) and [Firebase configuration](../README.md#enable-firebase-ai). A source checkout and CI debug APK omit the owner's Firebase configuration; demo planning works, but AI requires your own configuration and appropriate App Check setup. Run `./gradlew testDebugUnitTest lintDebug`; native connected tests require a device/emulator. Live Firebase tests are opt-in and contact the backend.

Runtime SDK calls are in [AiCoach.kt](../app/src/main/java/app/pocketpacer/android/ai/AiCoach.kt). [LocalSessionPipeline.kt](../app/src/main/java/app/pocketpacer/android/ai/LocalSessionPipeline.kt) separates stable workout selection from tone/explanation generation. [Planner.kt](../app/src/main/java/app/pocketpacer/android/plan/Planner.kt) and [WeeklyVolume.kt](../app/src/main/java/app/pocketpacer/android/plan/WeeklyVolume.kt) enforce the planning policy.
