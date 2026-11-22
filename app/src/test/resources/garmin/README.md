# Garmin conversion reference

`synthetic-raw.json` contains invented Garmin-shaped responses and deliberate
`PRIVATE_*` markers. It contains no actual account data or working credentials.

`website-expected.json` was generated on 2026-11-22 with the original website's
`src/data/garminConvert.ts`, using `anchored: true`. Only the explanatory `note`
was changed to the Android import's wording. Numeric fields, nulls, units,
workout-name filtering, day offsets and field allowlists are the website output.
Activity-detail/workout records are absent because neither live importer fetches
those endpoints.

The tests compare the Kotlin output structurally against this reference and
assert that private/unknown fields cannot reach the training planner.
