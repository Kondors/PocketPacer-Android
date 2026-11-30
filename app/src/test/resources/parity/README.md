# Web policy parity fixtures

`web-policy.json` contains synthetic weekly/bounds cases and expected plans for
the altered demo, evaluated by `daaaaaavis/PocketPacer` commit `d89560f`.
No private exports or credentials are used.

To regenerate from a web checkout with that commit available (Node 26+):

```sh
node scripts/generate-web-parity.cjs "../Firebase hackathon/PocketPacer" d89560f
```

The generator reads the web repository without modifying it and runs its original
weekly, safety, recovery and bounds functions in an ignored reference directory.
The calendar adapter fixes the demo date at 2026-11-29 for reproducible slot tests.
Gradle tests consume the committed JSON and do not require Node or the web checkout.

Android deliberately keeps completed runs and thunderstorms as hard rest limits,
and its Run anyway button submits a note request instead of bypassing the cap.
