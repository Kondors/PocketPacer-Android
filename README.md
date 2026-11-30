# Pocket Pacer for Android

A native **Kotlin + Jetpack Compose** companion to the original [Pocket Pacer website](https://github.com/daaaaaavis/PocketPacer). A separate Android application and Git history, sharing the original product's charcoal surfaces, lime `#C8F55A` accent, calm cards and one-day-at-a-time training approach.

## Run it

For the owner-signed test APK, download [Pocket Pacer 0.2.11](https://github.com/Kondors/PocketPacer-Android/releases/tag/v0.2.11). The release includes installation notes and a SHA-256 checksum; source archives are available alongside the APK.

Open this folder in Android Studio, let Gradle sync, select an Android device or emulator and run `app`. Android 8.0 / API 26 or later is required. The app starts in demo mode without an account, watch, API key or Firebase configuration.

Build from a terminal with JDK 25 (Android Studio's bundled runtime works) and Android SDK platform 37:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug
```

Android Studio writes `local.properties` for your SDK installation. Outside Studio, set `ANDROID_HOME` or create that ignored file yourself. Output: `app/build/outputs/apk/debug/app-debug.apk`.

```sh
./gradlew testDebugUnitTest lintDebug
./gradlew connectedDebugAndroidTest  # requires a running emulator/device
```

The Gradle wrapper is included; a global Gradle install is unnecessary. The build uses AGP 9.5.1, Gradle 9.6.0, Compose BOM 2026.09.00 and the Kotlin Compose compiler plugin. Android Studio supplies the SDK and JDK, not application code.

## What's included

- **Today:** planned session from anonymised demo history with altered health values; morning/midday/evening alternatives; sleep, HRV and resting HR; Great/OK/Tired/Sore check-in and optional note; a separate adjusted-session card with its true source.
- **Data:** weekly distance, sleep and training load charts; recent activities; recovery values and concerns. Calendar weeks and rolling windows are explicitly labelled. Missing recovery values stay missing.
- **Connect:** Garmin personal API key import, switch back to demo, cloud opt-in, stable on-device model availability/download and a local-only diagnostic test.
- **Options (top right):** recommendation tone, saved weather city, city search and forecast refresh. No device location permission. Today still shows the forecast for the selected workout hour.
- **Offline planning:** the same anonymised 12-week dataset with altered health values as the web app, with relative dates mapped to today. Imports are anchored to their export date, so old sleep/HRV never becomes "last night".
- **Native AI integration:** Firebase AI Logic, on-device first, optional cloud fallback, structured JSON validation, one retry and post-generation limits. Result caching uses the full input snapshot, slot, weather, consent and policy version.
- **Open-Meteo weather:** forecast for the chosen workout hour, fetched in UTC; 30-minute local cache. Unavailable forecasts are clearly labelled. Weather warnings enter the model's limits and context; thunderstorms force rest.

This is a native app with Android navigation, lifecycle state and system insets. It does not embed a website or use a WebView. The manual Pocket Pacer JSON export-import card was removed in 0.2.1; existing imported datasets remain intact.

## Matching the web planner

Version 0.2.10 accepts a usable explanation when the local model adds metadata or echoes matching workout fields. The fixed AI decision is never replaced by those fields. Conflicting workout fields trigger a wording retry; repeated explanation-format failures retain the validated AI workout with the existing “Explanation supplied by safety rules” label. SDK availability, timeout and inference-source errors still follow the normal failure path. Accepted-decision cache keys are unchanged, so this format fix does not reroll saved workouts.

Version 0.2.9 separates on-device workout selection from tone and regeneration. Selection uses a tone-free request, zero temperature, top-K 1 and a seed derived from the training inputs. Its validated AI decision is reused while those inputs stay unchanged; changing note/recovery/weather/plan triggers a new selection. Regeneration performs fresh local inference for the explanation only, with its selected tone and varied phrasing. The writer cannot return workout fields. A current accepted local decision can also be reused after restoring a saved answer. The mild-discomfort example now uses the web's slightly-shorter choice (9.5 km to 8 km), rather than halving the distance. Time and recovery restrictions still take priority. Each local inference allows 90 seconds; initial selection plus explanation can take longer than a wording-only regeneration. No deterministic workout fallback is presented as AI.

Version 0.2.8 clarifies the web's good-readiness/mild-symptom exception for Android's local and cloud prompts. On a planned running day with normal recovery, “knee hurts a bit” prefers a shorter easy session rather than defaulting to rest. The compact prompt includes a decision-only example and keeps style in the native system instruction. Tired/sore, reduced recovery, severe or unclear symptoms and other rest restrictions still win. This changes model guidance; it does not convert a model-selected rest response into a run or claim identical outputs across models. Older cached answers are invalidated.

Version 0.2.7 applies pain and time constraints together, including comma-separated notes such as “knee hurts a bit, time is only 30min”. A single model classification cannot hide pain behind a time limit: tired/sore check-ins or reduced recovery require rest when pain is mentioned. With good readiness, the existing policy permits either rest or a short easy run for mild symptoms; it does not guarantee a run. Directly negated pain statements do not trigger this rule. Both prompt paths prioritise the safety constraint when classifying mixed notes. The emulator can test cloud inference and the compact prompt through cloud; it cannot verify Gemini Nano.

Version 0.2.6 prioritises the current optional note before styling or rephrasing a recommendation. Explicit time-availability statements such as “Time is only 30mins” cap distance using estimated easy pace, rounded down to half kilometres, for local AI, cloud AI and logic-based fallback. This narrow parser does not treat past runs, sleep durations or negated availability as a time budget; other prose still needs model interpretation. Local answers that classify a time limit, tightness or pain but keep a long/tempo/strides workout are rejected and retried. Repeated distance violations use a bounded, labelled code repair. Existing recovery, weather and weekly limits still apply.

Version 0.2.5 added a compact native system instruction with the selected tone, explicit sampling and a fresh seed per generation request. Regeneration bypasses saved answers and supplies the prior explanation as quoted data to rephrase. A safe workout can stay the same; new wording is requested without loosening its limits. False reduction claims are rejected and retried. The owner confirmed improved tone and wording with local AI on their Pixel; the latest note changes still require a physical-device retest.

Version 0.2.4 bundles the altered demo and Natural Earth Latvia outline from web commit `d89560f`. Weekly volume uses the median of up to four full calendar weeks; after a week under 70% of usual, the target returns at 75% of usual or last week +10%, whichever is higher, without exceeding usual. Notes and weather warnings allow a shorter session, and the same good/mild/poor readiness bounds apply before validation.

On a planned rest day, **Run anyway** adds a request to the optional note. The athlete then generates a recommendation through the selected AI mode. It never directly creates a workout. Only an AI classification of `wants_more`, with good readiness, no completed run and room under the weekly cap, can turn rest into a short easy run. Tired/sore, any recovery concern, illness/pain, thunderstorms and the weekly cap remain enforced. Logic-based fallback keeps the rest day and explains why. This preserves Android's cap instead of copying the web's direct override.

The AI uses the web's prompt rules and worked examples, with Android's tone labels and 90-second local cold-start allowance. One validation retry is followed by the web's bounded-distance/wording repair policy where the response is otherwise usable; code-supplied explanations are labelled. Invalid session types or unparseable answers still produce the explicit AI failure/fallback flow. Fixtures generated from the web's weekly and bounds implementations exercise both the rules and the current demo's three time slots.

## Import your Garmin training

In **Connect → Connect your Garmin data**, paste a Garmin Connect **Personal API key** and tap **Connect and import**. The card links to Garmin's key-creation page. The app exchanges it for a temporary token and reads the last 84 days of activities, daily summaries, sleep, HRV, VO2 max and personal heart-rate zones. It makes about 15–17 requests, using 28-day sleep ranges, bounded rate-limit retries and a three-minute import timeout. Android calls Garmin's HTTPS API directly; it does not send your key through the website relay or Firebase.

The masked key field is not saved across screens, rotation or process recreation, and clears immediately when you start an import. The key and bearer token stay in memory for that import only. Raw Garmin responses are neither logged nor written to disk. Redirects are disabled so a credential cannot be forwarded to another host.

Before the result reaches storage, planning or AI, the on-device `GarminAnonymizer` copies the same explicit allowlist as the website's `garminConvert.ts`. It drops names/IDs, device IDs, GPS/place names, raw timestamps, time zones, profile/age/weight/BMI and raw sensor series. Activity names become known workout labels or generic Run/Walk/Strength/Activity. Units match the website: km, minutes and sec/km. Relative days plus a local export-date anchor retain the real age of recovery records; the anchor is not sent to AI. No activity-detail, planned-workout or FIT/GPS-track requests are made.

After success, Today and Data switch to **Garmin**. Only the anonymised export is stored in the app's private local preferences. Cancelling, an invalid key or a failed request keeps the previous dataset. **Switch to demo data** removes the import and clears cached recommendations. Cloud AI still requires its separate consent; it receives recovery/plan summaries, never the key or raw watch records. Garmin is not affiliated with or endorsing Pocket Pacer.

Reference conversion and request-flow tests use synthetic fixtures; live Garmin account access must be verified with the owner's own key in the app. See the [Garmin Personal API guide](https://developer.garmin.com/gc-developer-program/personal/personal-api/) for creating a key.

## Enable Firebase AI

The unconfigured app is intentionally usable. AI actions then return a clearly labelled **Safety rules** result, never a simulated AI response. Actual local and cloud inference still require owner setup and device validation.

First-launch setup prepares the stable local model and runs a fixed-prompt, local-only inference test before enabling **Use Local AI**. Model presence alone is insufficient. Cloud App Check access is checked independently, even if local inference succeeds, with up to 60 seconds for a new installation's verification. A successful App Check exchange authorizes access; it does not prove a cloud recommendation has succeeded. Selecting **Allow Cloud AI fallback** saves cloud consent immediately, using the same setting as Connect. If the initial cloud check fails, users can explicitly allow cloud for a later retry or choose logic-based fallback. No training data is sent by these setup checks.

1. Sign in to the Firebase console and open the original `pocketpacer-b4e48` project (or your own project).
2. Register a **new Android app**, package **`app.pocketpacer.android`**. Do not reuse the web app's Firebase application ID.
3. Enable Firebase AI Logic with the Gemini Developer API backend. This app requests `gemini-3.5-flash-lite` for the cloud path.
4. Download the Android app's `google-services.json` and place it at `app/google-services.json` (the app module root). Sync Gradle and rebuild. Google Services plugin 4.6.0 generates the Firebase resources from that file; Firebase initializes from those resources. The JSON is ignored by Git. Without it, the plugin is skipped and demo mode still builds. The earlier `firebase.properties` setup is no longer used.
5. For development, run the debug app, find its `DebugAppCheckProvider` message in Logcat, and register that device's debug token in Firebase App Check. Do not commit the token.
6. For release, create an Android-type **reCAPTCHA Enterprise** key restricted to `app.pocketpacer.android`, enable support for applications distributed outside Google Play when sharing APKs directly, register it for the Android app in Firebase App Check, and add `appCheck.recaptchaSiteKey=YOUR_ANDROID_SITE_KEY` to ignored `local.properties`. Release builds use the reCAPTCHA App Check provider (currently a Firebase preview feature). Debug builds use the separate debug provider. Rebuild and sign the release APK after configuring the key.
7. On a supported physical device, open **Connect → Check / download on-device model**, then **Test on-device AI**. Keep Pocket Pacer open. The test uses the stable model and a fixed sample workout. It passes when Firebase reports on-device inference and the app validates the recommendation.
8. With cloud fallback off, Today uses only the on-device model. With fallback enabled, a failed local recommendation can trigger a cloud-only attempt. Source badges reflect the inference source reported by Firebase.

Firebase's Android hybrid support is experimental. Check the [Android hybrid guide](https://firebase.google.com/docs/ai-logic/hybrid/android/get-started) and [model configuration guide](https://firebase.google.com/docs/ai-logic/hybrid/android/configuration-options) before changing integration code. Firebase BoM 35.2.0 manages the AI Logic and App Check dependencies; the on-device SDK remains explicitly pinned to 16.0.0-beta08 because it is outside the BoM.

### If on-device AI is unavailable

Earlier builds forced the `PREVIEW` model channel. That requires separate [AICore Developer Preview access](https://developers.google.com/ml-kit/genai/aicore-dev-preview) and could report unavailable even on supported hardware. Version 0.2.1 uses the stable channel and no longer cancels a warm-up after five seconds. Inference and the local test allow 90 seconds to accommodate a first cold start. Thinking is disabled for the short JSON recommendation, and local output has a 512-token budget. Saved answers use a new cache version so a previous preview/cloud answer isn't reused under the corrected configuration.

On a Pixel, update Android AICore under **Settings → your Google profile → All services → System services → Android AICore** and check Google Play system updates. Restart if needed, then run Check/download followed by Test on-device AI. The app reports the actual AICore model name when available and safe SDK error codes with actions for storage, system updates, foreground-only use and busy/quota conditions. It does not display raw exception messages, prompts or credentials. A supported phone still needs its model to be provisioned/downloaded. See [Google's supported devices](https://developers.google.com/ml-kit/genai/).

## Planning & privacy

Release builds use Google's reCAPTCHA App Check SDK, which sends app/device verification information to Google to obtain tokens for protected Firebase access. This is separate from the training summaries sent to cloud AI with consent.

History determines the base plan. The model chooses a session within code-generated limits; code always enforces the final distance and intensity. Running plans cannot become longer or harder; a planned rest day has only the explicitly requested short-easy exception described above. Nothing exceeds the weekly cap. Sore or two recovery concerns allow only rest/easy at half distance; tired excludes tempo/strides. Already running today means rest across every slot. Hard sessions ending within four hours of the stated demo bedtime (22:00) are downgraded. Evening stays easy. Targets come from personal heart-rate zones, never the model. Duration uses a pace–heart-rate fit when enough history exists, otherwise a clearly approximate 6:30/km duration estimate.

Training exports, notes, check-ins, preferences and accepted AI answers are stored in the app's private local storage. Android cloud backup and device transfer are excluded. Only summarised recovery statements, plan, check-in, optional note, timing assumptions and weather values go to AI. The model is not given the raw dataset, city name or coordinates. Anything typed in the optional note is included in the prompt, so avoid personal information there. City searches and forecast coordinates go to Open-Meteo. No analytics or background account sync is included.

## Remaining owner validation

- The local Android registration, generated Firebase configuration, App Check debug token and real cloud recommendation were verified on the API 37 emulator on November 22, 2026. Other debug installations need a registered debug token; configured release APKs use reCAPTCHA instead and do not require debug-token registration.
- On November 25, 2026, the owner generated a Today recommendation labelled **On-device AI** on a physical Pixel 11 Pro with airplane mode on and cloud fallback off.
- Validate release signing, Android reCAPTCHA App Check and actual cloud inference on a physical device before distribution.
- Verify a live Garmin personal-key import on your device. Configurable bedtime, saved-answer comparison, background/watch sync and Firestore persistence are not implemented. Provider names are plain text and imply no affiliation.
- Repository starts private, matching the original project's pre-submission policy. Make it public with its Apache license before a hackathon submission, after reviewing the official rules.

The optional `FirebaseConnectionTest` verifies real App Check attestation and a validated AI recommendation through the Android SDK. It is skipped unless explicitly enabled, because it contacts the live backend. After configuring Firebase and registering the device token, run:

```sh
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pocketpacer.android.FirebaseConnectionTest -Pandroid.testInstrumentationRunnerArguments.verifyFirebase=true
```

Connected tests preserve app installations so a test run does not discard the device's registered debug identity.

## Source layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/app/pocketpacer/android/ui` | Native Compose screens, theme and charts |
| `app/src/main/java/app/pocketpacer/android/plan` | Plan, recovery signals, timing, distance and intensity limits |
| `app/src/main/java/app/pocketpacer/android/data` | Training export parser and Open-Meteo client |
| `app/src/main/java/app/pocketpacer/android/ai` | Firebase AI Logic inference and JSON validation |
| `app/src/main/assets/demo.json` | Original anonymised demo data |
| `app/src/debug`, `app/src/release` | Separate debug / reCAPTCHA Enterprise App Check initialization |
| `app/src/test`, `app/src/androidTest` | Planner tests and native UI smoke tests |

## License & attribution

[Apache 2.0](LICENSE). The demo dataset and planning approach originate from Pocket Pacer. The Latvia outline uses Natural Earth's public-domain 1:50m country boundaries. The original website remains a separate project and is unchanged. See [NOTICE](NOTICE).
