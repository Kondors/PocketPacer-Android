# Pocket Pacer Android

This directory is the independent native Android application. The original Vue website is [PocketPacer](https://github.com/daaaaaavis/PocketPacer). Never modify or publish that repository as part of routine Android work.

## Scope and decisions
- Kotlin + Jetpack Compose; no website wrapper or WebView. Android API 26+, target/compile 37.
- Preserve charcoal/zinc surfaces, lime `#C8F55A`, the original brand and Today / Data / Connect information architecture.
- Demo-first, no account/watch required. Use the web project's anonymised version 1 dataset with altered health values. Imports remain on-device and keep their real date anchor.
- Plan first, model second, code-enforced limits last. Running plans never increase in distance/intensity or exceed the weekly cap. Planned rest can become a short easy run only on an explicit note request classified by AI as wants_more, with good readiness, no completed run and cap room. Run anyway only adds a prompt request; it never overrides code. Preserve sore/tired/recovery, illness/pain, weather and time-of-day constraints.
- Firebase AI Logic only; on-device first. Cloud requires explicit opt-in. Never label a deterministic fallback as AI. Read current official Android hybrid docs before changing SDK integration.
- On-device uses `STABLE` by default, never forced preview enrollment. The fixed-prompt device test must use `ONLY_ON_DEVICE` and verify the actual inference source. Surface safe SDK codes/actions, never raw error messages or user prompts. Allow 90 seconds for a cold model start.
- Manual JSON export import was removed at the owner's request; Garmin import and existing saved data remain supported.
- Debug App Check and release reCAPTCHA Enterprise App Check have separate source sets. Keep the Android site key in ignored local.properties as appCheck.recaptchaSiteKey. Never commit Firebase configuration, debug tokens, signing keys or raw personal exports.
- Configure Firebase through the ignored `app/google-services.json` and Google Services Gradle plugin; no JSON means a demo-only build. Firebase BoM manages AI Logic and App Check versions; on-device beta is pinned separately. The earlier `firebase.properties` configuration is retired.
- Garmin personal-key import is authorised: direct HTTPS to the Personal API, memory-only credentials, website-equivalent allowlist anonymisation before persistence/planning/AI. Keep raw Garmin responses out of storage, logs and model inputs. No Strava, multi-week planning, watch sync or social features without a new request.
- Repository: [Kondors/PocketPacer-Android](https://github.com/Kondors/PocketPacer-Android). Publication and repository-security settings remain owner-managed. Keep Kondors primary commit author and add `Co-authored-by: Codex <codex@openai.com>` for Codex commits.
- Public descriptions must distinguish shared product/policy from platform behavior: Android-only onboarding, direct Garmin HTTPS import, stable local workout selection with wording-only regeneration, and prompt-only Run anyway. Release App Check is reCAPTCHA Enterprise, not Play Integrity. Never promise identical web/Android AI answers or medical safety.

## Workflow
Read this file, inspect Git status, preserve unrelated edits, and update `docs/worklog.md` after changes. Build with the wrapper. On this Windows machine Android Studio's JBR supplies JDK 25. Use `testDebugUnitTest`, `lintDebug` and (when a device is available) `connectedDebugAndroidTest` for relevant changes. Do not mark live AI verified without actual inference and App Check evidence.

## Milestones
- [x] Independent Android project, Gradle wrapper, Apache license and original design direction.
- [x] Native Today, Data and Connect implementation with demo data and offline planning.
- [x] Firebase hybrid integration, explicit cloud consent, validation, retry and safety fallback implemented.
- [x] Debug/release APK builds, 93 unit tests, lint and native emulator UI checks verified.
- [x] Android Firebase app registered and local Google Services configuration supplied.
- [x] App Check debug token registered and validated against Firebase.
- [x] Actual cloud inference verified through the native Android SDK on the API 37 emulator.
- [x] Owner confirmed signed 0.2.12 cloud generation through release reCAPTCHA App Check after narrowing the API allowlist; this is owner-reported evidence, not independent device verification.
- [x] Owner verified a Today recommendation using on-device inference on a physical Pixel 11 Pro in airplane mode with cloud fallback off.
- [x] Owner reported the physical Pixel 11 Pro's in-app model check as `nano-v4-full`.
- [x] Garmin key import, website-equivalent anonymisation and native key-entry checks verified with synthetic responses (23 unit tests; emulator privacy check).
- [x] Live Garmin import verified by the owner using a real personal key.
- [x] Source pushed to the separate GitHub repository.

See README for current limitations and setup, [judge testing](docs/judge-testing.md) for reproduction steps and [submission review](docs/submission-review.md) for unresolved items. The [official hackathon rules](https://firebasehybridaihackathon.devpost.com/rules) govern; the web project's notes are secondary. Before claiming readiness, check public repository/video access and current signed-release inference evidence. The owner explicitly chose to retain the current explicit tone; its profanity permission remains a documented rules-content risk, not an unresolved product decision. Do not change that tone without a new request, conceal the mismatch in documentation or represent an emulator demo as verified on-device AI.
