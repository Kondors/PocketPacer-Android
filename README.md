# Pocket Pacer for Android

Adjusts today's planned run to your training, recovery, the weather and how you feel. **Firebase AI Logic** runs Gemini Nano on supported Android phones, with cloud Gemini as an explicit opt-in fallback. A clearly labelled logic-based recommendation remains available when neither AI path works.

This is the native **Kotlin + Jetpack Compose** companion to the [Pocket Pacer web app](https://github.com/daaaaaavis/PocketPacer), with the same charcoal surfaces, lime accent and one-day-at-a-time approach. No account or watch is needed to try the altered demo data.

**[Download signed Android APK](https://github.com/Kondors/PocketPacer-Android/releases/tag/v0.2.12)** · **[Try the web app](https://pocketpacer.vercel.app)** · **[Judge testing guide](docs/judge-testing.md)**

## #BuildHybridAI 2026

| | |
| --- | --- |
| Platform | Native Android, Kotlin + Jetpack Compose; Gemini Nano through Firebase AI Logic on supported phones |
| Companion web project | [Source](https://github.com/daaaaaavis/PocketPacer) · [Live demo](https://pocketpacer.vercel.app) |
| Signed Android APK | [0.2.12 test release](https://github.com/Kondors/PocketPacer-Android/releases/tag/v0.2.12) |
| Demo video | [Watch the submitted demo](https://youtu.be/bhYYbBrzgdQ) |
| Submission | [Pocket Pacer on Devpost](https://devpost.com/software/pocketpacer) · Public source repository |
| Team | [@Kondors](https://github.com/Kondors) (Android) and [@daaaaaavis](https://github.com/daaaaaavis) (web) |

Android development began on November 22, 2026, during the contest; there was no earlier Pocket Pacer Android code. The companion web project began November 21. Android was built with Codex assistance; the web project credits Claude Code and Codex. Open-source SDKs/libraries, Open-Meteo, Natural Earth data and the anonymised, altered Garmin demo data are external inputs. See [NOTICE](NOTICE) and [worklog](docs/worklog.md).

**For judges:** install the signed APK on Android 8.0+, choose demo data, then check/download the local model. Use Local AI on a supported, ready phone; cloud fallback requires consent, internet and successful release reCAPTCHA App Check. Logic-based fallback is available without AI. Try Great/OK/Tired/Sore and a note such as “only 30 minutes”; compare the planned and adjusted session and its source badge. With local AI, regenerate/change tone to get a new explanation while keeping unchanged-input workout decisions stable. Turn off cloud fallback and enable airplane mode to test genuine local inference; a Cached badge means a saved full answer was reused.

See the [step-by-step testing guide](docs/judge-testing.md) for fresh-inference checks, cloud consent and failure handling. The dated [submission review](docs/submission-review.md) separates confirmed behavior from publication status and remaining validation limits; it is not a claim of contest eligibility.

The signed 0.2.12 release includes the current web-matching logo, with Natural Earth outline and clipped contour lines.

## Run it

For the owner-signed test APK, download [Pocket Pacer 0.2.12](https://github.com/Kondors/PocketPacer-Android/releases/tag/v0.2.12). The release includes installation notes and a SHA-256 checksum; source archives are available alongside the APK.

Open this folder in Android Studio, let Gradle sync, select an Android device or emulator and run `app`. Android 8.0 / API 26 or later is required. The app starts in demo mode without an account, watch, API key or Firebase configuration.

The source checkout and CI debug artifact omit the owner's Firebase configuration and cannot demonstrate AI until you configure your own Firebase project. For the configured demo, use the signed APK linked above. Android 8.0 compatibility does not imply local-model support; on-device inference requires a supported physical phone with a ready AICore model. An emulator can test the interface, logic-based planning and cloud AI, but cannot verify Gemini Nano.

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

## Android and web: one product, platform-specific behavior

Both versions use the same altered 12-week demo dataset, single-day planning approach, median-based weekly target, check-in, optional note, weather context, code-enforced workout limits and visible inference source. They use Firebase AI Logic at runtime, with cloud consent and App Check. Different models and prompts can produce different valid wording or distances; matching policy does not mean identical answers.

| Capability | Native Android | Web |
| --- | --- | --- |
| Local inference | Firebase Android SDK and AICore on supported physical phones | Firebase JavaScript SDK and Gemini Nano in supported desktop Chrome |
| Cloud access | Consent plus release reCAPTCHA Enterprise App Check; debug provider only in debug builds | Consent plus web reCAPTCHA Enterprise App Check |
| Getting started | First-launch data and AI-mode setup | Opens directly in demo mode |
| Garmin personal-key import | Direct HTTPS import; credentials in memory | Browser import through the web project's restricted relay |
| Saved data | App-private local storage; Android backup/transfer excluded | Browser localStorage |
| Local regeneration | Rewrites the explanation while keeping the accepted workout for unchanged inputs | Runs adjustment again within the web policy |
| Planned-rest “Run anyway” | Adds an AI prompt request; never bypasses workout limits | Separate athlete override within the web's documented restrictions |

Both builds use the tone labels **Supportive**, **Matter-of-fact**, **Firm** and **Cheeky (Explicit)**. Tone changes wording, not workout limits. Options contains both tone and weather location; first-launch setup remains Android-only.

## Planning and AI behavior

Weekly volume uses the median of up to four full calendar weeks. After a week under 70% of usual, the comeback target is at least 75% of usual without exceeding it. Check-in, recovery, time, weather and weekly-cap limits apply before and after AI. Explicit time availability caps distance at estimated easy pace; pain and time constraints apply together.

Local AI first selects and validates a workout with stable inputs/sampling, then generates its explanation separately in the selected tone. Regeneration changes wording, not the accepted workout, unless training inputs change. Only the explanation is recovered when its JSON format fails; code-written explanations are labelled. Real SDK/source/availability errors still use the explicit failure flow. A logic-based workout is never labelled AI.

On a planned rest day, **Run anyway** only appends a note request. AI must classify it as wants_more, with good readiness, no completed run and cap room, before a short easy session is allowed. Tired/sore, recovery concerns, illness/pain and thunderstorms remain restrictions. This intentionally differs from the web's direct override.

The altered demo and outline follow the web project; the Android logo also includes its clipped contour lines. Reproducible web-policy fixtures cover weekly planning and bounds. Detailed version history and validation are in [docs/worklog.md](docs/worklog.md).

## Import your Garmin training

In **Connect → Connect your Garmin data**, paste a Garmin Connect **Personal API key** and tap **Connect and import**. The card links to Garmin's key-creation page. The app exchanges it for a temporary token and reads the last 84 days of activities, daily summaries, sleep, HRV, VO2 max and personal heart-rate zones. It makes about 15–17 requests, using 28-day sleep ranges, bounded rate-limit retries and a three-minute import timeout. Android calls Garmin's HTTPS API directly; it does not send your key through the website relay or Firebase.

The masked key field is not saved across screens, rotation or process recreation, and clears immediately when you start an import. The key and bearer token stay in memory for that import only. Raw Garmin responses are neither logged nor written to disk. Redirects are disabled so a credential cannot be forwarded to another host.

Before the result reaches storage, planning or AI, the on-device `GarminAnonymizer` copies the same explicit allowlist as the website's `garminConvert.ts`. It drops names/IDs, device IDs, GPS/place names, raw timestamps, time zones, profile/age/weight/BMI and raw sensor series. Activity names become known workout labels or generic Run/Walk/Strength/Activity. Units match the website: km, minutes and sec/km. Relative days plus a local export-date anchor retain the real age of recovery records; the anchor is not sent to AI. No activity-detail, planned-workout or FIT/GPS-track requests are made.

After success, Today and Data switch to **Garmin**. Only the anonymised export is stored in the app's private local preferences. Cancelling, an invalid key or a failed request keeps the previous dataset. **Switch to demo data** removes the import and clears cached recommendations. Cloud AI still requires its separate consent; it receives recovery/plan summaries, never the key or raw watch records. Garmin is not affiliated with or endorsing Pocket Pacer.

The owner confirmed a successful live import with a real Garmin personal key. Automated conversion and request-flow tests use synthetic fixtures. See the [Garmin Personal API guide](https://developer.garmin.com/gc-developer-program/personal/personal-api/) for creating a key.

## Enable Firebase AI

The unconfigured app is intentionally usable for demo planning. When AI cannot be used, the app explains the failure and offers a clearly labelled logic-based fallback, never a simulated AI response. Actual local and cloud inference require Firebase setup and device validation.

First-launch setup prepares the stable local model and runs a fixed-prompt, local-only inference test before enabling **Use Local AI**. Model presence alone is insufficient. Cloud App Check access is checked independently, even if local inference succeeds, with up to 60 seconds for a new installation's verification. A successful App Check exchange authorizes access; it does not prove a cloud recommendation has succeeded. Selecting **Allow Cloud AI fallback** saves cloud consent immediately, using the same setting as Connect. If the initial cloud check fails, users can explicitly allow cloud for a later retry or choose logic-based fallback. No training data is sent by these setup checks.

1. Sign in to the Firebase console and open the original `pocketpacer-b4e48` project (or your own project).
2. Register a **new Android app**, package **`app.pocketpacer.android`**. Do not reuse the web app's Firebase application ID.
3. Enable Firebase AI Logic with the Gemini Developer API backend. This app requests `gemini-3.5-flash-lite` for the cloud path.
4. Download the Android app's `google-services.json` and place it at `app/google-services.json` (the app module root). Sync Gradle and rebuild. Google Services plugin 4.6.0 generates the Firebase resources from that file; Firebase initializes from those resources. The JSON is ignored by Git. Without it, the plugin is skipped and demo mode still builds. The earlier `firebase.properties` setup is no longer used.
5. For development, run the debug app, find its `DebugAppCheckProvider` message in Logcat, and register that device's debug token in Firebase App Check. Do not commit the token.
6. For release, create an Android-type **reCAPTCHA Enterprise** key restricted to `app.pocketpacer.android`, enable support for applications distributed outside Google Play when sharing APKs directly, register it for the Android app in Firebase App Check, and add `appCheck.recaptchaSiteKey=YOUR_ANDROID_SITE_KEY` to ignored `local.properties`. Release builds use the reCAPTCHA App Check provider (currently a Firebase preview feature). Debug builds use the separate debug provider. Rebuild and sign the release APK after configuring the key.
7. On a supported physical device, open **Connect → Check / download on-device model**, then **Test on-device AI**. Keep Pocket Pacer open. The test uses the stable model and a fixed sample workout. It passes when Firebase reports on-device inference and the app validates the recommendation.
8. With cloud fallback off, Today uses only the on-device model. With fallback enabled, a failed local recommendation can trigger a cloud-only attempt. Source badges reflect the inference source reported by Firebase.

Restrict the Android Firebase API key in Google Cloud to package `app.pocketpacer.android` and the signing certificate SHA-1 fingerprints of the permitted release/debug builds. Its API allowlist should contain Firebase AI Logic API (`firebasevertexai.googleapis.com`), Firebase App Check API (`firebaseappcheck.googleapis.com`) and Firebase Installations API (`firebaseinstallations.googleapis.com`). Keep required services enabled at project level; this is separate from the key's allowlist. Do not add the Gemini / Generative Language API to the client key's allowlist. Retest App Check and cloud inference after restriction changes, including a fresh signed installation.

Firebase's Android hybrid support is experimental. Check the [Android hybrid guide](https://firebase.google.com/docs/ai-logic/hybrid/android/get-started) and [model configuration guide](https://firebase.google.com/docs/ai-logic/hybrid/android/configuration-options) before changing integration code. Firebase BoM 35.2.0 manages the AI Logic and App Check dependencies; the on-device SDK remains explicitly pinned to 16.0.0-beta08 because it is outside the BoM.

### If on-device AI is unavailable

Local AI uses STABLE (no preview enrollment), verified inference sources and a 90-second allowance per inference for cold starts; initial selection plus explanation can take longer than a wording-only regeneration.

On a Pixel, update Android AICore under **Settings → your Google profile → All services → System services → Android AICore** and check Google Play system updates. Restart if needed, then run Check/download followed by Test on-device AI. The app reports the actual AICore model name when available and safe SDK error codes with actions for storage, system updates, foreground-only use and busy/quota conditions. It does not display raw exception messages, prompts or credentials. A supported phone still needs its model to be provisioned/downloaded. See [Google's supported devices](https://developers.google.com/ml-kit/genai/).

## Planning & privacy

Release builds use Google's reCAPTCHA App Check SDK, which sends app/device verification information to Google to obtain tokens for protected Firebase access. This is separate from the training summaries sent to cloud AI with consent.

History determines the base plan. The model chooses a session within code-generated limits; code always enforces the final distance and intensity. Running plans cannot become longer or harder; a planned rest day has only the explicitly requested short-easy exception described above. Nothing exceeds the weekly cap. Sore or two recovery concerns allow only rest/easy at half distance; tired excludes tempo/strides. Already running today means rest across every slot. Hard sessions ending within four hours of the stated demo bedtime (22:00) are downgraded. Evening stays easy. Targets come from personal heart-rate zones, never the model. Duration uses a pace–heart-rate fit when enough history exists, otherwise a clearly approximate 6:30/km duration estimate.

Training exports, notes, check-ins, preferences and accepted AI answers are stored in the app's private local storage. Android cloud backup and device transfer are excluded. Only summarised recovery statements, plan, check-in, optional note, timing assumptions and weather values go to AI. The model is not given the raw dataset, city name or coordinates. Anything typed in the optional note is included in the prompt, so avoid personal information there. City searches and forecast coordinates go to Open-Meteo. No analytics or background account sync is included.

Pocket Pacer is a training demo, not a medical assessment or a way to decide whether an injury is safe to run through. Automated limits do not establish medical safety.

## Validation status and remaining checks

- Signed 0.2.12 APK and checksum are published on GitHub Releases; its signature, altered demo and release reCAPTCHA provider were checked. Debug App Check is excluded from the signed release.
- Actual cloud inference was verified through the Android SDK on the emulator with its registered debug token. The owner also confirmed a successful cloud recommendation in the signed 0.2.12 APK after the API allowlist change, using release reCAPTCHA App Check. This does not certify every device or release installation.
- The owner verified on-device AI on a physical Pixel 11 Pro, including airplane mode with cloud fallback off, and reported the in-app model check as **`nano-v4-full`**. This is owner-reported device evidence, not independent certification of every phone. Emulator cloud/synthetic parser tests are not Nano verification.
- The owner confirmed a successful live Garmin import with a real personal key. The [demo video](https://youtu.be/bhYYbBrzgdQ) is uploaded and linked in the submitted Devpost project.
- On November 30, 2026, the owner reported narrowing the Android key's API allowlist to Firebase AI Logic, Firebase App Check and Firebase Installations, and confirmed signed-release cloud generation afterward. Package/signing-fingerprint restrictions have not yet been independently confirmed.
- The repository and signed release are public. Dependency graph, Dependabot alerts and security updates were verified on November 30, 2026. Secret scanning and push protection were unavailable during the earlier private-repository check; their public-repository status has not been reverified. Configurable bedtime, background/watch sync and Firestore persistence are not implemented.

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
| `app/src/main/assets/demo.json` | Anonymised demo with altered health values |
| `app/src/debug`, `app/src/release` | Separate debug / reCAPTCHA Enterprise App Check initialization |
| `app/src/test`, `app/src/androidTest` | Planner tests and native UI smoke tests |

## License & attribution

[Apache 2.0](LICENSE). The demo dataset and planning approach originate from Pocket Pacer. The Latvia outline uses Natural Earth's public-domain 1:50m country boundaries. The original website remains a separate project and is unchanged. See [NOTICE](NOTICE).
