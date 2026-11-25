# Android work log

## 2026-11-22 — Native Android project

Created the independent `Kondors/PocketPacer-Android` repository, initially private as in the original project's pre-submission policy. The original Vue repository remains unchanged, including its existing untracked `text.txt`.

Implemented Kotlin/Jetpack Compose Today, Data and Connect screens. Kept the original charcoal/zinc and lime design, Latvia-outline asset, anonymised demo data, check-in choices, native training charts and one-day planning scope. Added Android navigation, file import, private local persistence, cloud consent, system insets and date refresh on resume.

Ported calendar-week planning, personal HR zones, pace/HR regression, recovery statements, readiness limits, timing alternatives and post-generation caps. Completed-run state persists across slot changes; sore/poor recovery limits distance to half; tired excludes quality; storms force rest. The stated 22:00 demo bedtime excludes nearby quality sessions.

Added Firebase AI Logic 18.2.0 with the native on-device SDK, `ONLY_ON_DEVICE` without consent and `PREFER_ON_DEVICE` after consent. The `PREVIEW` model category targets Nano 4 on supported/enrolled devices. Added model preparation, 60-second inference timeout, JSON validation with one retry, input-snapshot cache and honest safety-rule fallbacks. Debug App Check is isolated from production Play Integrity. Populated configuration, debug tokens, raw data and signing keys are excluded from Git.

Open-Meteo integration uses the selected local workout instant converted to UTC, a user-selected city, 30-minute local cache and explicit unavailable/cache labels. City and raw activity records are excluded from model prompts.

Build infrastructure: Gradle wrapper with distribution checksum, AGP 9.5.1, JDK 25, compile/target API 37 and minimum API 26. Added GitHub Actions for debug build, planner/data tests and lint, plus a debug APK artifact. Android 17 removed a reflected InputManager API used by stable Espresso, so only instrumentation-test dependencies use AndroidX Test preview releases.

Validation: debug and minified release APKs build successfully. All 14 local planner/data tests pass, including real demo loading, imported-date aging, malformed exports, slot boundaries, completed runs, sore/tired/poor recovery, non-finite model distances, weekly limits, bedtime and thunderstorms. Android lint passes with 0 errors (dependency update / Kotlin style suggestions remain). Both native UI tests pass on the API 37 emulator: screen navigation and adjustment with an honest offline source label. Actual Open-Meteo forecast values appeared in the running native Today screen. The release APK is unsigned; distribution signing remains owner work.

Owner setup remains: Firebase CLI has no authenticated account, so Android app registration and the Android-specific Firebase configuration are not provisioned. Live cloud inference and Nano 4 inference have not been verified. Physical supported hardware/enrollment, App Check setup, release signing and Play Integrity validation remain required. Direct Garmin account sync, configurable bedtime, saved-answer comparison and Firestore persistence remain outside this first Android implementation.

Source pushed to `https://github.com/Kondors/PocketPacer-Android` on `main` (initial implementation `674752f`). The final debug APK is saved locally as `artifacts/PocketPacer-0.1.0-debug.apk` and installed in the emulator. The original website repository was not changed.

First GitHub Actions run exposed an obsolete `tools` package requested by `android-actions/setup-android@v3`. Changed the workflow to use the runner's preinstalled current command-line tools and install only the required SDK platform/build tools.

Clean Linux CI passed: [Android run 45051939236](https://github.com/Kondors/PocketPacer-Android/actions/runs/45051939236) built the debug APK, passed the unit tests and lint, and uploaded the `pocket-pacer-debug` artifact. No Firebase credentials were supplied to CI.

## 2026-11-22 — Local Android Firebase configuration

Validated the owner-supplied `google-services.json` against package `app.pocketpacer.android` and existing Firebase project `pocketpacer-b4e48`. Copied it into the app module root at `app/google-services.json`, preserving the downloaded original. Populated the existing programmatic initialization's root `firebase.properties` from the matching Android client. Both configuration files are confirmed ignored by Git; no configuration values or tokens are recorded here. `:app:assembleDebug` passes with the supplied configuration, and the local `artifacts/PocketPacer-0.1.0-debug.apk` was refreshed. App Check token registration and live inference validation remain outstanding.

## 2026-11-22 — Standard Google Services Gradle setup

Implemented the owner's next Firebase-console setup step: declared Google Services plugin 4.6.0 in the root and app Gradle files and applied it when `app/google-services.json` is present. Replaced manual FirebaseOptions/BuildConfig credential initialization with Firebase initialization from plugin-generated Android resources. Missing JSON still permits demo-only/CI builds. Adopted Firebase BoM 35.2.0 for AI Logic and App Check, keeping the on-device beta explicitly pinned. Updated the configured-state UI test, README and milestones, and removed the obsolete tracked properties example. The earlier ignored local properties file is no longer read. No Firebase configuration values are committed. App Check registration and live inference validation remain outstanding.

Validation: `assembleDebug`, all 14 unit tests and `lintDebug` pass. Compared generated `google_app_id` and `project_id` resources with the supplied Android JSON without logging their values. A separate build with the JSON temporarily held outside the app module also passes; restored the original JSON and rebuilt the configured APK. Refreshed `artifacts/PocketPacer-0.1.0-debug.apk`. Both local configuration files remain ignored by Git.

## 2026-11-22 — Firebase setup step 6

Rebuilt and installed the configured debug APK in the running API 37 emulator. Enabled cloud fallback at the owner's request and tapped the Today adjustment action. The request reached Firebase App Check, which reported that the device's debug token has not been registered. Captured the token into the ignored local `artifacts/app-check-debug-token.txt`; no token value is included in source or this log. The app displayed its safety-rules fallback honestly. Next step is registering this device token in the Android app's Firebase App Check settings, then retrying inference. Live inference remains unverified.

## 2026-11-22 — Firebase development connection verified

Rechecked the supplied Android JSON, generated Google Services resources, Gradle plugin/BoM and separate debug/release App Check providers. Firebase's `exchangeDebugToken` endpoint now accepts the saved emulator debug identity and returns an attestation token. No credential values were printed or added to source.

Added an explicitly opt-in Android `FirebaseConnectionTest` that attests through the SDK, sends an anonymised demo plan through the real `AiCoach.adjust` path, and verifies a real inference source plus validated safety-constrained output. Fixed the initial JUnit method return-type issue in the test harness. The initial test runner cleaned up its app installation; restored the existing registered debug identity from the ignored local token file and enabled the AGP leave-apps-installed option so subsequent tests preserve it. The corrected live integration test passes on the API 37 emulator. No screen capture was used for this verification.

Development Firebase setup is verified. Nano 4 still requires supported/enrolled physical hardware; production Play Integrity and signing still require release validation. Firestore syncing remains outside this Android implementation.

Evidence: the device's `PacerConnectionCheck` log reports a validated **Cloud AI** recommendation, and Android lint passes for the added test. Confirmed the app remains installed with the saved registered debug identity and restored the previously requested cloud fallback preference after test cleanup. Left the app running. Configuration and token files are still ignored by Git.

## 2026-11-22 — Garmin personal-key import on Android

Added the user-requested Garmin connection card with a masked, unsaved key field, key-creation link, progress, cancellation and safe errors. `GarminRepository` exchanges a memory-only personal API key for a temporary bearer token directly at Garmin's HTTPS Personal API, reads 84 days using the website's endpoints, 28-day chunks and bounded pagination/retries, and returns only anonymised JSON. Redirects and response caching are disabled; credentials/raw responses are not logged or persisted. The app never sends the key or raw watch records to Firebase.

`GarminAnonymizer` ports the original website allowlist and unit conversions. Names and places become known workout labels/generic names; IDs, GPS, profile/age/weight/BMI, time zones, raw timestamps and sensor series are excluded. Relative days plus the local export-date anchor retain data aging. Validation happens before the import reaches preferences, the planner or AI. Added source labelling and switched Today/Data to the clean import after success. Failures/cancellation preserve the prior data; returning to demo removes the import and clears cached recommendations. Previous source decisions were updated to reflect the owner's explicit Garmin request.

Validation: all 23 unit tests pass, including nine Garmin tests for exact structural agreement with output generated by the website converter, private/unknown-field stripping, imported recovery age, request/credential flow, rejected/malformed keys, bounded rate-limit retries, cancellation and empty accounts. Android lint passes with zero errors. The configured emulator's screen-navigation and Garmin key-clearing tests pass; the offline-only test is correctly skipped for this Firebase-configured build. The privacy UI test uses an intentionally malformed synthetic key and sends no Garmin request. Version bumped to 0.2.0 (code 2). A live import with an actual owner key is still unverified and must be exercised in the app; no personal key was requested in chat or used for automated testing.

Preserved the unrelated untracked `gradle/gradle-daemon-jvm.properties` generated by Android Studio, and left the original website repository untouched.

Final 0.2.0 debug build and lint pass. Verified the APK signature, saved `artifacts/PocketPacer-0.2.0-debug.apk`, installed it over the existing emulator app without clearing data, and confirmed a successful activity launch.

## 2026-11-22 — Remove export import and correct on-device model selection

Removed the requested Pocket Pacer export-import card, file picker and manual-import handler. Kept existing local datasets and the Garmin import path intact.

Investigated Firebase/ML Kit's current model selection and device-support docs. Google lists Pixel 11 Pro under Nano 4 support. Found that the app forced `OnDeviceModelOption.PREVIEW`, which requires AICore preview opt-in, while the owner reported that preview mode is not enabled or is uncertain. Switched to `STABLE` so AICore selects the supported production model. This is a confirmed configuration problem and a plausible explanation for the reported phone failure; no physical Pixel is connected, so the phone-specific cause and successful local inference are not claimed as verified. Confirmed the merged SDK manifest already includes AICore bind permission and package visibility.

Removed the five-second warm-up cancellation that could interrupt a first cold start, extended inference/test timeout to 90 seconds, disabled local thinking for the short response, and set a 512-token local output budget. Versioned the answer cache for the inference-policy change. Added a fixed-prompt `ONLY_ON_DEVICE` test button that checks status, actual inference source and nonempty output. Preparation rechecks status after download and shows the model name. Exposed the existing ML Kit common dependency's typed error codes for actionable storage/update/foreground/busy diagnostics without printing raw exception messages, prompts or tokens. Emulator diagnostics explicitly require a physical device.

Validation: all 28 unit tests pass, including stable selection, cloud-consent modes and error-message privacy. Android lint passes. On the configured API 37 emulator, three UI tests pass (navigation, Garmin key privacy, physical-device diagnostic); the offline-only test is skipped as expected. The emulator cannot verify Nano 4. Version is 0.2.1 (code 3). The unrelated untracked Android Studio daemon JVM file remains untouched.

Verified the 0.2.1 APK signature, saved `artifacts/PocketPacer-0.2.1-debug.apk`, updated the emulator without clearing app data, and confirmed the installed version and successful launch.

## 2026-11-22 — AI recommendation tone

Added a top-right options menu with the website's four tones and Neutral default. The selection persists locally, is included in the recommendation prompt and cache key, and invalidates the current answer when changed; workout limits remain governed by the existing safety rules. Verified debug build, unit tests, lint and an emulator test covering persistence across activity recreation. AI wording can vary by model.

## 2026-11-25 — Intermittent on-device response diagnostics

Investigated the owner's Pixel screenshot. The previous recommendation path threw a generic IllegalStateException after two rejected responses, which the UI misleadingly described as an AICore availability problem. Extracted validation into a parser with safe reason codes and added specific validation feedback to the existing single retry; the final fallback now reports whether the answer was malformed or violated a permitted type/distance/field. All safety enforcement remains in place; model inputs and outputs are not logged. Bumped the AI cache version. Added tests for valid output and rejected JSON, type, distance, rest and reason cases. Debug build, unit tests and lint pass. The Pixel was not connected; no actual on-device inference was verified. The request still uses text generation without an on-device schema, so intermittent malformed model output can still occur. Firebase's current structured-output API requires KSP-generated schemas; evaluate and test it on the physical device as a follow-up.

The owner then observed `INVALID_NOTE_TYPE` when no comment was entered. The parser now derives `none` from the actual absence of a note and ignores spurious classifications in that case. When a nonblank note exists, the model must still provide a valid classification, preserving illness/pain safety handling. Updated the prompt and retry guidance, changed the AI cache version, and added regression tests for missing/null/invalid note types both with and without a note. Debug build, unit tests and lint pass. Pixel inference remains unverified locally.

The owner subsequently reported the same error for comments on all tones while the basic on-device test passes. Replaced unconstrained text generation for recommendations with Firebase AI Logic `generateObject()` and a KSP-generated `@Generable` schema. Both session type and note type are enums, so AICore receives a structured output constraint; Firebase applies the schema on cloud fallback too. The generated output is still validated against per-run limits and processed by the existing safety rules, and validation/deserialization failure retries once then falls back honestly. Firebase's separate basic on-device diagnostic remains text-only. Added KSP, serialization and the Firebase processor, and bumped the cache key. Verified generated schema contains the required enum values, and debug build, unit tests and lint pass. No physical phone was connected, and the user previously requested testing environments stopped; actual Pixel inference with the new schema remains unverified.

The owner reported ML Kit code -110 on the phone and a generic failure with cloud fallback enabled. Google's public ML Kit error reference did not define -110 when checked, so its cause remains unconfirmed. Added an explicit cloud-only retry after an exception from the hybrid request, strictly when cloud consent is enabled; app validation and safety enforcement remain unchanged. Cloud-enabled failures now show a safe exception class or validation code instead of hiding all diagnostics; no exception messages or inputs are exposed. Debug assembly, unit tests and lint passed. The physical phone and actual inference were not verified; cloud App Check configuration may need separate investigation if cloud retry fails.

The Pixel's menu test used a one-word response while Today required structured object generation. Local recommendations now use Firebase text generation, check the actual source, validate JSON and run the planner's safety checks. The menu test uses the same request and parser with a fixed rest-day example. Cloud consent allows an explicit cloud-only attempt after local failure, with a separate timeout and App Check token diagnostic. The debug build, unit tests, lint and connected tests passed, including a live App Check exchange and cloud recommendation on the API 37 emulator. One demo-only smoke test skipped. The Pixel was not connected and the meanings of its earlier SDK errors remain unconfirmed.

On November 25, the owner confirmed that Today generated an **On-device AI** recommendation on their Pixel 11 Pro with airplane mode enabled and cloud fallback disabled. The owner also reported successful cloud recommendations. The exact on-device model version was not recorded.
