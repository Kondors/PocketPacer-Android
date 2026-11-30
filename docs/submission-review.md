# Submission review — November 30, 2026

Reviewed Android GitHub main `c376a89`, signed APK v0.2.12 and web GitHub main `684272d`. Updated after publication and submission: both source repositories are public, the video is uploaded, and Devpost shows the project as submitted. This audit does not confirm contest acceptance. The [official rules](https://firebasehybridaihackathon.devpost.com/rules) take precedence.

## Rule-related requirements

The rules require runtime Firebase AI Logic, App Check, an eligible platform (Android specifies Gemini Nano 4), a public source repository with an open-source license, functional installation/testing instructions, and a feature/value description. Disclose outside work and describe contest-period development. All team members belong on the Devpost project.

Provide a publicly visible YouTube demonstration, in English or with English subtitles, showing the working platform; keep it within three minutes. Debug App Check tokens are accepted. The content restriction includes profanity. The deadline is November 30, 2026 at 14:00 PST (December 1 at 00:00 in Riga); post-deadline commits are not evaluated without the stated exception process.

## Confirmed in the repository

- Apache-2.0 license is detected by GitHub; LICENSE and NOTICE are present. Natural Earth attribution and the web-derived demo/planning provenance are documented.
- The app invokes Firebase AI Logic at runtime, with local-only and cloud-only SDK modes, stable AICore selection, source checks, validation and code-enforced limits. App Check providers are separated by build type.
- Source and signed APK are publicly available. The signed APK/checksum are in v0.2.12, marked as a test prerelease. Current GitHub main adds documentation after the release's application code.
- The latest three main-branch GitHub Actions runs completed successfully, including `c376a89` (debug assembly, unit tests and lint). CI's unconfigured debug artifact is not the configured signed demo release.
- The demo JSON is structurally identical to current web main (raw byte hashes differ due to formatting). It is anonymised with altered health values. No account/watch is needed.
- README documents team, development dates, external inputs, AI coding assistants, setup and privacy. The new judge guide distinguishes fresh inference, saved results and logic-based fallback.
- Dependency graph, Dependabot alerts and security updates were enabled and verified earlier in this session. This does not certify full dependency coverage or a vulnerability-free application.

## Resolve before claiming submission readiness

| Item | Status and required action |
| --- | --- |
| Public source | Public source and signed APK downloads verified without authentication. The owner authorized publication with retained historical objects disclosed; no further cleanup is planned. Public access does not imply all historical objects were purged. |
| Video | [Demo video](https://youtu.be/bhYYbBrzgdQ) uploaded and linked in README and Devpost. |
| Explicit tone | Owner explicitly chose to retain it. `RecommendationTone.RUDE` and the shared prompt still permit mild profanity, so the rules-content risk remains recorded. No tone behavior was changed. |
| Local model identity | Owner reported `nano-v4-full` from the app's model check on a physical Pixel 11 Pro, in addition to successful on-device/airplane-mode inference. Model identity is now recorded as owner-reported evidence; this is not independent verification or a guarantee for other phones. |
| Current release cloud | Owner confirmed successful cloud generation in the signed 0.2.12 APK after narrowing the API allowlist to AI Logic, App Check and Installations. This closes the owner-test item; independently verify the saved package/signing-certificate restrictions. |
| Fresh emulator | Published APK installation/welcome screen passed; automated input prevented completing the latest fresh-emulator AI flow. Do not call that a cloud-generation pass. |
| Devpost | The project editor showed SUBMITTED and 5/5 steps complete, with the video URL entered. [Public project](https://devpost.com/software/pocketpacer). This does not certify acceptance or every submitted claim. |

After renewed owner authorization, deleted all 11 identified pre-cleanup CI runs and their 10 associated artifacts, including the eight APKs without the altered-health-data marker. Verified those records are absent, all eight current runs remain, main is unchanged and the signed v0.2.12 APK digest is unchanged. Main's scanned source and reachable history have no detected private-credential/personal-contact matches under the audit rules. However, an authenticated API check still retrieves a known pre-rewrite commit; deleting CI records does not purge Git objects. A confidential support-request draft was prepared locally, outside tracked source. GitHub's [sensitive-data removal guidance](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/removing-sensitive-data-from-a-repository) describes Support review and server-side garbage collection; acceptance/removal is not guaranteed. No support message was sent during that cleanup. The owner subsequently authorized publication with the retained-object limitation disclosed.

## Android/web description alignment

The shared description is: **Pocket Pacer adjusts today's planned run to training, recovery, weather and a check-in, using Firebase AI Logic on-device first, consented cloud fallback and code-enforced limits.** Avoid describing it as a multi-week coach, medical assessment, watch sync, official Garmin integration or Firestore-backed account service.

Android README now distinguishes its onboarding, direct HTTPS Garmin import, app-private storage, local wording-only regeneration and prompt-only Run anyway from the web. The live web and Android builds show Supportive, Matter-of-fact, Firm and Cheeky (Explicit); both READMEs now use these labels. See the [comparison table](../README.md#android-and-web-one-product-platform-specific-behavior).

Web main still needs these Android-reference corrections in a separately authorized web change:

- README's App Check bullet says Android release uses Play Integrity. Replace with **reCAPTCHA Enterprise on web and Android release; debug provider only in development**.
- AGENTS.md says the sideloaded APK has no cloud path because of Play Integrity. Replace with **Android tries on-device first and supports consented cloud fallback via release reCAPTCHA Enterprise App Check; judges can use the signed APK**.
- AGENTS.md lists anonymous Authentication and Firestore saving as stack features while its current behavior notes say results/check-ins remain local. Distinguish planned services from implemented behavior before using those claims in the submission.

The original review inspected the web repository read-only. The owner subsequently authorized its README video, submission-status and tone-label updates.

## Public repository presentation

GitHub detects Apache-2.0. Android's About section follows the web repository: a short hybrid-AI description, the companion demo homepage at https://pocketpacer.vercel.app and Android/Kotlin/Compose/Firebase topics. README links the native APK separately.

The v0.2.12 release notes link the video and judge guide and record owner-confirmed cloud generation after the three-API allowlist change. Package/signing-fingerprint application restrictions remain independently unverified. Release assets and application code are unchanged. Secret scanning and push protection were not rechecked during this documentation update.
