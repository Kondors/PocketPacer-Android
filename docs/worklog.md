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
