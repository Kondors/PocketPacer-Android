package app.pocketpacer.android

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.pocketpacer.android.ai.RecommendationTone
import app.pocketpacer.android.plan.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Real Today-button and regeneration flow on the emulator, with cloud explicitly enabled. */
class MixedNoteUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun mixedNoteSurvivesInputGenerationAndTwoRegenerations() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyFirebase") == "true")
        assumeTrue(BuildConfig.FIREBASE_CONFIGURED)
        lateinit var vm: PacerViewModel
        compose.runOnIdle { vm = ViewModelProvider(compose.activity)[PacerViewModel::class.java] }
        assumeTrue("Do not use private imports in live tests", !vm.state.value.imported)
        compose.runOnIdle {
            vm.completeSetup()
            vm.recommendationMode(logic = false, cloud = true)
            vm.chooseSlot(Slot.MORNING)
            vm.checkIn(CheckIn.GREAT)
            vm.tone(RecommendationTone.RUDE)
        }
        compose.waitUntil(30000) { !vm.state.value.weatherLoading }
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Optional note"))
        val note = InstrumentationRegistry.getArguments().getString("uiNote") ?: "knee hurts a bit, time is only 30min"
        compose.onNode(hasSetTextAction()).performTextReplacement(note)
        compose.runOnIdle { assertEquals(note, vm.state.value.note) }
        val rows = JSONArray()
        try {
            repeat(3) { index ->
                compose.onNodeWithTag("today-list").performScrollToNode(hasText(if (index == 0) "Adjust today's run" else "Regenerate recommendation"))
                compose.onNodeWithText(if (index == 0) "Adjust today's run" else "Regenerate recommendation").performClick()
                compose.waitUntil(120000) { !vm.state.value.busy && vm.state.value.result != null }
                val state = vm.state.value
                val result = state.result!!
                rows.put(JSONObject().put("attempt", index + 1).put("planType", state.plan.type.name)
                    .put("planKm", state.plan.km).put("readiness", Planner.readiness(state.plan, state.checkIn).name)
                    .put("type", result.type.name).put("km", result.km).put("noteType", result.noteType)
                    .put("reason", result.reason).put("reasonByCode", result.reasonByCode).put("source", result.source)
                    .put("cached", state.resultCached))
                assertNull("AI error dialog must not replace a successful recommendation", state.message)
                assertEquals("Cloud AI", result.source)
                // A returning user may see a saved answer on the first Adjust tap.
                // Both subsequent Regenerate taps must bypass it.
                if (index > 0) assertFalse("Regenerate must perform new inference", state.resultCached)
                val limit = Planner.limits(state.plan, state.checkIn, state.weather, note = note)
                assertTrue(result.km <= limit.maxKm)
                if (note == "knee hurts a bit" && state.plan.type != SessionType.REST &&
                    limit.readiness == Readiness.GOOD && state.weather?.storm != true && !state.plan.stats.completedRunToday) {
                    assertEquals("Mild symptoms with good readiness should shorten the run as on the web", SessionType.EASY, result.type)
                    assertTrue(result.km < state.plan.km)
                }
                compose.onNodeWithTag("today-list").performScrollToNode(hasText(result.reason))
                compose.onNodeWithText(result.reason).assertIsDisplayed()
                assertTrue("Result must explain the note rather than merely name a workout", result.reason.length > 20)
            }
        } finally {
            java.io.File(compose.activity.filesDir, "mixed-note-ui-results.json").writeText(rows.toString(2))
        }
    }
}
