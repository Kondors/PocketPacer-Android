# Submission review — November 30, 2026

Reviewed Android GitHub main `c376a89`, signed APK v0.2.12 and web GitHub main `684272d`. This dated checklist is an audit, not confirmation that the project has been submitted or accepted. The [official rules](https://firebasehybridaihackathon.devpost.com/rules) take precedence.

## Rule-related requirements

The rules require runtime Firebase AI Logic, App Check, an eligible platform (Android specifies Gemini Nano 4), a public source repository with an open-source license, functional installation/testing instructions, and a feature/value description. Disclose outside work and describe contest-period development. All team members belong on the Devpost project.

Provide a publicly visible YouTube demonstration, in English or with English subtitles, showing the working platform; keep it within three minutes. Debug App Check tokens are accepted. The content restriction includes profanity. The deadline is November 30, 2026 at 14:00 PST (December 1 at 00:00 in Riga); post-deadline commits are not evaluated without the stated exception process.

## Confirmed in the repository

- Apache-2.0 license is detected by GitHub; LICENSE and NOTICE are present. Natural Earth attribution and the web-derived demo/planning provenance are documented.
- The app invokes Firebase AI Logic at runtime, with local-only and cloud-only SDK modes, stable AICore selection, source checks, validation and code-enforced limits. App Check providers are separated by build type.
- Source and signed APK are available to authorized repository viewers. The signed APK/checksum are in v0.2.12, marked as a test prerelease. Current GitHub main adds documentation after the release's application code.
- The latest three main-branch GitHub Actions runs completed successfully, including `c376a89` (debug assembly, unit tests and lint). CI's unconfigured debug artifact is not the configured signed demo release.
- The demo JSON is structurally identical to current web main (raw byte hashes differ due to formatting). It is anonymised with altered health values. No account/watch is needed.
- README documents team, development dates, external inputs, AI coding assistants, setup and privacy. The new judge guide distinguishes fresh inference, saved results and logic-based fallback.
- Dependency graph, Dependabot alerts and security updates were enabled and verified earlier in this session. This does not certify full dependency coverage or a vulnerability-free application.

## Resolve before claiming submission readiness

| Item | Status and required action |
| --- | --- |
| Public source | Repository remains private. Obsolete CI runs/artifacts have now been deleted, but an old pre-rewrite commit is still retrievable. GitHub Support review/server-side cleanup remains before a clean-publication claim; then test repo, source and APK links while signed out. Publication is an owner action. |
| Video | No final URL supplied. Add the real public YouTube link to README and Devpost; do not use a placeholder as a submitted video. |
| Explicit tone | Owner explicitly chose to retain it. `RecommendationTone.RUDE` and the shared prompt still permit mild profanity, so the rules-content risk remains recorded. No tone behavior was changed. |
| Local model identity | Owner reported `nano-v4-full` from the app's model check on a physical Pixel 11 Pro, in addition to successful on-device/airplane-mode inference. Model identity is now recorded as owner-reported evidence; this is not independent verification or a guarantee for other phones. |
| Current release cloud | Owner confirmed successful cloud generation in the signed 0.2.12 APK after narrowing the API allowlist to AI Logic, App Check and Installations. This closes the owner-test item; independently verify the saved package/signing-certificate restrictions. |
| Fresh emulator | Published APK installation/welcome screen passed; automated input prevented completing the latest fresh-emulator AI flow. Do not call that a cloud-generation pass. |
| Devpost | Owner must verify final platform selection, complete project fields, team membership, source/APK/video URLs and the contest-period work summary. No Devpost submission was inspected or changed here. |

After renewed owner authorization, deleted all 11 identified pre-cleanup CI runs and their 10 associated artifacts, including the eight APKs without the altered-health-data marker. Verified those records are absent, all eight current runs remain, main is unchanged and the signed v0.2.12 APK digest is unchanged. Main's scanned source and reachable history have no detected private-credential/personal-contact matches under the audit rules. However, an authenticated API check still retrieves a known pre-rewrite commit; deleting CI records does not purge Git objects. A confidential support-request draft was prepared locally, outside tracked source. GitHub's [sensitive-data removal guidance](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/removing-sensitive-data-from-a-repository) describes Support review and server-side garbage collection; acceptance/removal is not guaranteed. No support message was sent and the repository was not made public.

## Android/web description alignment

The shared description is: **Pocket Pacer adjusts today's planned run to training, recovery, weather and a check-in, using Firebase AI Logic on-device first, consented cloud fallback and code-enforced limits.** Avoid describing it as a multi-week coach, medical assessment, watch sync, official Garmin integration or Firestore-backed account service.

Android README now distinguishes its onboarding, direct HTTPS Garmin import, app-private storage, local wording-only regeneration and prompt-only Run anyway from the web. It retains the actual Android tone labels rather than pretending labels already match. See the [comparison table](../README.md#android-and-web-one-product-platform-specific-behavior).

Web main still needs these Android-reference corrections in a separately authorized web change:

- README's App Check bullet says Android release uses Play Integrity. Replace with **reCAPTCHA Enterprise on web and Android release; debug provider only in development**.
- AGENTS.md says the sideloaded APK has no cloud path because of Play Integrity. Replace with **Android tries on-device first and supports consented cloud fallback via release reCAPTCHA Enterprise App Check; judges can use the signed APK**.
- AGENTS.md lists anonymous Authentication and Firestore saving as stack features while its current behavior notes say results/check-ins remain local. Distinguish planned services from implemented behavior before using those claims in the submission.

The web repository was inspected read-only and was not modified or published by this Android review.

## Public repository presentation

GitHub detects Apache-2.0 and already has an accurate short Android description. The homepage is unset and topics are empty. Suggested About metadata, for the owner to apply:

- Description: **Adapts today's run to training, recovery, weather and how you feel. Native Android with Firebase AI Logic: on-device Gemini Nano and consented cloud fallback.**
- Website: `https://pocketpacer.vercel.app` (the companion web demo; the README separately links the native APK).
- Topics: `android`, `kotlin`, `jetpack-compose`, `firebase`, `firebase-ai-logic`, `gemini-nano`, `hybrid-ai`, `running`.

After public access is established, enable/check secret scanning and push protection where available, verify dependency coverage, and inspect the landing page and release downloads without authentication. The current release notes still describe the minimal API allowlist as outstanding; update that wording to distinguish the owner-reported change from the pending application-restriction/inference checks. No visibility, release asset or About settings were changed in this documentation review.
