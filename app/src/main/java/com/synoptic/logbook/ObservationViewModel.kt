package com.synoptic.logbook

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val REGEX_CUSTOM_ID_SANITIZE = Regex("[^a-z0-9_]")

// ---------------------------------------------------------------------------
// Shared constants + pure helpers
// ---------------------------------------------------------------------------
val SYNOPTIC_HOURS = listOf("0000", "0300", "0600", "0900", "1200", "1500", "1800", "2100")

val WIND_DIRECTIONS = listOf(
    "Calm (00)", "N (36)", "NNE (02)", "NE (05)", "ENE (07)", "E (09)", "ESE (11)",
    "SE (14)", "SSE (16)", "S (18)", "SSW (20)", "SW (23)", "WSW (25)", "W (27)",
    "WNW (29)", "NW (32)", "NNW (34)"
)

val GROUND_OPTIONS = listOf("Wet", "Soft", "Dry", "Cracked", "Flooded", "Snow covered")

/** Standard Okta codes for the cloud-amount dropdowns (0–8 or obscured "/"). */
val OKTA_OPTIONS = listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "/")

val DEFAULT_QUICK_TAGS = listOf(
    "⚡ Lightning",
    "🌧️ Rain Started",
    "💨 Squall / Gusts",
    "🌫️ Fog Bank",
    "☀️ Solar Halo",
    "⚙️ Barometer Check"
)

enum class FKey(val label: String) {
    DRY("Dry bulb"),
    WET("Wet bulb"),
    DEW("Dew pt"),
    RH("RH %"),
    VAPOUR("Vapour"),
    WIND_SPEED("Wind kt"),
    WIND_DIR("Wind dir"),
    TOTAL_CLOUD("Cloud amt"),
    VIS("Visibility"),
    LOW_CT("Low cloud"),
    MED_CT("Med cloud"),
    HIGH_CT("High cloud"),
    LOW_OKTA("Low okta"),
    MED_OKTA("Med okta"),
    HIGH_OKTA("High okta"),
    SLP("SLP"),
    MSLP("MSLP"),
    PAST_SLP("Past SLP"),
    MAX("Max"),
    MAX_SET("Max set"),
    MIN("Min"),
    MIN_SET("Min set"),
    RAIN("Rain (mm)"),
    GROUND("Ground"),
    EVAP("Evaporation"),
    WATER("Water temp")
}

val FOCUS_CHAIN = listOf(
    FKey.DRY, FKey.WET, FKey.DEW, FKey.RH, FKey.VAPOUR,
    FKey.WIND_SPEED, FKey.WIND_DIR, FKey.TOTAL_CLOUD, FKey.VIS,
    FKey.LOW_CT, FKey.MED_CT, FKey.HIGH_CT,
    FKey.LOW_OKTA, FKey.MED_OKTA, FKey.HIGH_OKTA,
    FKey.SLP, FKey.MSLP, FKey.PAST_SLP,
    FKey.MAX, FKey.MAX_SET, FKey.MIN, FKey.MIN_SET,
    FKey.RAIN, FKey.GROUND,
    FKey.EVAP, FKey.WATER
)

const val CURSOR_TARGET_DONE = "__DONE__"

/** Resolves the next field for cursor/IME navigation, honoring per-box overrides with visibility fallback. */
fun resolveNextFocusTarget(
    from: FKey,
    visibleChain: List<FKey>,
    overrides: Map<FKey, String>
): FKey? {
    val overrideVal = overrides[from]
    if (overrideVal == CURSOR_TARGET_DONE) return null
    if (overrideVal != null) {
        val target = try { FKey.valueOf(overrideVal) } catch (_: IllegalArgumentException) { null }
        if (target != null && target != from && target in visibleChain) {
            return target
        }
    }
    val idx = visibleChain.indexOf(from)
    return if (idx >= 0) visibleChain.getOrNull(idx + 1) else null
}

enum class EditableOptionCategory(
    val title: String,
    val prefKey: String,
    val defaults: List<String>
) {
    GROUND("Ground condition", "opts_ground", GROUND_OPTIONS),
    WIND_DIR("Wind direction", "opts_wind_dir", WIND_DIRECTIONS),
    OKTA("Cloud okta", "opts_okta", OKTA_OPTIONS),
    NOTE_TAGS("Mini Notepad tags", "opts_note_tags", DEFAULT_QUICK_TAGS)
}

fun addOptionItem(list: List<String>, rawText: String): List<String> {
    val trimmed = rawText.trim()
    if (trimmed.isBlank()) return list
    if (list.any { it.equals(trimmed, ignoreCase = true) }) return list
    return list + trimmed
}

fun renameOptionItem(list: List<String>, index: Int, newText: String): List<String> {
    if (index !in list.indices) return list
    val trimmed = newText.trim()
    if (trimmed.isBlank()) return list
    if (list.indices.any { it != index && list[it].equals(trimmed, ignoreCase = true) }) return list
    return list.toMutableList().apply { set(index, trimmed) }
}

fun moveOptionItem(list: List<String>, index: Int, delta: Int): List<String> {
    val target = index + delta
    if (index !in list.indices || target !in list.indices) return list
    return list.toMutableList().apply {
        val tmp = get(index)
        set(index, get(target))
        set(target, tmp)
    }
}

fun removeOptionItem(list: List<String>, index: Int): List<String> {
    if (index !in list.indices) return list
    return list.toMutableList().apply { removeAt(index) }
}

enum class OktaThumbDock(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

/** Splits editable okta options into 3-column matrix rows plus a dedicated '/' (Obscured) flag. */
fun splitOktaMatrixOptions(options: List<String>): Pair<List<List<String>>, Boolean> {
    val hasSlash = options.any { it == "/" }
    val gridRows = options.filter { it != "/" }.chunked(3)
    return gridRows to hasSlash
}

/** Short meteorological label under standard WMO 0..8 okta numerals. */
fun oktaSkyMeaning(code: String): String = when (code) {
    "0" -> "Clear"
    "1" -> "1/8"
    "2" -> "2/8"
    "3" -> "3/8"
    "4" -> "Half"
    "5" -> "5/8"
    "6" -> "6/8"
    "7" -> "7/8"
    "8" -> "Overcast"
    else -> ""
}

/**
 * Rounds the current UTC time to the NEAREST 3-hourly synoptic hour,
 * e.g. 11:03 -> "1200", 08:50 -> "0900", 23:45 -> next day's "0000".
 * Implemented by shifting the clock forward half a window (90 min) and
 * rounding down, which also keeps the observation DATE on the correct day.
 */
fun synopticHourFor(millis: Long): String {
    val shifted = millis + HALF_WINDOW_MS
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.timeInMillis = shifted
    val hour = (cal.get(Calendar.HOUR_OF_DAY) / 3) * 3
    return String.format(Locale.US, "%02d00", hour)
}

/** The UTC date (ddMMyyyy) of the observation window the current time belongs to. */
fun observationDateUtc(millis: Long): String = todayUtc(millis + HALF_WINDOW_MS)

/** Half of a 3-hour synoptic window: the "nearest" rounding offset. */
private const val HALF_WINDOW_MS = 90L * 60L * 1000L

fun todayUtc(millis: Long): String {
    // Date_month_year identification format: ddMMyyyy (e.g. 10092026)
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.timeInMillis = millis
    return String.format(
        Locale.US, "%02d%02d%04d",
        cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR)
    )
}

/** Parses ddMMyyyy into UTC midnight epoch millis for Material 3 DatePicker without local timezone shift. */
internal fun ddMMyyyyToUtcMillis(
    dateUtc: String,
    fallbackNowMillis: Long = System.currentTimeMillis()
): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    if (dateUtc.length == 8) {
        val d = dateUtc.substring(0, 2).toIntOrNull()
        val m = dateUtc.substring(2, 4).toIntOrNull()
        val y = dateUtc.substring(4, 8).toIntOrNull()
        if (d != null && m != null && y != null && m in 1..12 && d in 1..31) {
            cal.clear()
            cal.set(y, m - 1, d, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
    cal.timeInMillis = fallbackNowMillis
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH)
    val d = cal.get(Calendar.DAY_OF_MONTH)
    cal.clear()
    cal.set(y, m, d, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/** a - b formatted to exactly 1 decimal place with meteorological tendency sign (e.g. "+1.2", "-0.8", "0.0"). Empty while either input is missing. */
fun formatDifference(a: String, b: String): String {
    val x = a.trim().toDoubleOrNull() ?: return ""
    val y = b.trim().toDoubleOrNull() ?: return ""
    val diff = x - y
    return if (diff > 0.0) String.format(Locale.US, "+%.1f", diff)
           else String.format(Locale.US, "%.1f", diff)
}

const val UNLOCK_HOLD_DURATION_MS = 2000L

/** Clamps hold progress into 0f..1f for the 2-second delayed unlock gesture. */
fun unlockHoldFraction(elapsedMs: Long, durationMs: Long = UNLOCK_HOLD_DURATION_MS): Float {
    if (durationMs <= 0L) return 1f
    if (elapsedMs <= 0L) return 0f
    return (elapsedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** Remaining whole seconds (ceiling) while holding to unlock. */
fun unlockRemainingSeconds(progress: Float, durationMs: Long = UNLOCK_HOLD_DURATION_MS): Int {
    val clamped = progress.coerceIn(0f, 1f)
    val remainingMs = ((1f - clamped) * durationMs).toLong()
    return ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
}

// ---------------------------------------------------------------------------
// ViewModel: owns ALL sheet state + persistence logic. The UI only observes.
// ---------------------------------------------------------------------------

/** Simple state-based router between the two screens. */
enum class AppScreen { FORM, HISTORY }

enum class AppThemeMode(val key: String, val label: String) {
    LIGHT("light", "Light"),
    SOFT_DARK("soft_dark", "Soft Dark"),
    GLASS_HUD("glass_hud", "Glass HUD")
}

fun resolveThemeMode(savedKey: String?, legacyDarkTheme: Boolean): AppThemeMode {
    if (savedKey != null) {
        return AppThemeMode.values().firstOrNull { it.key == savedKey } ?: AppThemeMode.LIGHT
    }
    return if (legacyDarkTheme) AppThemeMode.GLASS_HUD else AppThemeMode.LIGHT
}

internal fun resolvePersistTargetId(existing: WeatherObservationEntity?): Long = existing?.id ?: 0L

/** Room @Upsert returns the new rowId on insert and -1L when updating an existing row in place. */
internal fun resolveSavedObservationId(upsertedId: Long, targetId: Long): Long =
    if (upsertedId > 0L) upsertedId else targetId

internal fun resolveIndexById(records: List<WeatherObservationEntity>, id: Long?): Int? {
    if (id == null) return null
    return records.indexOfFirst { it.id == id }.takeIf { it >= 0 }
}

internal fun resolveCurrentRecordIndex(
    records: List<WeatherObservationEntity>,
    viewIndex: Int?,
    editingId: Long?
): Int? = viewIndex ?: resolveIndexById(records, editingId)

internal fun canStartupAutoLoad(
    hasAnyData: Boolean,
    viewIndex: Int?,
    editingId: Long?
): Boolean = !hasAnyData && viewIndex == null && editingId == null

internal fun shouldSkipLoadedAutoCalc(
    firstInput: String,
    secondInput: String,
    loadedBaseline: Pair<String, String>?
): Boolean = loadedBaseline != null && firstInput == loadedBaseline.first && secondInput == loadedBaseline.second

internal fun shouldAutoSyncClock(
    manualHour: String?,
    manualDate: String?,
    viewIndex: Int?
): Boolean = manualHour == null && manualDate == null && viewIndex == null

internal fun resolveAlignedViewIndex(
    records: List<WeatherObservationEntity>,
    editingId: Long?,
    currentViewIndex: Int?,
    manualHour: String?,
    manualDate: String?
): Int? {
    if (editingId == null || currentViewIndex == null) return currentViewIndex
    if (manualHour == null && manualDate == null) return currentViewIndex
    return resolveIndexById(records, editingId) ?: currentViewIndex
}

internal enum class PendingInstallAction { NONE, CLEAR_ONLY, LAUNCH_AND_CLEAR }

internal fun resolvePendingInstallAction(
    hasPendingApk: Boolean,
    apkExists: Boolean,
    canInstallPackages: Boolean
): PendingInstallAction {
    if (!hasPendingApk) return PendingInstallAction.NONE
    if (!apkExists) return PendingInstallAction.CLEAR_ONLY
    return if (canInstallPackages) PendingInstallAction.LAUNCH_AND_CLEAR else PendingInstallAction.NONE
}

internal fun csvEscape(s: String): String = "\"${s.replace("\"", "\"\"")}\""

internal fun buildCsvExport(list: List<WeatherObservationEntity>): String {
    val header = "ID,Date_UTC,Hour_UTC,DryBulb_C,WetBulb_C,DewPoint_C,RH_Pct,VapourPressure,WindSpeed_kt,WindDir,TotalCloud,Visibility,LowCloudType,MedCloudType,HighCloudType,LowCloudOkta,MedCloudOkta,HighCloudOkta,SLP_hPa,PastSLP_hPa,PressureDiff,MSLP_hPa,MaxTemp_C,MaxTempSet_C,MinTemp_C,MinTempSet_C,Rain_mm,GroundCondition,Evaporation_mm,WaterTemp_C,Remarks,CustomFields\n"
    val rows = list.joinToString("\n") { e ->
        listOf(
            e.id, e.dateUtc, e.synopticHourUtc, e.dryBulbC, e.wetBulbC, e.dewPointC,
            e.relativeHumidityPct, e.vapourPressure, e.windSpeedKt, csvEscape(e.windDirectionCode),
            e.totalCloudAmount, e.visibilityCode, csvEscape(e.lowCloudType), csvEscape(e.mediumCloudType),
            csvEscape(e.highCloudType), e.lowCloudAmount, e.mediumCloudAmount, e.highCloudAmount,
            e.slp, e.pastSlp, e.pressureChange, e.mslp, e.maxTempC, e.maxTempAfterSetC,
            e.minTempC, e.minTempAfterSetC, e.rainMm, csvEscape(e.groundCondition),
            e.evaporationMm, e.waterTempC,
            csvEscape(e.remarks),
            csvEscape(e.customFieldsJson)
        ).joinToString(",")
    }
    return header + rows
}

internal data class PsychroDisplay(
    val dewPoint: String,
    val rh: String,
    val vapourPressure: String
)

internal suspend fun computePsychroDisplay(dbStr: String, wbStr: String): PsychroDisplay {
    val db = dbStr.trim().toDoubleOrNull()
    val wb = wbStr.trim().toDoubleOrNull()
    if (db == null || wb == null || wb > db) {
        return PsychroDisplay("", "", "")
    }
    MeteorologicalCalculator800.awaitLoaded()
    val res = MeteorologicalCalculator800.calculatePsychrometrics(db, wb)
    return PsychroDisplay(
        dewPoint = res.dewPoint?.let { String.format(Locale.US, "%.1f", it) } ?: "",
        rh = res.rh?.let { it.roundToInt().toString() } ?: "",
        vapourPressure = res.vp?.let { String.format(Locale.US, "%.2f", it) } ?: ""
    )
}

internal suspend fun computeMslpDisplay(dbStr: String, slpStr: String): String {
    val db = dbStr.trim().toDoubleOrNull()
    val s = slpStr.trim().toDoubleOrNull()
    if (db == null || s == null) return ""
    MeteorologicalCalculator800.awaitLoaded()
    val mslpVal = MeteorologicalCalculator800.calculateMslp(db, s)
    return mslpVal?.let { String.format(Locale.US, "%.1f", it) } ?: ""
}

enum class CustomFieldType {
    DECIMAL,
    INTEGER,
    TEXT
}

data class CustomFieldTemplate(
    val id: String,
    val label: String,
    val type: CustomFieldType,
    val unit: String = ""
)

class ObservationViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.getInstance(app).observationDao()

    // ---------- Screen Lock (1-Tap Lock, 2-Second Hold to Unlock) ----------
    val isScreenLocked = mutableStateOf(false)

    fun lockScreen() {
        showSideNotepad.value = false
        isScreenLocked.value = true
    }

    fun unlockScreen() {
        isScreenLocked.value = false
    }

    fun toggleScreenLock() {
        isScreenLocked.value = !isScreenLocked.value
    }

    // ---------- Mini Notepad & Custom Input Boxes ----------
    val showSideNotepad = mutableStateOf(false)
    val showAddCustomFieldDialog = mutableStateOf(false)
    val remarks = mutableStateOf("")
    val customFieldTemplates = mutableStateOf<List<CustomFieldTemplate>>(emptyList())
    val customFieldValues = mutableStateMapOf<String, String>()

    // ---------- Cursor Flow (Per-Box Next Target) & Editable Picker Options ----------
    val showCursorFlowDialog = mutableStateOf(false)
    val showOptionsEditorDialog = mutableStateOf(false)
    val editingOptionCategory = mutableStateOf(EditableOptionCategory.GROUND)
    val cursorNextOverrides = mutableStateOf<Map<FKey, String>>(emptyMap())
    val groundOptions = mutableStateOf(GROUND_OPTIONS)
    val windDirectionOptions = mutableStateOf(WIND_DIRECTIONS)
    val oktaOptions = mutableStateOf(OKTA_OPTIONS)
    val quickTagOptions = mutableStateOf(DEFAULT_QUICK_TAGS)
    val oktaThumbDock = mutableStateOf(OktaThumbDock.CENTER)

    val hasAttachedNotes: Boolean by derivedStateOf {
        remarks.value.isNotBlank() || customFieldValues.values.any { it.isNotBlank() }
    }

    // ---------- Top capsule: synoptic hour & date ----------
    val manualHour = mutableStateOf<String?>(null)
    val manualDate = mutableStateOf<String?>(null)
    val showHourPicker = mutableStateOf(false)
    val nowMillis = mutableStateOf(System.currentTimeMillis())

    // ---------- Section 1 : left column ----------
    val dryBulb = mutableStateOf("")
    val wetBulb = mutableStateOf("")
    val dewPoint = mutableStateOf("")
    val rh = mutableStateOf("")
    val vapourPressure = mutableStateOf("")

    // ---------- Section 1 : right column ----------
    val windSpeed = mutableStateOf("")
    val windDirection = mutableStateOf("")
    val totalCloud = mutableStateOf("")
    val visibility = mutableStateOf("")

    // ---------- Section 1 : type of cloud ----------
    val lowCloudType = mutableStateOf("")
    val mediumCloudType = mutableStateOf("")
    val highCloudType = mutableStateOf("")
    val lowCloudAmount = mutableStateOf("")
    val mediumCloudAmount = mutableStateOf("")
    val highCloudAmount = mutableStateOf("")

    // ---------- Section 2 : pressure ----------
    val slp = mutableStateOf("")
    val pastSlp = mutableStateOf("")
    val mslp = mutableStateOf("")

    // ---------- Section 3 : max/min temps ----------
    val maxTemp = mutableStateOf("")
    val maxTempAfterSet = mutableStateOf("")
    val minTemp = mutableStateOf("")
    val minTempAfterSet = mutableStateOf("")

    // ---------- Section 4 : rain & ground ----------
    val rain = mutableStateOf("")
    val ground = mutableStateOf("")

    // ---------- Section 5 : evaporation & water temp ----------
    val evaporation = mutableStateOf("")
    val waterTemp = mutableStateOf("")

    private val allSheetFields: Array<MutableState<String>> = arrayOf(
        dryBulb, wetBulb, dewPoint, rh, vapourPressure,
        windSpeed, windDirection, totalCloud, visibility,
        lowCloudType, mediumCloudType, highCloudType,
        lowCloudAmount, mediumCloudAmount, highCloudAmount,
        slp, pastSlp, mslp, maxTemp, maxTempAfterSet,
        minTemp, minTempAfterSet, rain, ground, evaporation, waterTemp
    )

    val showWindPicker = mutableStateOf(false)
    val showGroundPicker = mutableStateOf(false)
    val showLowOktaPicker = mutableStateOf(false)
    val showMedOktaPicker = mutableStateOf(false)
    val showHighOktaPicker = mutableStateOf(false)
    val showTotalOktaPicker = mutableStateOf(false)
    val saving = mutableStateOf(false)
    val saveStatus = mutableStateOf<String?>(null) // subtle "Saved" indicator

    // ---------- Record navigation ----------
    val records: StateFlow<List<WeatherObservationEntity>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val viewIndex = mutableStateOf<Int?>(null)      // null = blank "NEW" sheet
    val editingId = mutableStateOf<Long?>(null)     // id of the record being edited
    val editingDate = mutableStateOf<String?>(null) // original date of that record

    // ---------- Active slot state (decoupled from clock drift) ----------
    val activeSlotHour = mutableStateOf(synopticHourFor(nowMillis.value))
    val activeSlotDate = mutableStateOf(observationDateUtc(nowMillis.value))

    // ---------- Derived state (recomputed on each read/composition) ----------
    /** AUTO snap: rounds the live UTC clock down to the closest 3-hourly synoptic hour. */
    val autoHour: String get() = synopticHourFor(nowMillis.value)
    val isAuto: Boolean get() = manualHour.value == null
    val selectedHour: String get() = if (isAuto && viewIndex.value == null) activeSlotHour.value else (manualHour.value ?: activeSlotHour.value)
    val isAutoDate: Boolean get() = manualDate.value == null
    val selectedDate: String get() = manualDate.value ?: editingDate.value ?: activeSlotDate.value

    var lastSavedSignature: String? = null
    private val saveMutex = Mutex()

    fun hasAnyData(): Boolean {
        for (i in allSheetFields.indices) {
            if (allSheetFields[i].value.isNotBlank()) return true
        }
        if (remarks.value.isNotBlank()) return true
        for (v in customFieldValues.values) {
            if (v.isNotBlank()) return true
        }
        return false
    }

    fun currentSignature(date: String = selectedDate, hour: String = selectedHour): String {
        val sb = StringBuilder(192)
        for (i in allSheetFields.indices) {
            if (i > 0) sb.append('\u0000')
            sb.append(allSheetFields[i].value)
        }
        sb.append('\u0000').append(hour)
            .append('\u0000').append(date)
            .append('\u0000').append(remarks.value)
            .append('\u0000')
        if (customFieldValues.isNotEmpty()) {
            val sorted = customFieldValues.entries.sortedBy { it.key }
            for (i in sorted.indices) {
                if (i > 0) sb.append(';')
                val entry = sorted[i]
                sb.append(entry.key).append('=').append(entry.value)
            }
        }
        return sb.toString()
    }

    // Main synoptic hours: the only slots where max/min temps and
    // evaporation/water readings are taken (Sections 3 & 5).
    val isMainSynoptic: Boolean by derivedStateOf { selectedHour == "0300" || selectedHour == "1200" }

    /** The ONLY auto box: slp - pastSlp. */
    val pressureChange: String by derivedStateOf { formatDifference(slp.value, pastSlp.value) }

    val viewing: WeatherObservationEntity?
        get() = viewIndex.value?.let { records.value.getOrNull(it) }

    val posLabel: String
        get() {
            val idx = viewIndex.value
            val v = viewing
            return if (idx == null || v == null) "NEW"
            else "${records.value.size - idx}/${records.value.size} · ${v.synopticHourUtc}"
        }

    val canGoOlder: Boolean
        get() {
            val idx = viewIndex.value
            val list = records.value
            return list.isNotEmpty() && (idx == null || idx < list.lastIndex)
        }

    val canGoNewer: Boolean
        get() = viewIndex.value != null

    // ---------- Navigation + theme (Milestone 7) ----------
    private val prefs = app.getSharedPreferences("synoptic_prefs", Context.MODE_PRIVATE)

    fun loadCustomFieldTemplates(): List<CustomFieldTemplate> {
        val jsonStr = prefs.getString("custom_field_templates", null) ?: return emptyList()
        return try {
            val array = JSONArray(jsonStr)
            val list = mutableListOf<CustomFieldTemplate>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "")
                val label = obj.optString("label", "")
                val typeStr = obj.optString("type", "TEXT")
                val type = try { CustomFieldType.valueOf(typeStr) } catch (_: Exception) { CustomFieldType.TEXT }
                val unit = obj.optString("unit", "")
                if (id.isNotBlank() && label.isNotBlank()) {
                    list.add(CustomFieldTemplate(id, label, type, unit))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomFieldTemplates(templates: List<CustomFieldTemplate>) {
        customFieldTemplates.value = templates
        val array = JSONArray()
        templates.forEach { t ->
            val obj = JSONObject()
            obj.put("id", t.id)
            obj.put("label", t.label)
            obj.put("type", t.type.name)
            obj.put("unit", t.unit)
            array.put(obj)
        }
        prefs.edit().putString("custom_field_templates", array.toString()).apply()
    }

    fun addCustomFieldTemplate(label: String, type: CustomFieldType, unit: String) {
        val trimmedLabel = label.trim()
        if (trimmedLabel.isBlank()) return
        val id = "cf_" + System.currentTimeMillis() + "_" + trimmedLabel.lowercase(Locale.ROOT).replace(REGEX_CUSTOM_ID_SANITIZE, "_")
        val newTemplate = CustomFieldTemplate(id = id, label = trimmedLabel, type = type, unit = unit.trim())
        saveCustomFieldTemplates(customFieldTemplates.value + newTemplate)
    }

    fun removeCustomFieldTemplate(id: String) {
        saveCustomFieldTemplates(customFieldTemplates.value.filter { it.id != id })
        customFieldValues.remove(id)
    }

    // ---------- Cursor Flow & Editable Options Persistence ----------
    private fun loadCursorNextOverrides(): Map<FKey, String> {
        val raw = prefs.getString("cursor_next_overrides", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<FKey, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val fromName = keys.next()
                val targetVal = obj.optString(fromName, "")
                val fromKey = try { FKey.valueOf(fromName) } catch (_: IllegalArgumentException) { null }
                if (fromKey != null && targetVal.isNotBlank()) {
                    result[fromKey] = targetVal
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveCursorNextOverrides(map: Map<FKey, String>) {
        cursorNextOverrides.value = map
        if (map.isEmpty()) {
            prefs.edit().remove("cursor_next_overrides").apply()
            return
        }
        val obj = JSONObject()
        map.forEach { (from, target) -> obj.put(from.name, target) }
        prefs.edit().putString("cursor_next_overrides", obj.toString()).apply()
    }

    fun setCursorNextTarget(from: FKey, target: String?) {
        val next = cursorNextOverrides.value.toMutableMap()
        if (target.isNullOrBlank()) next.remove(from) else next[from] = target
        saveCursorNextOverrides(next)
    }

    fun resetAllCursorFlow() {
        saveCursorNextOverrides(emptyMap())
    }

    fun optionsStateFor(category: EditableOptionCategory): MutableState<List<String>> = when (category) {
        EditableOptionCategory.GROUND -> groundOptions
        EditableOptionCategory.WIND_DIR -> windDirectionOptions
        EditableOptionCategory.OKTA -> oktaOptions
        EditableOptionCategory.NOTE_TAGS -> quickTagOptions
    }

    private fun loadEditableOptions(category: EditableOptionCategory): List<String> {
        val raw = prefs.getString(category.prefKey, null) ?: return category.defaults
        return try {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotBlank()) add(v)
                }
            }
            if (list.isEmpty() && category != EditableOptionCategory.NOTE_TAGS) category.defaults else list
        } catch (_: Exception) {
            category.defaults
        }
    }

    private fun saveEditableOptions(category: EditableOptionCategory, items: List<String>) {
        optionsStateFor(category).value = items
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString(category.prefKey, arr.toString()).apply()
    }

    fun addEditableOption(category: EditableOptionCategory, rawText: String) {
        val current = optionsStateFor(category).value
        val updated = addOptionItem(current, rawText)
        if (updated !== current) saveEditableOptions(category, updated)
    }

    fun renameEditableOption(category: EditableOptionCategory, index: Int, newText: String) {
        val current = optionsStateFor(category).value
        val updated = renameOptionItem(current, index, newText)
        if (updated !== current) saveEditableOptions(category, updated)
    }

    fun moveEditableOption(category: EditableOptionCategory, index: Int, delta: Int) {
        val current = optionsStateFor(category).value
        val updated = moveOptionItem(current, index, delta)
        if (updated !== current) saveEditableOptions(category, updated)
    }

    fun removeEditableOption(category: EditableOptionCategory, index: Int) {
        val current = optionsStateFor(category).value
        if (category != EditableOptionCategory.NOTE_TAGS && current.size <= 1) return
        val updated = removeOptionItem(current, index)
        if (updated !== current) saveEditableOptions(category, updated)
    }

    fun resetEditableOptions(category: EditableOptionCategory) {
        optionsStateFor(category).value = category.defaults
        prefs.edit().remove(category.prefKey).apply()
    }

    private fun loadOktaThumbDock(): OktaThumbDock {
        val raw = prefs.getString("okta_thumb_dock", null) ?: return OktaThumbDock.CENTER
        return try { OktaThumbDock.valueOf(raw) } catch (_: IllegalArgumentException) { OktaThumbDock.CENTER }
    }

    fun setOktaThumbDock(dock: OktaThumbDock) {
        oktaThumbDock.value = dock
        prefs.edit().putString("okta_thumb_dock", dock.name).apply()
    }

    fun serializeCustomFieldsJson(): String {
        if (customFieldValues.isEmpty()) return ""
        val obj = JSONObject()
        customFieldValues.forEach { (k, v) ->
            if (v.isNotBlank()) {
                obj.put(k, v)
            }
        }
        return if (obj.length() > 0) obj.toString() else ""
    }

    fun parseCustomFieldsJson(jsonStr: String) {
        customFieldValues.clear()
        if (jsonStr.isBlank()) return
        try {
            val obj = JSONObject(jsonStr)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                customFieldValues[key] = obj.optString(key, "")
            }
        } catch (_: Exception) {
            // ignore malformed
        }
    }

    fun appendRemark(text: String) {
        val cur = remarks.value.trimEnd()
        remarks.value = if (cur.isBlank()) text else "$cur; $text"
    }

    fun appendUtcStamp() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val stamp = String.format(Locale.US, "[%02d:%02d UTC] ", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        val cur = remarks.value
        remarks.value = if (cur.isBlank()) stamp else if (cur.endsWith("\n") || cur.endsWith(" ")) "$cur$stamp" else "$cur $stamp"
    }

    val currentScreen = mutableStateOf(AppScreen.FORM)
    val showSettingsDialog = mutableStateOf(false)
    val themeMode = mutableStateOf(
        resolveThemeMode(
            savedKey = prefs.getString("theme_mode", null),
            legacyDarkTheme = prefs.getBoolean("dark_theme", false)
        )
    )
    val isDarkTheme: Boolean
        get() = themeMode.value != AppThemeMode.LIGHT

    // ---------- Validation & User Limits ----------
    val validationLimits = mutableStateOf(ValidationLimits.load(app))
    val showLimitsDialog = mutableStateOf(false)

    fun updateLimits(newLimits: ValidationLimits) {
        validationLimits.value = newLimits
        ValidationLimits.save(getApplication(), newLimits)
    }

    private val loadedPsychroInputs = mutableStateOf<Pair<String, String>?>(null)
    private val loadedBaroInputs = mutableStateOf<Pair<String, String>?>(null)

    // Physical Sanity Checks
    // 1. Wet Bulb <= Dry Bulb
    val isWbExceedsDb: Boolean by derivedStateOf {
        val db = dryBulb.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val wb = wetBulb.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        wb > db
    }

    // 2. Max Temp >= Dry Bulb (main synoptic hours 0300/1200 UTC only)
    val isMaxLessThanDb: Boolean by derivedStateOf {
        isMaxLessThanDbForHour(
            max = maxTemp.value.trim().toDoubleOrNull(),
            db = dryBulb.value.trim().toDoubleOrNull(),
            isMainSynoptic = isMainSynoptic
        )
    }

    // 3. Max Temp > Min Temp (main synoptic hours 0300/1200 UTC only)
    val isMaxLessOrEqualToMin: Boolean by derivedStateOf {
        isMaxLessOrEqualToMinForHour(
            max = maxTemp.value.trim().toDoubleOrNull(),
            min = minTemp.value.trim().toDoubleOrNull(),
            isMainSynoptic = isMainSynoptic
        )
    }

    // Field error indicators (subtle red outline, no layout changes)
    val dryBulbError: Boolean by derivedStateOf {
        val v = dryBulb.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        if (lim.enabled && (v < lim.dbMin || v > lim.dbMax)) return@derivedStateOf true
        if (isWbExceedsDb) return@derivedStateOf true
        if (isMaxLessThanDb) return@derivedStateOf true
        false
    }

    val wetBulbError: Boolean by derivedStateOf {
        val v = wetBulb.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        if (lim.enabled && (v < lim.wbMin || v > lim.wbMax)) return@derivedStateOf true
        if (isWbExceedsDb) return@derivedStateOf true
        false
    }

    val maxTempError: Boolean by derivedStateOf {
        val v = maxTemp.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        if (lim.enabled && (v < lim.dbMin || v > lim.dbMax)) return@derivedStateOf true
        if (isMaxLessThanDb) return@derivedStateOf true
        if (isMaxLessOrEqualToMin) return@derivedStateOf true
        false
    }

    val minTempError: Boolean by derivedStateOf {
        val v = minTemp.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        if (lim.enabled && (v < lim.dbMin || v > lim.dbMax)) return@derivedStateOf true
        if (isMaxLessOrEqualToMin) return@derivedStateOf true
        false
    }

    val maxTempSetError: Boolean by derivedStateOf {
        val v = maxTempAfterSet.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        lim.enabled && (v < lim.dbMin || v > lim.dbMax)
    }

    val minTempSetError: Boolean by derivedStateOf {
        val v = minTempAfterSet.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        lim.enabled && (v < lim.dbMin || v > lim.dbMax)
    }

    val slpError: Boolean by derivedStateOf {
        val v = slp.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        lim.enabled && (v < lim.slpMin || v > lim.slpMax)
    }

    val pastSlpError: Boolean by derivedStateOf {
        val v = pastSlp.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        val lim = validationLimits.value
        lim.enabled && (v < lim.slpMin || v > lim.slpMax)
    }

    val rainError: Boolean by derivedStateOf {
        val v = rain.value.trim().toDoubleOrNull() ?: return@derivedStateOf false
        isRainOutOfBounds(v, validationLimits.value)
    }

    fun setThemeMode(mode: AppThemeMode) {
        if (mode != AppThemeMode.GLASS_HUD) {
            prefs.edit().putString("last_non_hud_theme", mode.key).apply()
        }
        themeMode.value = mode
        prefs.edit()
            .putString("theme_mode", mode.key)
            .putBoolean("dark_theme", mode == AppThemeMode.GLASS_HUD)
            .apply()
    }

    fun setGlassHudEnabled(enabled: Boolean) {
        if (enabled) {
            if (themeMode.value != AppThemeMode.GLASS_HUD) {
                prefs.edit().putString("last_non_hud_theme", themeMode.value.key).apply()
            }
            setThemeMode(AppThemeMode.GLASS_HUD)
        } else {
            val fallbackKey = prefs.getString("last_non_hud_theme", AppThemeMode.SOFT_DARK.key)
            val fallback = AppThemeMode.values().firstOrNull {
                it.key == fallbackKey && it != AppThemeMode.GLASS_HUD
            } ?: AppThemeMode.SOFT_DARK
            setThemeMode(fallback)
        }
    }

    fun openHistory() { currentScreen.value = AppScreen.HISTORY }

    fun openForm() { currentScreen.value = AppScreen.FORM }

    /** Exports all saved observations to a standard CSV file and triggers the Android share sheet. */
    fun exportCsv(context: Context) {
        viewModelScope.launch {
            val list = records.value
            if (list.isEmpty()) return@launch

            try {
                val file = withContext(Dispatchers.IO) {
                    val csvContent = buildCsvExport(list)
                    File(context.cacheDir, "synoptic_logbook_export.csv").apply {
                        writeText(csvContent)
                    }
                }

                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Synoptic Logbook Data Export")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Export Synoptic Observations").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } catch (e: Exception) {
                e.printStackTrace()
                saveStatus.value = "Export failed"
            }
        }
    }

    val showDeleteConfirm = mutableStateOf(false)

    /**
     * Deletes the record currently attached to the sheet (or the one being viewed)
     * and resets the UI to a blank "NEW" sheet. Safe: guarded by a confirm dialog.
     */
    fun deleteCurrentRecord() {
        viewModelScope.launch {
            saveMutex.withLock {
                val id = editingId.value ?: return@withLock
                dao.deleteById(id)
                showDeleteConfirm.value = false
                viewIndex.value = null
                clearSheet()
                saveStatus.value = null
            }
        }
    }

    /** From the History list: load the tapped record into the sheet and return to the form. */
    fun openRecord(e: WeatherObservationEntity) {
        viewIndex.value = records.value.indexOfFirst { it.id == e.id }.takeIf { it >= 0 }
        loadRecord(e)
        currentScreen.value = AppScreen.FORM
    }

    // ---------- Over-The-Air (OTA) Updates ----------
    val currentAppVersion: String = BuildConfig.VERSION_NAME
    val updateInfo = mutableStateOf<UpdateInfo?>(null)
    val isCheckingUpdate = mutableStateOf(false)
    val downloadProgress = mutableStateOf<Float?>(null)
    val showUpdateDialog = mutableStateOf(false)
    val updateStatusMessage = mutableStateOf<String?>(null)
    internal var pendingApkFile: File? = null

    fun checkForUpdates(isManual: Boolean = false) {
        viewModelScope.launch {
            isCheckingUpdate.value = true
            updateStatusMessage.value = null
            try {
                val info = UpdateManager.checkLatestRelease(currentAppVersion)
                if (info != null) {
                    updateInfo.value = info
                    showUpdateDialog.value = true
                } else if (isManual) {
                    updateStatusMessage.value = "You are on the latest version ($currentAppVersion)"
                }
            } catch (e: Exception) {
                if (isManual) {
                    updateStatusMessage.value = "Failed to check for updates: ${e.localizedMessage}"
                }
            } finally {
                isCheckingUpdate.value = false
            }
        }
    }

    fun startDownloadAndUpdate(context: Context) {
        val info = updateInfo.value ?: return
        viewModelScope.launch {
            updateStatusMessage.value = null
            pendingApkFile = null
            downloadProgress.value = 0f
            val apkFile = UpdateManager.downloadApk(
                context = context,
                apkUrl = info.apkUrl,
                fileName = info.apkFileName,
                onProgress = { progress ->
                    downloadProgress.value = progress
                }
            )
            downloadProgress.value = null
            if (apkFile != null) {
                showUpdateDialog.value = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                    pendingApkFile = apkFile
                }
                try {
                    UpdateManager.installApk(context, apkFile)
                } catch (_: Exception) {
                    pendingApkFile = null
                    updateStatusMessage.value = "Failed to launch update installer."
                }
            } else {
                updateStatusMessage.value = "Download failed. Please check internet connection."
            }
        }
    }

    init {
        // Load custom field templates, cursor flow rules, and custom picker options
        customFieldTemplates.value = loadCustomFieldTemplates()
        cursorNextOverrides.value = loadCursorNextOverrides()
        groundOptions.value = loadEditableOptions(EditableOptionCategory.GROUND)
        windDirectionOptions.value = loadEditableOptions(EditableOptionCategory.WIND_DIR)
        oktaOptions.value = loadEditableOptions(EditableOptionCategory.OKTA)
        quickTagOptions.value = loadEditableOptions(EditableOptionCategory.NOTE_TAGS)
        oktaThumbDock.value = loadOktaThumbDock()

        // Aggressive update check on app launch
        checkForUpdates(isManual = false)

        // Load 800mb meteorological tables asynchronously on IO dispatcher
        viewModelScope.launch(Dispatchers.IO) {
            MeteorologicalCalculator800.loadTables(getApplication())
        }

        // Reactive 800mb Psychrometric Calculation (Dry Bulb + Wet Bulb -> Dew Point, RH%, VP)
        viewModelScope.launch {
            snapshotFlow { Triple(dryBulb.value, wetBulb.value, loadedPsychroInputs.value) }
                .collectLatest { (dbStr, wbStr, loaded) ->
                    if (shouldSkipLoadedAutoCalc(dbStr, wbStr, loaded)) return@collectLatest
                    loadedPsychroInputs.value = null
                    val display = computePsychroDisplay(dbStr, wbStr)
                    dewPoint.value = display.dewPoint
                    rh.value = display.rh
                    vapourPressure.value = display.vapourPressure
                }
        }

        // Reactive 800mb Barometric Reduction (Dry Bulb + SLP -> MSLP)
        viewModelScope.launch {
            snapshotFlow { Triple(dryBulb.value, slp.value, loadedBaroInputs.value) }
                .collectLatest { (dbStr, slpStr, loaded) ->
                    if (shouldSkipLoadedAutoCalc(dbStr, slpStr, loaded)) return@collectLatest
                    loadedBaroInputs.value = null
                    mslp.value = computeMslpDisplay(dbStr, slpStr)
                }
        }

        // Keep viewIndex aligned with editingId if Room emits shifted indices while viewing a record
        viewModelScope.launch {
            records.collect { list ->
                val aligned = resolveAlignedViewIndex(
                    records = list,
                    editingId = editingId.value,
                    currentViewIndex = viewIndex.value,
                    manualHour = manualHour.value,
                    manualDate = manualDate.value
                )
                if (aligned != viewIndex.value) {
                    viewIndex.value = aligned
                }
            }
        }

        // Initial slot load on startup: load existing observation if already recorded
        viewModelScope.launch {
            val initHour = synopticHourFor(nowMillis.value)
            val initDate = observationDateUtc(nowMillis.value)
            activeSlotHour.value = initHour
            activeSlotDate.value = initDate
            val existing = dao.findByDateAndHour(initDate, initHour)
            if (existing != null && canStartupAutoLoad(hasAnyData(), viewIndex.value, editingId.value)) {
                loadRecord(existing, preserveAuto = true)
            }
        }

        // Clock ticker: while the hour and date are AUTO, keep nowMillis fresh and
        // smoothly transition synoptic slots if the 90-minute window rolls over.
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                if (shouldAutoSyncClock(manualHour.value, manualDate.value, viewIndex.value)) {
                    nowMillis.value = System.currentTimeMillis()
                    val newHour = autoHour
                    val newDate = observationDateUtc(nowMillis.value)
                    if (newHour != activeSlotHour.value || newDate != activeSlotDate.value) {
                        switchToSlot(newDate, newHour)
                    }
                }
            }
        }

        // ---------- Auto-save (debounced 500 ms) ----------
        // Any change to any field schedules a save for the active slot. Rapid
        // keystrokes restart the 500 ms wait via collectLatest.
        viewModelScope.launch {
            snapshotFlow {
                val sig = currentSignature(selectedDate, selectedHour)
                sig to hasAnyData()
            }
                .drop(1) // ignore the values captured at startup
                .collectLatest { (signature, hasData) ->
                    if (!hasData) return@collectLatest // never persist a blank sheet
                    if (signature == lastSavedSignature) return@collectLatest // skip if unchanged
                    delay(500)                        // debounce
                    saveMutex.withLock {
                        val curDate = selectedDate
                        val curHour = selectedHour
                        if (hasAnyData() && currentSignature(curDate, curHour) != lastSavedSignature) {
                            persistLocked(curDate, curHour)
                        }
                    }
                }
        }
    }

    /**
     * Called on Android lifecycle ON_RESUME: immediately syncs the live clock
     * and transitions synoptic windows if time crossed into a new slot while minimized.
     */
    fun onResume() {
        val pending = pendingApkFile
        if (pending != null) {
            val app = getApplication<Application>()
            val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || app.packageManager.canRequestPackageInstalls()
            when (resolvePendingInstallAction(true, pending.exists(), canInstall)) {
                PendingInstallAction.CLEAR_ONLY -> pendingApkFile = null
                PendingInstallAction.LAUNCH_AND_CLEAR -> {
                    pendingApkFile = null
                    try {
                        UpdateManager.installApk(app, pending)
                    } catch (_: Exception) {
                        updateStatusMessage.value = "Failed to launch update installer."
                    }
                }
                PendingInstallAction.NONE -> Unit
            }
        }
        if (shouldAutoSyncClock(manualHour.value, manualDate.value, viewIndex.value)) {
            nowMillis.value = System.currentTimeMillis()
            val newHour = autoHour
            val newDate = observationDateUtc(nowMillis.value)
            if (newHour != activeSlotHour.value || newDate != activeSlotDate.value) {
                viewModelScope.launch {
                    switchToSlot(newDate, newHour)
                }
            }
        }
    }

    /**
     * Called on Android lifecycle ON_PAUSE: flushes any pending debounced edits
     * immediately to Room SQLite so zero keystrokes or data are ever lost.
     */
    fun flushSave() {
        viewModelScope.launch {
            saveMutex.withLock {
                val curDate = selectedDate
                val curHour = selectedHour
                persistLocked(curDate, curHour)
            }
        }
    }

    /**
     * Transitions between synoptic observation slots.
     * Guarantees zero data loss and zero data bleed:
     * 1. Safely flushes and saves any unsaved data from the current sheet to its own slot.
     * 2. Queries Room SQLite for the target slot before mutating active slot state.
     * 3. Atomically updates slot metadata and loads the existing record or resets a clean sheet.
     */
    suspend fun switchToSlot(
        targetDate: String,
        targetHour: String,
        newManualHour: String? = manualHour.value,
        newManualDate: String? = manualDate.value
    ) {
        saveMutex.withLock {
            // 1. Flush any pending unsaved changes on the current sheet to its own slot
            val oldDate = selectedDate
            val oldHour = selectedHour
            if (hasAnyData() && currentSignature(oldDate, oldHour) != lastSavedSignature) {
                persistLocked(oldDate, oldHour)
            }

            // 2. Look up existing record for target slot before mutating slot state
            val existing = dao.findByDateAndHour(targetDate, targetHour)

            // 3. Atomically update slot state and load record or reset sheet
            manualHour.value = newManualHour
            manualDate.value = newManualDate
            activeSlotDate.value = targetDate
            activeSlotHour.value = targetHour

            if (existing != null) {
                viewIndex.value = if (newManualHour == null && newManualDate == null) {
                    null
                } else {
                    records.value.indexOfFirst { it.id == existing.id }.takeIf { it >= 0 }
                }
                loadRecord(existing, preserveAuto = isAuto)
            } else {
                viewIndex.value = null
                clearFieldsOnly()
                editingId.value = null
                editingDate.value = targetDate
                lastSavedSignature = null
                saveStatus.value = null
            }
        }
    }

    /** Clears all input field values without altering session slot metadata. */
    fun clearFieldsOnly() {
        loadedPsychroInputs.value = "" to ""
        loadedBaroInputs.value = "" to ""
        for (i in allSheetFields.indices) {
            allSheetFields[i].value = ""
        }
        remarks.value = ""
        customFieldValues.clear()
    }

    // ---------- Record navigation ----------
    fun loadRecord(e: WeatherObservationEntity, preserveAuto: Boolean = false) {
        loadedPsychroInputs.value = e.dryBulbC to e.wetBulbC
        loadedBaroInputs.value = e.dryBulbC to e.slp
        dryBulb.value = e.dryBulbC
        wetBulb.value = e.wetBulbC
        dewPoint.value = e.dewPointC
        rh.value = e.relativeHumidityPct
        vapourPressure.value = e.vapourPressure
        windSpeed.value = e.windSpeedKt
        windDirection.value = e.windDirectionCode
        totalCloud.value = e.totalCloudAmount
        visibility.value = e.visibilityCode
        lowCloudType.value = e.lowCloudType
        mediumCloudType.value = e.mediumCloudType
        highCloudType.value = e.highCloudType
        lowCloudAmount.value = e.lowCloudAmount
        mediumCloudAmount.value = e.mediumCloudAmount
        highCloudAmount.value = e.highCloudAmount
        slp.value = e.slp
        pastSlp.value = e.pastSlp
        mslp.value = e.mslp
        maxTemp.value = e.maxTempC
        maxTempAfterSet.value = e.maxTempAfterSetC
        minTemp.value = e.minTempC
        minTempAfterSet.value = e.minTempAfterSetC
        rain.value = e.rainMm
        ground.value = e.groundCondition
        evaporation.value = e.evaporationMm
        waterTemp.value = e.waterTempC
        remarks.value = e.remarks
        parseCustomFieldsJson(e.customFieldsJson)

        if (!preserveAuto) {
            manualHour.value = e.synopticHourUtc
            manualDate.value = e.dateUtc
        }
        activeSlotHour.value = e.synopticHourUtc
        activeSlotDate.value = e.dateUtc
        editingId.value = e.id
        editingDate.value = e.dateUtc
        lastSavedSignature = currentSignature(e.dateUtc, e.synopticHourUtc)
    }

    fun clearSheet() {
        clearFieldsOnly()
        manualHour.value = null
        manualDate.value = null
        editingId.value = null
        editingDate.value = null
        lastSavedSignature = null
        saveStatus.value = null
        nowMillis.value = System.currentTimeMillis()
        activeSlotHour.value = synopticHourFor(nowMillis.value)
        activeSlotDate.value = observationDateUtc(nowMillis.value)
    }

    fun selectHour(hour: String?) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val targetHour = hour ?: synopticHourFor(now)
            val targetDate = if (hour == null) observationDateUtc(now) else selectedDate
            val newManualDate = if (hour == null) null else manualDate.value
            if (hour == null) {
                nowMillis.value = now
            }
            switchToSlot(
                targetDate = targetDate,
                targetHour = targetHour,
                newManualHour = hour,
                newManualDate = newManualDate
            )
        }
    }

    fun setManualDate(dateUtc: String?) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val targetDate = dateUtc ?: observationDateUtc(now)
            if (dateUtc == null) {
                nowMillis.value = now
            }
            switchToSlot(
                targetDate = targetDate,
                targetHour = selectedHour,
                newManualHour = manualHour.value,
                newManualDate = dateUtc
            )
        }
    }

    fun goOlder() {
        val initialRecords = records.value
        val curIdx = resolveCurrentRecordIndex(initialRecords, viewIndex.value, editingId.value)
        val next = (curIdx ?: -1) + 1
        val targetRec = initialRecords.getOrNull(next) ?: return
        val targetId = targetRec.id
        viewModelScope.launch {
            val curDate = selectedDate
            val curHour = selectedHour
            if (hasAnyData() && currentSignature(curDate, curHour) != lastSavedSignature) {
                persistCurrentSheet(curDate, curHour)
            }
            val latestRecords = records.value
            val resolvedIdx = resolveIndexById(latestRecords, targetId) ?: next
            val resolvedRec = latestRecords.getOrNull(resolvedIdx) ?: targetRec
            loadRecord(resolvedRec, preserveAuto = false)
            viewIndex.value = resolvedIdx
        }
    }

    fun goNewer() {
        val cur = viewIndex.value ?: return
        val initialRecords = records.value
        val targetRec = if (cur == 0) null else initialRecords.getOrNull(cur - 1) ?: return
        val targetId = targetRec?.id
        viewModelScope.launch {
            val curDate = selectedDate
            val curHour = selectedHour
            if (hasAnyData() && currentSignature(curDate, curHour) != lastSavedSignature) {
                persistCurrentSheet(curDate, curHour)
            }
            if (cur == 0) {
                viewIndex.value = null
                val now = System.currentTimeMillis()
                val liveHour = synopticHourFor(now)
                val liveDate = observationDateUtc(now)
                nowMillis.value = now
                switchToSlot(
                    targetDate = liveDate,
                    targetHour = liveHour,
                    newManualHour = null,
                    newManualDate = null
                )
            } else {
                val latestRecords = records.value
                val resolvedIdx = resolveIndexById(latestRecords, targetId) ?: (cur - 1)
                val resolvedRec = latestRecords.getOrNull(resolvedIdx) ?: targetRec!!
                loadRecord(resolvedRec, preserveAuto = false)
                viewIndex.value = resolvedIdx
            }
        }
    }

    // ---------- Persistence (Thread-safe via saveMutex) ----------
    suspend fun persistCurrentSheet(targetDate: String, targetHour: String) {
        saveMutex.withLock {
            persistLocked(targetDate, targetHour)
        }
    }

    private suspend fun persistLocked(targetDate: String, targetHour: String) {
        if (!hasAnyData()) return
        if (currentSignature(targetDate, targetHour) == lastSavedSignature) return
        saving.value = true
        saveStatus.value = "Saving…"
        try {
            val existing = dao.findByDateAndHour(targetDate, targetHour)
            val targetId = resolvePersistTargetId(existing)

            // Hidden-temps guard: sections 3 & 5 only apply at 0300/1200 UTC.
            val isMain = targetHour == "0300" || targetHour == "1200"
            val maxTempV = if (isMain) maxTemp.value else ""
            val maxTempAfterSetV = if (isMain) maxTempAfterSet.value else ""
            val minTempV = if (isMain) minTemp.value else ""
            val minTempAfterSetV = if (isMain) minTempAfterSet.value else ""
            val evaporationV = if (isMain) evaporation.value else ""
            val waterTempV = if (isMain) waterTemp.value else ""

            val upsertedId = dao.upsert(
                WeatherObservationEntity(
                    id = targetId,
                    dateUtc = targetDate,
                    synopticHourUtc = targetHour,
                    dryBulbC = dryBulb.value,
                    wetBulbC = wetBulb.value,
                    dewPointC = dewPoint.value,
                    relativeHumidityPct = rh.value,
                    vapourPressure = vapourPressure.value,
                    windSpeedKt = windSpeed.value,
                    windDirectionCode = windDirection.value,
                    totalCloudAmount = totalCloud.value,
                    visibilityCode = visibility.value,
                    lowCloudType = lowCloudType.value,
                    mediumCloudType = mediumCloudType.value,
                    highCloudType = highCloudType.value,
                    lowCloudAmount = lowCloudAmount.value,
                    mediumCloudAmount = mediumCloudAmount.value,
                    highCloudAmount = highCloudAmount.value,
                    slp = slp.value,
                    pastSlp = pastSlp.value,
                    pressureChange = pressureChange,
                    mslp = mslp.value,
                    maxTempC = maxTempV,
                    maxTempAfterSetC = maxTempAfterSetV,
                    minTempC = minTempV,
                    minTempAfterSetC = minTempAfterSetV,
                    rainMm = rain.value,
                    groundCondition = ground.value,
                    evaporationMm = evaporationV,
                    waterTempC = waterTempV,
                    remarks = remarks.value,
                    customFieldsJson = serializeCustomFieldsJson()
                )
            )
            val savedId = resolveSavedObservationId(upsertedId, targetId)
            editingId.value = savedId
            editingDate.value = targetDate
            lastSavedSignature = currentSignature(targetDate, targetHour)

            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            val t = String.format(
                Locale.US, "%02d:%02d",
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
            )
            saveStatus.value = "Saved $t UTC"
        } catch (e: Exception) {
            saveStatus.value = "Save error"
        } finally {
            saving.value = false
        }
    }

    fun doSave() {
        viewModelScope.launch {
            persistCurrentSheet(selectedDate, selectedHour)
        }
    }
}