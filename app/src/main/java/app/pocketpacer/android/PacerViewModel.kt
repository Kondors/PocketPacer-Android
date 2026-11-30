package app.pocketpacer.android

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pocketpacer.android.ai.AiCoach
import app.pocketpacer.android.ai.checkSetupAiOptions
import app.pocketpacer.android.ai.DeviceAiDiagnostics
import app.pocketpacer.android.ai.RecommendationTone
import app.pocketpacer.android.ai.RecommendationValidationException
import app.pocketpacer.android.ai.NOTE_MAX_LENGTH
import app.pocketpacer.android.ai.appendEasyRunRequest
import app.pocketpacer.android.data.*
import app.pocketpacer.android.plan.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime

data class PacerState(val data: TrainingData, val plan: Plan, val slot: Slot,
    val checkIn: CheckIn = CheckIn.OK, val note: String = "", val result: Session? = null,
    val busy: Boolean = false, val weather: Weather? = null, val weatherLoading: Boolean = true,
    val weatherCached: Boolean = false, val city: City = City.Amsterdam, val cityResults: List<City> = emptyList(),
    val cloudAllowed: Boolean = false, val imported: Boolean = false, val message: String? = null,
    val searching: Boolean = false, val date: LocalDate = LocalDate.now(),
    val deviceStatus: String = "Check availability on this device.", val preparingDevice: Boolean = false,
    val importLabel: String = "Imported JSON", val garminBusy: Boolean = false,
    val garminProgress: GarminProgress? = null, val garminFeedback: String? = null,
    val tone: RecommendationTone = RecommendationTone.NEUTRAL,
    val setupComplete: Boolean = false, val logicOnly: Boolean = false, val aiResponseRejected: Boolean = false,
    val resultCached: Boolean = false,
    val setupChecked: Boolean = false, val setupLocalReady: Boolean = false, val setupCloudReady: Boolean = false)

class PacerViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("pocket-pacer", 0)
    private val demoJson = application.assets.open("demo.json").bufferedReader().use { it.readText() }
    private fun loadData() = prefs.getString("import", null)?.let { runCatching { TrainingData.parse(it) }.getOrNull() } ?: TrainingData.parse(demoJson)
    private val data = loadData()
    private val slot = Slot.current(LocalTime.now()) ?: Slot.MORNING
    private val _state = MutableStateFlow(PacerState(data, Planner.plan(data, LocalDate.now(), slot), slot,
        checkIn = runCatching { CheckIn.valueOf(prefs.getString("checkIn:${LocalDate.now()}", "OK")!!) }.getOrDefault(CheckIn.OK),
        note = (prefs.getString("note:${LocalDate.now()}", "") ?: "").take(NOTE_MAX_LENGTH),
        city = City(prefs.getString("city", "Amsterdam")!!, prefs.getFloat("lat", 52.3676f).toDouble(), prefs.getFloat("lon", 4.9041f).toDouble()),
        cloudAllowed = prefs.getBoolean("cloud", false), imported = prefs.contains("import"),
        importLabel = prefs.getString("importLabel", "Imported JSON") ?: "Imported JSON",
        tone = runCatching { RecommendationTone.valueOf(prefs.getString("aiTone", "NEUTRAL")!!) }.getOrDefault(RecommendationTone.NEUTRAL),
        setupComplete = prefs.getBoolean("setupComplete", prefs.all.isNotEmpty()),
        logicOnly = prefs.getBoolean("logicOnly", false)))
    val state = _state.asStateFlow()
    private val weatherRepository = WeatherRepository(prefs)
    private val coach = AiCoach()
    private var request: Job? = null
    private var forecastRequest: Job? = null
    private var searchRequest: Job? = null
    private var garminRequest: Job? = null
    private var garminImportVersion = 0
    init {
        AiCoach.appContext = application
        if (!prefs.contains("setupComplete")) {
            prefs.edit().putBoolean("setupComplete", _state.value.setupComplete).apply()
        }
        refreshWeather()
    }

    fun checkSetupOptions() {
        if (_state.value.preparingDevice) return
        viewModelScope.launch {
            _state.update { it.copy(preparingDevice = true, setupChecked = false, setupLocalReady = false, setupCloudReady = false) }
            try {
                val options = checkSetupAiOptions(verifyLocalInference = {
                    withTimeout(300000) {
                        coach.prepareDevice { message -> _state.update { it.copy(deviceStatus = message) } }
                    }
                    // ONLY_ON_DEVICE and actual ON_DEVICE response, not just AVAILABLE status.
                    withTimeout(90000) {
                        coach.testDevice { message -> _state.update { it.copy(deviceStatus = message) } }
                    }
                }, verifyCloudAccess = {
                    _state.update { it.copy(deviceStatus = "Checking Cloud AI access… This can take up to a minute on a new installation.") }
                    withTimeout(60000) { coach.cloudAccessReady() }
                })
                _state.update { it.copy(setupChecked = true, setupLocalReady = options.localReady, setupCloudReady = options.cloudReady,
                    deviceStatus = when {
                        options.localReady && options.cloudReady -> "Local AI passed an on-device test. Cloud AI access is also authorized."
                        options.localReady -> "Local AI passed an on-device test. Cloud AI access could not be verified."
                        options.cloudReady -> "Local AI could not be verified on this device. Cloud AI access is authorized."
                        else -> "Local AI could not be verified, and Cloud AI access could not be verified. Use logic-based fallback or check again when online."
                    }) }
            } finally {
                _state.update { it.copy(preparingDevice = false) }
            }
        }
    }

    fun checkAvailability() {
        viewModelScope.launch {
            _state.update { it.copy(deviceStatus = "Checking on-device AI…") }
            try {
                val status = withTimeout(15000) { coach.deviceAvailability() }
                _state.update { it.copy(deviceStatus = status) }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) _state.update { it.copy(deviceStatus = "On-device AI check timed out. Try again or use logic-based fallback.") }
                else throw e
            } catch (e: Exception) {
                _state.update { it.copy(deviceStatus = DeviceAiDiagnostics.describe(e)) }
            }
        }
    }

    fun recommendationMode(logic: Boolean, cloud: Boolean) {
        invalidate()
        prefs.edit().putBoolean("logicOnly", logic).putBoolean("cloud", cloud).apply()
        _state.update { it.copy(logicOnly = logic, cloudAllowed = cloud) }
    }

    fun selectSetupMode(logic: Boolean, cloud: Boolean): Boolean {
        val s = _state.value
        if (!s.setupChecked || s.preparingDevice || (!logic && !cloud && !s.setupLocalReady)) return false
        recommendationMode(logic, cloud)
        return true
    }

    fun completeSetup() {
        prefs.edit().putBoolean("setupComplete", true).apply()
        _state.update { it.copy(setupComplete = true) }
    }

    private fun invalidate() { request?.cancel(); _state.update { it.copy(result = null, resultCached = false, busy = false, message = null) } }
    fun chooseSlot(slot: Slot) {
        invalidate()
        _state.update { it.copy(slot = slot, plan = Planner.plan(it.data, it.date, slot)) }
        refreshWeather()
    }
    fun checkIn(value: CheckIn) {
        invalidate(); prefs.edit().putString("checkIn:${_state.value.date}", value.name).apply()
        _state.update { it.copy(checkIn = value) }
    }
    fun note(value: String) {
        invalidate(); _state.update { it.copy(note = value.take(NOTE_MAX_LENGTH)) }
        prefs.edit().putString("note:${_state.value.date}", value.take(NOTE_MAX_LENGTH)).apply()
    }
    fun requestEasyRun() {
        if (_state.value.plan.type != SessionType.REST || _state.value.busy) return
        val requested = appendEasyRunRequest(_state.value.note)
        if (requested == null) {
            _state.update { it.copy(message = "Your note is full. Shorten it before adding a run request; keep any illness or pain details.") }
            return
        }
        note(requested)
    }
    fun cloud(allowed: Boolean) {
        recommendationMode(logic = false, cloud = allowed)
    }
    fun tone(value: RecommendationTone) {
        if (_state.value.tone == value) return
        invalidate(); prefs.edit().putString("aiTone", value.name).apply()
        _state.update { it.copy(tone = value) }
    }
    fun refreshDate() {
        if (_state.value.date != LocalDate.now()) {
            invalidate()
            val fresh = loadData(); val now = LocalDate.now(); val slot = Slot.current(LocalTime.now()) ?: Slot.MORNING
            _state.update { it.copy(data = fresh, date = now, slot = slot, plan = Planner.plan(fresh, now, slot), checkIn = CheckIn.OK, note = "") }
            refreshWeather()
        }
    }
    fun clearMessage() { _state.update { it.copy(message = null) } }
    fun prepareDevice() = checkDevice(false)
    fun testDevice() = checkDevice(true)
    private fun checkDevice(test: Boolean) {
        if (_state.value.preparingDevice) return
        viewModelScope.launch {
            _state.update { it.copy(preparingDevice = true, deviceStatus = "Checking the stable on-device model…") }
            try {
                withTimeout(if (test) 90000 else 300000) {
                    if (test) coach.testDevice { message -> _state.update { it.copy(deviceStatus = message) } }
                    else coach.prepareDevice { message -> _state.update { it.copy(deviceStatus = message) } }
                }
            }
            catch (_: TimeoutCancellationException) { _state.update { it.copy(deviceStatus = "AICore timed out. Keep the app open and retry; a model download may still be running in the background. Diagnostic: LOCAL_TIMEOUT.") } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(deviceStatus = DeviceAiDiagnostics.describe(e)) } }
            finally { _state.update { it.copy(preparingDevice = false) } }
        }
    }
    fun refreshWeather() {
        invalidate()
        forecastRequest?.cancel()
        _state.update { it.copy(weather = null, weatherLoading = true, weatherCached = false, result = null) }
        forecastRequest = viewModelScope.launch {
            val s = _state.value
            val (weather, cached) = weatherRepository.forecast(s.city, s.date, s.plan.startHour)
            _state.update { it.copy(weather = weather, weatherLoading = false, weatherCached = cached) }
        }
    }
    fun searchCity(query: String) {
        searchRequest?.cancel()
        searchRequest = viewModelScope.launch {
            _state.update { it.copy(searching = true, cityResults = emptyList()) }
            try {
                val cities = weatherRepository.search(query)
                _state.update { it.copy(cityResults = cities, searching = false, message = if (cities.isEmpty()) "No cities found. Try a nearby town." else null) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _state.update { it.copy(searching = false, message = "City search is unavailable. Try again when online.") } }
        }
    }
    fun city(city: City) {
        invalidate(); prefs.edit().putString("city", city.name).putFloat("lat", city.latitude.toFloat()).putFloat("lon", city.longitude.toFloat()).apply()
        _state.update { it.copy(city = city, cityResults = emptyList()) }; refreshWeather()
    }
    private fun clearAnswers() {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("answer:") }.forEach { edit.remove(it) }
        edit.apply()
    }
    private fun saveImport(json: String, data: TrainingData, label: String) {
        invalidate(); clearAnswers()
        prefs.edit().putString("import", json).putString("importLabel", label).apply()
        val now = LocalDate.now()
        _state.update { it.copy(data = data, date = now, imported = true, importLabel = label,
            plan = Planner.plan(data, now, it.slot)) }
        refreshWeather()
        _state.update { it.copy(message = "$label imported. Stored on this device only.") }
    }
    fun connectGarmin(apiKey: String) {
        if (_state.value.garminBusy) return
        invalidate()
        val generation = ++garminImportVersion
        _state.update { it.copy(garminBusy = true, garminProgress = GarminProgress(0, 15, "Connecting to Garmin"), garminFeedback = null) }
        garminRequest = viewModelScope.launch {
            try {
                val clean = GarminRepository().import(apiKey) { progress ->
                    if (generation == garminImportVersion) _state.update { it.copy(garminProgress = progress) }
                }
                currentCoroutineContext().ensureActive()
                if (generation != garminImportVersion) return@launch
                val data = TrainingData.parse(clean)
                saveImport(clean, data, "Garmin")
                _state.update { it.copy(garminFeedback = "Imported ${data.activities.size} activities and ${data.sleep.size} nights of sleep. Personal fields were removed on this device.") }
            } catch (_: TimeoutCancellationException) {
                if (generation == garminImportVersion) _state.update { it.copy(garminFeedback = "Garmin import timed out. Your previous data is unchanged. Try again later.") }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (generation == garminImportVersion) _state.update { it.copy(garminFeedback =
                    if (e is GarminImportException) e.message else "Garmin couldn't be imported safely. Your previous data is unchanged.") }
            } finally {
                if (generation == garminImportVersion) _state.update { it.copy(garminBusy = false, garminProgress = null) }
            }
        }
    }
    fun cancelGarmin(showMessage: Boolean = true) {
        ++garminImportVersion; garminRequest?.cancel(); garminRequest = null
        _state.update { it.copy(garminBusy = false, garminProgress = null,
            garminFeedback = if (showMessage) "Import cancelled. Your previous data is unchanged." else null) }
    }
    fun demo() {
        cancelGarmin(false)
        invalidate(); clearAnswers(); prefs.edit().remove("import").remove("importLabel").apply(); val data = TrainingData.parse(demoJson)
        _state.update { it.copy(data = data, imported = false, plan = Planner.plan(data, it.date, it.slot)) }; refreshWeather()
    }
    private fun cacheKey(s: PacerState): String {
        val input = "${Planner.POLICY_VERSION}|${AiCoach.CACHE_VERSION}|${s.date}|${s.plan}|${s.checkIn}|${s.note}|${s.weather?.copy(fetchedAt = 0)}|${s.cloudAllowed}|${s.logicOnly}|${s.tone.name}"
        return "answer:" + MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
    }
    fun adjust(regenerate: Boolean = false) {
        if (_state.value.busy || _state.value.weatherLoading || _state.value.garminBusy || _state.value.preparingDevice) return
        request = viewModelScope.launch {
            val s = _state.value; val key = cacheKey(s)
            if (s.logicOnly) {
                val fallback = cautiousFallback(s)
                _state.update { it.copy(result = fallback, resultCached = false, message = null, busy = false) }
                return@launch
            }
            val cached = if (regenerate) null else prefs.getString(key, null)?.let { runCatching {
                val o = JSONObject(it); Session(SessionType.valueOf(o.getString("type")), o.getDouble("km"), o.getString("reason"), o.getString("source"), o.optString("noteType", "none"),
                    o.optBoolean("reasonByCode"), o.optBoolean("distanceClamped"))
            }.getOrNull() }
            if (cached != null) { _state.update { it.copy(result = Planner.enforce(s.plan, cached, s.checkIn, s.weather, s.note), resultCached = true, message = null) }; return@launch }
            _state.update { it.copy(busy = true, message = null, aiResponseRejected = false) }
            try {
                val priorReason = s.result?.takeIf { regenerate && it.source != "Safety rules" }?.reason
                val priorLocalDecision = s.result?.takeIf { regenerate && it.source == "On-device AI" }
                val answer = coach.adjust(s.plan, s.checkIn, s.note, s.weather, s.cloudAllowed, s.tone, previousReason = priorReason,
                    previousLocalDecision = priorLocalDecision)
                prefs.edit().putString(key, JSONObject().put("type", answer.type.name).put("km", answer.km).put("reason", answer.reason)
                    .put("source", answer.source).put("noteType", answer.noteType).put("reasonByCode", answer.reasonByCode).put("distanceClamped", answer.distanceClamped).toString()).apply()
                _state.update { it.copy(result = answer, resultCached = false, busy = false) }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) _state.update { it.copy(result = cautiousFallback(s), resultCached = false,
                    busy = false, message = "AI timed out. This recommendation uses offline safety rules.") }
                else throw e
            }
            catch (e: Exception) {
                val message = when {
                    !coach.configured -> "AI isn't configured yet. This recommendation uses offline safety rules."
                    !s.cloudAllowed -> "${DeviceAiDiagnostics.describe(e)} This recommendation uses offline safety rules."
                    else -> "${DeviceAiDiagnostics.describeCloud(e)} This recommendation uses offline safety rules."
                }
                val cautious = cautiousFallback(s)
                _state.update { it.copy(result = cautious, resultCached = false, busy = false, message = message,
                    aiResponseRejected = e is RecommendationValidationException,
                    deviceStatus = if (!s.cloudAllowed) DeviceAiDiagnostics.describe(e) else it.deviceStatus) }
            }
        }
    }

    private fun cautiousFallback(s: PacerState): Session {
        val fallback = Planner.fallback(s.plan, s.checkIn, s.weather, s.note)
        if (s.plan.type == SessionType.REST && s.note.isNotBlank()) return fallback.copy(reason =
            "Today stays a rest day. " + (if (Planner.illnessOrPain(s.note)) "Your note mentions illness or pain." else Planner.optionalRunBlocker(s.plan, s.checkIn)?.let { "An extra run is blocked because $it." }
                ?: "AI is needed to assess your request for an easy run."))
        return if (Planner.illnessOrPain(s.note))
            Session(SessionType.REST, 0.0, "Your note mentions a possible illness or injury. Rest today; the offline planner can't assess this note.", "Safety rules") else fallback
    }
}
