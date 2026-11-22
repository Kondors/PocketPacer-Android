package app.pocketpacer.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketpacer.android.*
import app.pocketpacer.android.R
import app.pocketpacer.android.plan.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private enum class Screen(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Outlined.WbSunny), DATA("Data", Icons.Outlined.BarChart), CONNECT("Connect", Icons.Outlined.Link)
}

@Composable
fun PacerApp(state: PacerState, vm: PacerViewModel) {
    var screenName by rememberSaveable { mutableStateOf(Screen.TODAY.name) }
    val screen = Screen.valueOf(screenName)
    Scaffold(containerColor = Background, bottomBar = {
        NavigationBar(containerColor = Background, tonalElevation = 0.dp) {
            Screen.entries.forEach { item ->
                NavigationBarItem(selected = screen == item, onClick = { screenName = item.name },
                    icon = { Icon(item.icon, item.label) }, label = { Text(item.label) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Lime, selectedTextColor = Lime,
                        indicatorColor = Surface, unselectedIconColor = Muted, unselectedTextColor = Muted))
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_pacer), null, Modifier.size(36.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pocket Pacer", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Badge(if (!state.imported) "DEMO" else if (state.importLabel == "Garmin") "GARMIN" else "LOCAL DATA", Lime)
            }
            when (screen) {
                Screen.TODAY -> Today(state, vm)
                Screen.DATA -> Data(state)
                Screen.CONNECT -> Connect(state, vm)
            }
        }
    }
}

@Composable
private fun Today(s: PacerState, vm: PacerViewModel) {
    var consentDialog by rememberSaveable { mutableStateOf(false) }
    var consentExplained by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().testTag("today-list"), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Eyebrow(s.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)).uppercase())
            Text("Find your pace.", fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, modifier = Modifier.padding(top = 7.dp))
            Text("A run that meets you where you are.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 5.dp))
        }
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Slot.entries.forEach { slot ->
                    val selected = s.slot == slot
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Lime else Color.Transparent).clickable { vm.chooseSlot(slot) }
                        .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(slot.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (selected) Background else Muted)
                        val current = Slot.current(LocalTime.now())
                        Text(if (current == slot) "NOW" else if (current != null && slot.ordinal < current.ordinal) "PAST OPTION" else "ALTERNATIVE",
                            fontSize = 8.sp, letterSpacing = .6.sp, color = if (selected) Background.copy(alpha = .65f) else Muted.copy(alpha = .65f))
                    }
                }
            }
            Text("Choose one daily workout. These are alternatives.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            if (LocalTime.now().hour < 5) Text("It's nighttime — prioritise rest. These options are for later today.", color = Amber, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
        }
        item { PlanCard(s) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Metric("SLEEP", hours(s.plan.stats.sleepMin), "Last night", Icons.Outlined.Bedtime, Modifier.weight(1f))
                Metric("HRV", s.plan.stats.hrv?.let { "${it.toInt()} ms" } ?: "—", "Last night", Icons.Outlined.MonitorHeart, Modifier.weight(1f))
                Metric("RESTING HR", s.plan.stats.restingHr?.let { "${it.toInt()} bpm" } ?: "—", "Today", Icons.Outlined.FavoriteBorder, Modifier.weight(1f))
            }
        }
        item {
            Panel {
                Eyebrow("YOUR DAILY CHECK-IN")
                Text("How are you feeling?", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 9.dp, bottom = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CheckIn.entries.forEach { feeling ->
                        val chosen = s.checkIn == feeling
                        OutlinedButton(onClick = { vm.checkIn(feeling) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 1.dp), shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (chosen) Lime else Border),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (chosen) Lime.copy(alpha = .1f) else Color.Transparent,
                                contentColor = if (chosen) Lime else Muted)) { Text(feeling.label, fontSize = 12.sp) }
                    }
                }
                OutlinedTextField(value = s.note, onValueChange = vm::note, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    placeholder = { Text("Anything else? Short on time, heavy legs…", fontSize = 13.sp) },
                    label = { Text("Optional note") }, minLines = 2, maxLines = 4, shape = RoundedCornerShape(12.dp))
                Button(onClick = {
                    if (!s.cloudAllowed && !consentExplained) consentDialog = true else vm.adjust(s.result != null)
                }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp), enabled = !s.busy && !s.weatherLoading && !s.garminBusy,
                    shape = RoundedCornerShape(14.dp)) {
                    if (s.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Background)
                    else Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(9.dp))
                    Text(if (s.busy) "Finding your balance…" else if (s.result != null) "Regenerate recommendation" else "Adjust today's run", fontWeight = FontWeight.Bold)
                }
                Text(if (s.cloudAllowed) "On-device first · cloud fallback allowed" else "Private by default · cloud AI is off",
                    color = Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
            }
        }
        s.message?.let { message -> item { Notice(message) } }
        s.result?.let { result -> item {
            Panel(accent = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("YOUR ADJUSTED SESSION", Lime); Badge(result.source.uppercase(), Lime)
                }
                Text(result.type.label, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 15.dp))
                if (result.km > 0) Text("${decimal(result.km)} km", color = Lime, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Text(s.plan.targets.getValue(result.type), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Border)
                Text(result.reason, fontSize = 14.sp, lineHeight = 22.sp)
                if (result.source == "Safety rules") Text("Offline recommendation · no AI used", fontSize = 11.sp, color = Amber, modifier = Modifier.padding(top = 12.dp))
            }
        } }
        item {
            Text("Built around your training. Balanced for today.", color = Muted.copy(alpha = .6f), fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        }
    }
    if (consentDialog) AlertDialog(onDismissRequest = { consentDialog = false }, title = { Text("Your run. Your choice.") },
        text = { Text("Pocket Pacer tries on-device AI first. If it isn't available, cloud AI can use a summary of your training, recovery, check-in and optional note. Raw activities and location are never sent to the model.\n\nYou can change this in Connect at any time.") },
        confirmButton = { TextButton(onClick = { consentDialog = false; consentExplained = true; vm.cloud(true); vm.adjust() }) { Text("Allow cloud fallback") } },
        dismissButton = { TextButton(onClick = { consentDialog = false; consentExplained = true; vm.adjust() }) { Text("Keep it on-device") } })
}

@Composable
private fun PlanCard(s: PacerState) {
    val p = s.plan
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Eyebrow("TODAY'S PLANNED RUN"); Badge("BEFORE AI", Muted)
        }
        Text(p.type.label, fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 7.dp, bottom = 12.dp)) {
            Text(if (p.km > 0) decimal(p.km) else "Rest", fontSize = 54.sp, lineHeight = 58.sp, letterSpacing = (-2).sp, color = Lime, fontWeight = FontWeight.Bold)
            if (p.km > 0) { Text(" km", color = Lime, fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp)); Spacer(Modifier.weight(1f)); Text("~${p.durationMin} min", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 9.dp)) }
        }
        Text(p.target, fontSize = 13.sp, color = Muted)
        if (p.paceSeconds != null && p.km > 0) Text("Duration uses an estimated pace from your pace–HR history; let heart rate lead.", fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 7.dp))
        HorizontalDivider(Modifier.padding(vertical = 17.dp), color = Border)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CloudQueue, null, Modifier.size(20.dp), tint = Muted)
            Column(Modifier.weight(1f)) {
                Text("${s.city.name} · ${String.format(Locale.US, "%02d:00", p.startHour)}", fontSize = 12.sp, color = Ink)
                Text(if (s.weatherLoading) "Checking the forecast…" else s.weather?.summary ?: "Forecast unavailable · planning without weather",
                    fontSize = 11.sp, color = Muted, modifier = Modifier.padding(top = 3.dp))
                if (s.weatherCached && s.weather != null) Text("Cached forecast · under 30 min old", fontSize = 10.sp, color = Muted)
            }
        }
        s.weather?.warnings?.forEach { Text(it, color = Amber, fontSize = 12.sp, modifier = Modifier.padding(top = 9.dp)) }
        Text(p.reason, color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 15.dp))
        Text("Bedtime assumption: ${p.bedtime}:00", color = Muted.copy(alpha = .7f), fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Data(s: PacerState) {
    var tab by rememberSaveable { mutableStateOf("Trends") }
    val p = s.plan.stats
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { PageHeading("THE BIGGER PICTURE", "Your training.", "The history behind today's recommendation.") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Trends", "Activities", "Recovery").forEach { label ->
                    FilterChip(selected = tab == label, onClick = { tab = label }, label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Lime, selectedLabelColor = Background))
                }
            }
        }
        if (tab == "Trends") {
            item { Panel {
                Eyebrow("THIS CALENDAR WEEK")
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 12.dp)) {
                    Text(decimal(p.weekKm), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Lime)
                    Text(" / ${decimal(p.targetKm)} km", color = Muted, modifier = Modifier.padding(bottom = 8.dp))
                }
                LinearProgressIndicator(progress = { if (p.targetKm > 0) (p.weekKm / p.targetKm).toFloat().coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(6.dp).clip(RoundedCornerShape(3.dp)), color = Lime, trackColor = Border)
                Text("Weekly cap ${decimal(p.capKm)} km · last full week +10%", color = Muted, fontSize = 12.sp)
            } }
            item {
                val weekday = s.date.dayOfWeek.value - 1
                val weeks = (7 downTo 0).map { k -> val start = -weekday - k * 7; s.data.activities.filter { it.type == "running" && it.day in start..minOf(start + 6, 0) }.sumOf { it.km }.toFloat() }
                ChartPanel("WEEKLY DISTANCE", "Last 8 calendar weeks · km", weeks, true)
            }
            item {
                val values = (-13..0).map { day -> (s.data.sleep.firstOrNull { it.day == day }?.minutes?.div(60))?.toFloat() }
                ChartPanel("SLEEP", "Last 14 nights · hours · gaps mean missing data", values, false)
            }
            item {
                val values = (-13..0).map { day -> s.data.activities.filter { it.day == day }.sumOf { it.load }.toFloat() }
                ChartPanel("TRAINING LOAD", "Last 14 days · sum of recorded activity load", values, true)
            }
        } else if (tab == "Activities") {
            items(s.data.activities.sortedByDescending { it.day }.filter { it.day <= 0 }.take(60)) { a ->
                Panel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(a.type.replaceFirstChar { it.uppercase() }, color = Lime, fontSize = 11.sp)
                        Text(s.date.plusDays(a.day.toLong()).format(DateTimeFormatter.ofPattern("d MMM")), color = Muted, fontSize = 11.sp)
                    }
                    Text(a.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 9.dp))
                    Text("${decimal(a.km)} km  ·  ${a.minutes.toInt()} min${a.hr?.let { "  ·  ${it.toInt()} bpm" } ?: ""}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
                }
            }
        } else {
            item { Panel {
                Eyebrow("LAST NIGHT & TODAY")
                Fact("Sleep", hours(p.sleepMin)); Fact("Sleep need", hours(p.sleepNeed))
                Fact("HRV", p.hrv?.let { "${it.toInt()} ms" } ?: "Unavailable")
                Fact("Personal HRV baseline", if (p.hrvLow != null && p.hrvHigh != null) "${p.hrvLow.toInt()}–${p.hrvHigh.toInt()} ms" else "Unavailable")
                Fact("Resting heart rate", p.restingHr?.let { "${it.toInt()} bpm" } ?: "Unavailable")
                Fact("28-day resting HR average", p.rhrAverage?.let { "${decimal(it)} bpm" } ?: "Unavailable")
                Fact("Body Battery peak", p.battery?.let { "${it.toInt()} / 100" } ?: "Unavailable")
            } }
            if (p.concerns.isNotEmpty()) item { Panel { Eyebrow("RECOVERY CONCERNS", Amber); p.concerns.forEach { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) } } }
            item { Panel { Eyebrow("IN CONTEXT"); p.normal.forEach { Text(it, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)) }; if (p.normal.isEmpty()) Text("No current recovery signals available.", color = Muted) } }
        }
        item { Text(if (s.imported) "${s.importLabel} · stored on this device" else "Anonymised demo data · real training, no personal details", color = Muted, fontSize = 11.sp) }
    }
}

@Composable
private fun Connect(s: PacerState, vm: PacerViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    // Deliberately not rememberSaveable: never write this credential into saved state.
    var garminKey by remember { mutableStateOf("") }
    var cityQuery by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readTextLimited(5_000_001) } }.getOrNull()
            }
            vm.importData(text ?: "")
        }
    }
    LazyColumn(Modifier.fillMaxSize().testTag("connect-list"), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { PageHeading("MAKE IT YOURS", "Your data. Your call.", "A little context makes a better run.") }
        item { Panel(accent = !s.imported) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Icon(Icons.Outlined.DirectionsRun, null, tint = Lime); Badge(if (s.imported) "AVAILABLE" else "ACTIVE", Lime) }
            Text("Explore with demo data", fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 15.dp))
            Text("12 weeks of anonymised training, sleep and recovery. No account or watch needed.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
            if (s.imported) OutlinedButton(onClick = vm::demo, modifier = Modifier.padding(top = 12.dp)) { Text("Switch to demo data") }
        } }
        item { Panel(accent = s.imported && s.importLabel == "Garmin") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow("GARMIN")
                Badge(if (s.imported && s.importLabel == "Garmin") "ACTIVE" else "PERSONAL API", Lime)
            }
            Text("Connect your Garmin data", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
            Text("Import the last 12 weeks of activities, sleep and recovery using your personal API key.", color = Muted,
                fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
            Text("The key goes directly to Garmin over HTTPS and stays in memory for this import only. Personal fields are removed on this device before saving or planning; AI receives only the usual summary.",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp))
            OutlinedTextField(value = garminKey, onValueChange = { garminKey = it.take(4096) }, enabled = !s.garminBusy,
                label = { Text("Garmin personal API key") }, placeholder = { Text("GCDC_…") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 14.dp).testTag("garmin-key"))
            Button(onClick = {
                val key = garminKey.trim()
                garminKey = "" // Clear the field immediately, including on failed/cancelled requests.
                vm.connectGarmin(key)
            }, enabled = !s.garminBusy && garminKey.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 48.dp)) {
                Text(if (s.garminBusy) "Importing from Garmin…" else "Connect and import")
            }
            s.garminProgress?.let { progress ->
                LinearProgressIndicator(progress = { progress.done.toFloat() / progress.total }, color = Lime,
                    trackColor = Border, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
                Text("${progress.step} · ${progress.done}/${progress.total}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
            }
            if (s.garminBusy) TextButton(onClick = { vm.cancelGarmin() }) { Text("Cancel Garmin import") }
            s.garminFeedback?.let { Text(it, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 12.dp)) }
            TextButton(onClick = { uriHandler.openUri("https://connect.garmin.com/app/settings/personalApiToken") }) { Text("Create a personal key in Garmin Connect") }
            Text("Not affiliated with or endorsed by Garmin. This uses the personal API, not an official Pocket Pacer integration.",
                color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
        } }
        item { Panel {
            Eyebrow("BRING YOUR TRAINING")
            Text("Import a Pocket Pacer export", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            Text("Choose a version 1 JSON training export from the original project. Your file stays on this device. Imported dates remain anchored to the export date.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
            OutlinedButton(onClick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !s.garminBusy, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(48.dp)) {
                Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp)); Spacer(Modifier.width(7.dp)); Text(if (s.imported) "Replace training export" else "Choose training file")
            }
            Text("JSON imports are another option. Garmin and Strava are not affiliated with Pocket Pacer.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
        } }
        item { Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Eyebrow("AI & PRIVACY"); Text("Allow cloud fallback", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 9.dp)) }
                Switch(checked = s.cloudAllowed, onCheckedChange = vm::cloud)
            }
            Text("On-device AI comes first. When enabled, Firebase AI Logic can send summarised training, recovery, check-in and your optional note to cloud AI if needed. Raw watch data and location never go to the model.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp))
            Text("If AI is unavailable, you'll see a clearly labelled safety-rules recommendation. Cloud consent is saved on this device.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Border)
            Text("On-device model", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(s.deviceStatus, color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
            OutlinedButton(onClick = vm::prepareDevice, enabled = !s.preparingDevice, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text(if (s.preparingDevice) "Preparing model…" else "Check / download on-device model")
            }
        } }
        item { Panel {
            Eyebrow("RUNNING WEATHER")
            Text(s.city.name, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            Text("City search and coordinates go to Open-Meteo for the forecast. No device location permission is needed.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
            OutlinedTextField(cityQuery, { cityQuery = it.take(100) }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text("Search a city") }, singleLine = true, shape = RoundedCornerShape(12.dp))
            OutlinedButton(onClick = { vm.searchCity(cityQuery) }, enabled = cityQuery.trim().length >= 2 && !s.searching,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(if (s.searching) "Searching…" else "Find city") }
            s.cityResults.forEach { city -> TextButton(onClick = { vm.city(city); cityQuery = "" }, modifier = Modifier.fillMaxWidth()) { Text(city.name) } }
            TextButton(onClick = vm::refreshWeather) { Text("Refresh forecast") }
        } }
        s.message?.let { item { Notice(it) } }
        item { Text("Pocket Pacer for Android · ${BuildConfig.VERSION_NAME}\nDesigned for one run at a time.", color = Muted, fontSize = 11.sp, lineHeight = 18.sp) }
    }
}

private fun java.io.Reader.readTextLimited(limit: Int): String {
    val result = StringBuilder(); val buffer = CharArray(8192)
    while (result.length < limit) { val count = read(buffer, 0, minOf(buffer.size, limit - result.length)); if (count < 0) break; result.append(buffer, 0, count) }
    return result.toString()
}

@Composable private fun Panel(accent: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Surface)
        .border(1.dp, if (accent) Lime.copy(alpha = .45f) else Border.copy(alpha = .65f), RoundedCornerShape(20.dp))
        .padding(19.dp), content = content)
}
@Composable private fun Badge(label: String, color: Color) {
    Text(label, color = color, fontSize = 9.sp, letterSpacing = .7.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = .09f)).padding(horizontal = 8.dp, vertical = 5.dp))
}
@Composable private fun Eyebrow(text: String, color: Color = Muted) { Text(text, color = color, fontSize = 10.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.SemiBold) }
@Composable private fun PageHeading(eyebrow: String, title: String, subtitle: String) {
    Eyebrow(eyebrow); Text(title, fontSize = 31.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
    Text(subtitle, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
}
@Composable private fun Notice(message: String) { Text(message, fontSize = 12.sp, color = Amber, lineHeight = 19.sp,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Amber.copy(alpha = .08f)).padding(15.dp)) }
@Composable private fun Metric(label: String, value: String, sub: String, icon: ImageVector, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Surface).padding(horizontal = 10.dp, vertical = 14.dp)) {
        Icon(icon, null, Modifier.size(18.dp), tint = Muted); Text(label, color = Muted, fontSize = 8.sp, letterSpacing = .5.sp, modifier = Modifier.padding(top = 12.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Text(sub, color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
@Composable private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text(value, fontSize = 12.sp)
    }
}
@Composable private fun ChartPanel(title: String, subtitle: String, values: List<Float?>, bars: Boolean) {
    Panel {
        Eyebrow(title)
        Text(subtitle, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
        val max = (values.filterNotNull().maxOrNull() ?: 0f).coerceAtLeast(1f)
        val description = values.mapIndexed { i, v -> "${i + 1}: ${v?.let { decimal(it.toDouble()) } ?: "missing"}" }.joinToString(", ")
        Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = "$title. $subtitle. $description" }) {
            val w = size.width; val h = size.height - 4.dp.toPx()
            (0..3).forEach { drawLine(Border, Offset(0f, h * it / 3), Offset(w, h * it / 3), 1.dp.toPx()) }
            val step = w / values.size
            if (bars) values.forEachIndexed { index, value ->
                if (value != null) drawLine(if (index == values.lastIndex) Lime else Lime.copy(alpha = .45f), Offset(step * (index + .5f), h),
                    Offset(step * (index + .5f), h - h * value / max * .9f), step * .48f, StrokeCap.Round)
            } else {
                var previous: Offset? = null
                values.forEachIndexed { i, value ->
                    if (value == null) previous = null else {
                        val point = Offset(step * (i + .5f), h - h * value / max * .9f)
                        previous?.let { drawLine(Lime, it, point, 2.dp.toPx(), StrokeCap.Round) }
                        drawCircle(Lime, 2.5.dp.toPx(), point); previous = point
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Earlier", color = Muted, fontSize = 10.sp); Text("0–${decimal(max.toDouble())}", color = Muted, fontSize = 10.sp); Text("Today", color = Muted, fontSize = 10.sp)
        }
    }
}
