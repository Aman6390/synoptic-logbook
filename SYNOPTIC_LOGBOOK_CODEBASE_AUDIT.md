# Synoptic Pad (`com.synoptic.logbook`) — Codebase & Google Neon High Audit Pack

> **Contents**
> 1. [Detailed Audit Prompt for Google Neon High](#1-detailed-audit-prompt-for-google-neon-high)
> 2. [Non-Negotiable Features Checklist](#2-non-negotiable-features-checklist)
> 3. [Performance Optimization Mandate (Zero Visual / Functional Regression)](#3-performance-optimization-mandate-zero-visual--functional-regression)
> 4. [Complete Codebase](#4-complete-codebase)

---

## 1. Detailed Audit Prompt for Google Neon High

Copy and paste the prompt below (along with this entire `.md` file attached or pasted):

```markdown
You are a Principal Android Engineer, Jetpack Compose Performance Architect, and Safety-Critical Systems Auditor.

I am providing the complete source code, build configuration, unit tests, and meteorological lookup CSV assets for **Synoptic Pad** (`com.synoptic.logbook`, v1.0.16), an offline-first Android Jetpack Compose meteorological synoptic logbook app built for IMD 800 mb surface stations.

Perform a deep, exhaustive audit across THREE objectives:

### Objective A — Exhaustive Bug, Race Condition & Crash Scan
Scan every file line-by-line for bugs, edge cases, silent data corruption, crashes, memory/resource leaks, and broken flows. Specifically scrutinize:
1. **Concurrency, Lifecycle & Auto-Save Races**:
   - `ObservationViewModel.init`, `snapshotFlow` debounced auto-save (500 ms), `flushSave()` on `ON_PAUSE`, `onResume()` slot rollover, `switchToSlot()`, `goOlder()`, `goNewer()`, `openRecord()`, `deleteCurrentRecord()`, and `selectHour()` / `setManualDate()`.
   - Check `isLoadingRecord` non-atomic/coroutine race conditions with `snapshotFlow` collectors (psychrometrics, barometric reduction, and auto-save).
   - Check `MeteorologicalCalculator800.isLoaded` race on startup: if a user opens an observation or types `dryBulb`/`wetBulb`/`slp` before `Dispatchers.IO` finishes `loadTables()`, does calculation silently stay skipped until next edit?
   - Check `lastSavedSignature` vs `editingId` / `editingDate` when switching between manual date/hour, historical records, and `NEW` sheets.
2. **Room Database, Migrations & Duplicate Prevention**:
   - `AppDatabase` (`MIGRATION_4_5` + `fallbackToDestructiveMigration()`), `WeatherObservationEntity` composite unique index `(dateUtc, synopticHourUtc)`, and `ObservationDao.insert` using `OnConflictStrategy.REPLACE` (check if `REPLACE` deletes & re-inserts with a new `id`, whether `editingId` / `viewIndex` desyncs, or if `targetId = existing?.id ?: editingId.value.takeIf { editingDate.value == targetDate } ?: 0L` has edge-case bugs when changing date or hour!).
   - Check `ObservationDao.observeAll()` chronological `ORDER BY` string slicing on `dateUtc` (`ddMMyyyy`) + `synopticHourUtc`.
3. **800 mb IMD Meteorological Engine (`MeteorologicalCalculator800.kt`) & CSV Assets**:
   - Verify CSV parsing against the actual headers/rows in `app/src/main/assets/tables/*.csv`.
   - Check `roundToNearestPointTwo` for negative temperatures (e.g., `-14.7`, `-0.3`, `-0.1` -> `"-0"` vs `"0"`!), `roundToNearestHalf` for negative/boundary values, `getVpExact` `"-0"` handling, and `calculateMslp` floating-point rounding / `nextCol` upper bound / missing `corrections` keys.
   - Check `InputStream` / `BufferedReader` resource closing in `loadTablesFromStreams`.
4. **Jetpack Compose UI, Focus Management, Gestures & Memory**:
   - `LogbookScreen` focus chain (`FOCUS_CHAIN`, `FocusRequester` map): check what happens if `advance()` requests focus on a hidden/not-yet-composed `FocusRequester` (e.g. `AnimatedVisibility` for Sections 3 & 5, or `SideNotepadPanel`), or when `FocusRequester.requestFocus()` is called before composition settles.
   - Check `ScreenLockPillButton` (`pointerInput(isLocked)` coroutine cancellation, rapid taps, accessibility `onClick` vs pointer gesture, `Animatable` state leaks).
   - Check `DecimalField`, `IntegerField`, `VisibilityField`, `PickerField`, and `CustomBoxItem` input validation, cursor jump on invalid input, negative sign handling, and `SideNotepadPanel` / `OptionMatrixSheet` / `HourPickerDialog` (`android.app.DatePickerDialog` theme/UTC/timezone issues!).
5. **OTA Updater (`UpdateManager.kt`), CSV Export & Permissions**:
   - `UpdateManager.downloadApk`: check `HttpURLConnection` leak on redirect (`finalConnection` not disconnected in `finally`), non-200 HTTP handling, partial/corrupt APK overwrite on failed download, `onProgress` called from `Dispatchers.IO` updating Compose `MutableState`.
   - `exportCsv`: check main-thread file I/O, CSV injection/escaping (e.g., `windDirectionCode`, `groundCondition`, newlines in `remarks` or `customFieldsJson`), and `FileProvider` cleanup.
6. **Build, ProGuard/R8 & Manifest**:
   - Check `app/build.gradle.kts`, `AndroidManifest.xml`, `file_paths.xml`, and `.github/workflows/release.yml` for release/signing/SDK 34 compatibility issues (e.g., `adjustPan` vs `imePadding()`, `REQUEST_INSTALL_PACKAGES` on Android 14).

### Objective B — Non-Negotiable Features Integrity Verification
Check every single feature listed in **Section 2 (Non-Negotiable Features Checklist)** below. For each feature:
- State whether it is **SOLID**, **AT RISK**, or **BROKEN**, with exact `file:line` references.
- Identify any scenario (rapid typing, midnight UTC rollover, background/resume, locking screen mid-edit, switching themes, editing custom fields, slow network) that can break that feature.

### Objective C — Maximum Speed & Runtime Performance Optimization (Zero Visual / Functional Regression)
I want this app to be **as fast and responsive as physically possible** (cold start, typing latency, table calculation, slot switching, scrolling, history list, APK size/R8) **without altering its visual appearance, animations, colors, layout, or any core functionality**.
Provide concrete, drop-in optimizations for:
1. Cold-start & CSV table loading speed (`MeteorologicalCalculator800` data structures, primitive/packed lookup keys instead of `String.format` + nested `Map<String, MutableMap<String, Double>>`).
2. Compose recomposition scope & allocation elimination (eliminating full-screen recomposition on every keystroke in `LogbookScreen`, moving `snapshotFlow` / derived flags / `Regex` allocations out of `@Composable` bodies, `derivedStateOf`, `remember`ing styles/colors/lambdas, `SideNotepadPanel` & `HistoryScreen` performance).
3. Background threading & IO offloading (`exportCsv`, `SharedPreferences`, Room queries).
4. Release build / R8 / compiler optimizations (`isMinifyEnabled = true`, Compose compiler stability/metrics, Baseline Profile readiness) with exact ProGuard rules so nothing breaks.

### Required Output Format
Structure your response strictly as:
1. **Executive Risk Summary** (counts by severity: `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`).
2. **Bug & Edge-Case Findings** (ranked `CRITICAL` -> `LOW`, each with: `Title`, `Location (File:Line)`, `Root Cause`, `Failure Scenario`, `Exact Fix`).
3. **Non-Negotiable Features Audit Table** (status + notes for every feature #1–#13).
4. **High-Impact Performance Optimization Plan** (ranked by latency/recomposition impact, with before/after code and proof that appearance & behavior remain identical).
5. **Verification & Test Gaps** (missing unit/instrumentation tests to add).
```

---

## 2. Non-Negotiable Features Checklist

Neon must verify none of the following features break under edge cases or optimizations:

1. **3-Hourly Synoptic Auto-Slot & 90-Minute Rounding Window**:
   - Rounds current UTC time to nearest 3-hourly synoptic slot (`0000`, `0300`, `0600`, `0900`, `1200`, `1500`, `1800`, `2100`) using `+90 min` (`HALF_WINDOW_MS`), including UTC midnight date rollover (`observationDateUtc`).
   - Top `SynopticHourCapsule` shows `AUTO` vs `MANUAL` badge; manual hour and manual date overrides via `HourPickerDialog` (`android.app.DatePickerDialog` + Reset to Today + Auto follow clock).
   - Ticker (`30_000 ms`) + `ON_RESUME` (`vm.onResume()`) automatically transition slots on window rollover with zero data loss and zero data bleed between slots.
2. **Main (`0300` & `1200` UTC) vs Intermediate Synoptic Hour Rules**:
   - Sections 3 (`MAX / MIN TEMPS (°C)`) and 5 (`EVAPORATION & WATER`) appear with spring `AnimatedVisibility` only at `0300` and `1200` UTC.
   - Intermediate hours hide those 6 fields in UI and persist `""` for them in Room (`persistCurrentSheet`).
3. **Exact 800 mb IMD Psychrometric & Barometric Reduction Engine**:
   - Loads 7 CSV tables from `assets/tables/`: `dew_point_table.csv`, `rh_table.csv`, `dew_point_high.csv`, `rh_high.csv`, `vp_table.csv`, `bar_reduction_table.csv`, `correction_table.csv`.
   - Entering `dryBulb` + `wetBulb` (`wb <= db`) reactively computes and fills `dewPoint` (`%.1f`), `rh` (`roundToInt`), and `vapourPressure` (`%.2f`).
   - Entering `dryBulb` + `slp` reactively computes and fills `mslp` (`%.1f`).
   - `pressureChange` (`Diff` box) auto-computes `slp - pastSlp` (`+x.x`, `-x.x`, `0.0`) with green/amber color coding.
   - Calculated fields remain manually editable if observer overrides them.
4. **Auto-Save, Duplicate Guard & Pause/Crash Safety**:
   - 500 ms debounced auto-save via `snapshotFlow` + immediate `ON_PAUSE` `flushSave()`.
   - Blank sheets are never persisted (`hasAnyData()`).
   - Thread-safe `saveMutex` + Room composite unique index `(dateUtc, synopticHourUtc)` prevents duplicate "twin" records.
5. **Field-Level Validation Limits & Physical Sanity Checks**:
   - Configurable `ValidationLimits` (master toggle + `dbMin`/`dbMax`, `wbMin`/`wbMax`, `slpMin`/`slpMax`, `rainMax`) persisted in `synoptic_validation_limits` SharedPreferences.
   - Physical sanity checks: `wetBulb <= dryBulb`, `maxTemp >= dryBulb`, `maxTemp > minTemp`.
   - Errors highlight field outlines without shifting layout or blocking entry.
6. **1-Tap Screen Lock / 2-Second Hold to Unlock**:
   - `ScreenLockPillButton`: 1 tap locks immediately (with haptic feedback, clears focus, keeps screen on via `FLAG_KEEP_SCREEN_ON`, shows locked banner, sets form inputs read-only, disables navigation/delete/capsule/flashlight).
   - Unlocking requires a continuous 2000 ms (`UNLOCK_HOLD_DURATION_MS`) press-and-hold with live progress fill, countdown (`HOLD 2s` / `HOLD 1s`), and haptic confirmation; short taps trigger the pulsing unlock hint banner.
7. **Torch / Flashlight Toggle**:
   - Hardware `CameraManager` torch toggle next to the record navigation pill, synced via `CameraManager.TorchCallback`, disabled when screen is locked or no flash exists.
8. **Cursor Flow (Auto Focus Shifting & Custom Next-Box Overrides)**:
   - Sequential `FOCUS_CHAIN` across visible fields via IME `Next` / `Done` and picker selection.
   - Per-box next-target overrides (`CursorFlowDialog`) persisted in `synoptic_prefs` with safe fallback when target field is hidden at intermediate synoptic hours.
   - Advancing into a picker field (`WIND_DIR`, `GROUND`, `TOTAL_CLOUD`, `LOW_OKTA`, `MED_OKTA`, `HIGH_OKTA`) automatically opens its picker sheet.
9. **Ambidextrous Option Matrix Pickers & Editable Options**:
   - `OptionMatrixSheet` for Total/Low/Med/High Okta (3-column matrix + dedicated `/` Obscured button + WMO labels via `oktaSkyMeaning`), Wind Direction (3-column), and Ground Condition (2-column).
   - Ambidextrous `LEFT` / `CENTER` / `RIGHT` thumb dock persisted in SharedPreferences.
   - `OptionsEditorDialog` allows adding, renaming, reordering (up/down), removing, and resetting options for Ground, Wind Direction, Okta, and Note Tags.
10. **Mini Notepad & Dynamic Custom Input Boxes**:
    - Slide-over `SideNotepadPanel` with persistent station `CustomFieldTemplate`s (`DECIMAL`, `INTEGER`, `TEXT` + unit) in SharedPreferences and per-observation values serialized in `WeatherObservationEntity.customFieldsJson`.
    - Station remarks field with editable quick weather tags, `+ UTC Stamp`, clear text, active indicator dot on notepad icon, and clickable preview snippet chip on the main sheet.
11. **Record Navigation, History Screen & CSV Export**:
    - Sub-header `<` / `>` record stepping (`NEW` vs `idx/total · hour`), delete confirmation dialog.
    - `HistoryScreen` (`LazyColumn` newest-first) with tap-to-open and 32-column CSV export shared via `FileProvider` (`Intent.ACTION_SEND`).
12. **3 Themes (Apple Light, Soft Dark, Google Glass HUD)**:
    - `AppThemeMode`: `LIGHT` (`AppleLightColorScheme`), `SOFT_DARK` (`SoftDarkColorScheme`), `GLASS_HUD` (`GlassDarkColorScheme`), plus quick Google Glass HUD switch & legacy `dark_theme` migration.
13. **GitHub Releases OTA Self-Updater**:
    - Checks `Aman6390/synoptic-logbook` GitHub Releases API on launch and manually from Settings, compares semantic versions (`isNewerVersion`), downloads `.apk` with progress indicator, and triggers system installer via `FileProvider` + `ACTION_MANAGE_UNKNOWN_APP_SOURCES` check.

---

## 3. Performance Optimization Mandate (Zero Visual / Functional Regression)

- **Preserve 100% of Appearance**: All three color schemes, typography (`CellTextStyle`, tracking, weights), corner radii, borders, paddings, spring physics (`dampingRatio`, `stiffness`), and layout hierarchy must remain visually identical.
- **Preserve 100% of Core Behavior**: Every calculation, validation rule, auto-save timing, lock gesture, focus jump, and persistence format must remain intact.
- **Target Hot Paths**:
  1. App cold start & `MeteorologicalCalculator800` CSV parsing + lookup allocations.
  2. Compose recomposition fan-out in `LogbookScreen` (currently reads all 26+ `MutableState`s and derived getters in one large composable).
  3. Per-keystroke allocations (`Regex(...)` recreated inside `DecimalField` & `CustomBoxItem`, `currentSignature` string building).
  4. Main-thread I/O (`exportCsv`, synchronous `SharedPreferences` reads).
  5. Release APK shrinking/optimization (`isMinifyEnabled = false` in `app/build.gradle.kts`).

---

## 4. Complete Codebase

> **Excluded from this export**:
> - Binary/generated/local files: `.gradle/`, `app/build/`, `app/synoptic_release.jks`, `gradle/wrapper/gradle-wrapper.jar`, `local.properties`, `tests/*.png`, `tests/*.html` (visual preview artifacts).
> - Included below: **All** Kotlin source files, unit tests, Gradle/build configs, AndroidManifest, XML resources, GitHub release workflow, and all 7 meteorological CSV lookup tables in `app/src/main/assets/tables/`.

### `build.gradle.kts`

````kotlin
plugins {
    id("com.android.application") version "8.2.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.10" apply false
    id("com.google.devtools.ksp") version "1.9.10-1.0.13" apply false
}
````

### `settings.gradle.kts`

````kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "SynopticLogbook"
include(":app")
````

### `gradle.properties`

````properties
org.gradle.jvmargs=-Xmx4096m -XX:MaxMetaspaceSize=1024m
android.useAndroidX=true
android.enableJetifier=true
````

### `gradle/wrapper/gradle-wrapper.properties`

````properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
networkTimeout=10000
retries=0
retryBackOffMs=500
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
````

### `app/build.gradle.kts`

````kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.synoptic.logbook"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.synoptic.logbook"
        minSdk = 26
        targetSdk = 34
        versionCode = 17
        versionName = "1.0.16"
    }

    signingConfigs {
        create("release") {
            storeFile = file("synoptic_release.jks")
            storePassword = "synoptic123"
            keyAlias = "synoptic"
            keyPassword = "synoptic123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.3"
    }
}

dependencies {
    // Jetpack Compose for the UI
    implementation(platform("androidx.compose:compose-bom:2023.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.0")
    
    // Room SQLite Database for local storage
    val roomVersion = "2.6.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    ksp("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
}
````

### `app/src/main/AndroidManifest.xml`

````xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />

    <application
        android:allowBackup="true"
        android:label="Synoptic Pad"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.Light.NoActionBar">
        
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustPan">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
        
    </application>

</manifest>
````

### `app/src/main/res/xml/file_paths.xml`

````xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <cache-path name="cached_files" path="." />
    <external-cache-path name="ext_cached_files" path="." />
</paths>
````

### `.github/workflows/release.yml`

````yaml
name: Build & Release APK

on:
  push:
    tags:
      - 'v*'
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build:
    name: Build & Publish Release APK
    runs-on: ubuntu-latest

    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v3

      - name: Grant execute permission for gradlew
        run: chmod +x gradlew

      - name: Build Release APK
        env:
          GRADLE_OPTS: "-Xmx4096m -XX:MaxMetaspaceSize=1024m"
        run: ./gradlew assembleRelease --no-daemon

      - name: Rename APK with Tag Version
        run: |
          TAG_NAME="${GITHUB_REF_NAME:-latest}"
          cp app/build/outputs/apk/release/app-release.apk "synoptic-logbook-${TAG_NAME}.apk"
          echo "Generated synoptic-logbook-${TAG_NAME}.apk"

      - name: Create GitHub Release & Upload APK
        uses: softprops/action-gh-release@v2
        if: startsWith(github.ref, 'refs/tags/')
        with:
          files: synoptic-logbook-*.apk
          generate_release_notes: true
          draft: false
          prerelease: false
````

### `.gitignore`

````gitignore
# Gradle / build outputs
.gradle/
build/
app/build/

# Local environment
local.properties

# IDE
.idea/
*.iml
````

### `README.md`

````markdown
# synoptic-logbook
````

### `app/src/main/java/com/synoptic/logbook/AppDatabase.kt`

````kotlin
package com.synoptic.logbook

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [WeatherObservationEntity::class], version = 5, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun observationDao(): ObservationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE observations ADD COLUMN remarks TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE observations ADD COLUMN customFieldsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "synoptic_logbook.db"
                )
                    .addMigrations(MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
````

### `app/src/main/java/com/synoptic/logbook/WeatherObservationEntity.kt`

````kotlin
package com.synoptic.logbook

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One observation. A record is strictly identified by the combination of
 * [dateUtc] (ddMMyyyy) and [synopticHourUtc] (e.g. "0900") — enforced by the
 * composite unique index below, so duplicate "twins" are impossible at the
 * database level as well as in the ViewModel guard.
 */
@Entity(
    tableName = "observations",
    indices = [
        Index(
            value = ["dateUtc", "synopticHourUtc"],
            name = "index_observations_dateUtc_synopticHourUtc",
            unique = true
        )
    ]
)
data class WeatherObservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,

    // Header
    val dateUtc: String = "",
    val synopticHourUtc: String = "",

    // ---- Section 1 : left column ----
    val dryBulbC: String = "",
    val wetBulbC: String = "",
    val dewPointC: String = "",
    val relativeHumidityPct: String = "",
    val vapourPressure: String = "",

    // ---- Section 1 : right column ----
    val windSpeedKt: String = "",       // whole numbers only
    val windDirectionCode: String = "", // e.g. "E (09)"
    val totalCloudAmount: String = "",  // 0-8 or "/"
    val visibilityCode: String = "",    // 90-99

    // ---- Section 1 : type of cloud ----
    val lowCloudType: String = "",
    val mediumCloudType: String = "",
    val highCloudType: String = "",
    val lowCloudAmount: String = "",    // 0-8 or "/"
    val mediumCloudAmount: String = "",
    val highCloudAmount: String = "",

    // ---- Section 2 : pressure ----
    val slp: String = "",
    val pastSlp: String = "",
    val pressureChange: String = "",    // auto: slp - pastSlp (1 decimal)
    val mslp: String = "",

    // ---- Section 3 : max/min temps ----
    val maxTempC: String = "",
    val maxTempAfterSetC: String = "",
    val minTempC: String = "",
    val minTempAfterSetC: String = "",

    // ---- Section 4 : rain & ground ----
    val rainMm: String = "",
    val groundCondition: String = "",   // dropdown: Wet/Soft/Dry/Cracked/Flooded/Snow covered

    // ---- Section 5 : evaporation & water temp ----
    val evaporationMm: String = "",
    val waterTempC: String = "",

    // ---- Section 6 : Remarks & Dynamic Custom Fields ----
    val remarks: String = "",
    val customFieldsJson: String = ""
)
````

### `app/src/main/java/com/synoptic/logbook/ObservationDao.kt`

````kotlin
package com.synoptic.logbook

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ObservationDao {

    /** Inserts or overwrites; returns the rowId of the saved record. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(observation: WeatherObservationEntity): Long

    /** Duplicate-guard lookup: exactly one record per date (ddMMyyyy) + UTC hour. */
    @Query("SELECT * FROM observations WHERE dateUtc = :dateUtc AND synopticHourUtc = :hour LIMIT 1")
    suspend fun findByDateAndHour(dateUtc: String, hour: String): WeatherObservationEntity?

    /** Deletes a single observation by its primary key. */
    @Query("DELETE FROM observations WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Chronological observation ordering (newest first). */
    @Query("""
        SELECT * FROM observations 
        ORDER BY (substr(dateUtc, 5, 4) || substr(dateUtc, 3, 2) || substr(dateUtc, 1, 2) || synopticHourUtc) DESC, id DESC
    """)
    fun observeAll(): Flow<List<WeatherObservationEntity>>
}
````

### `app/src/main/java/com/synoptic/logbook/ValidationLimits.kt`

````kotlin
package com.synoptic.logbook

import android.content.Context
import android.content.SharedPreferences

data class ValidationLimits(
    val enabled: Boolean = true,
    val dbMin: Double = -15.0,
    val dbMax: Double = 50.0,
    val wbMin: Double = -15.0,
    val wbMax: Double = 35.0,
    val slpMin: Double = 800.0,
    val slpMax: Double = 880.0,
    val rainMax: Double = 300.0
) {
    companion object {
        private const val PREF_NAME = "synoptic_validation_limits"
        private const val KEY_ENABLED = "limits_enabled"
        private const val KEY_DB_MIN = "db_min"
        private const val KEY_DB_MAX = "db_max"
        private const val KEY_WB_MIN = "wb_min"
        private const val KEY_WB_MAX = "wb_max"
        private const val KEY_SLP_MIN = "slp_min"
        private const val KEY_SLP_MAX = "slp_max"
        private const val KEY_RAIN_MAX = "rain_max"

        val DEFAULT = ValidationLimits()

        fun load(context: Context): ValidationLimits {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            return ValidationLimits(
                enabled = prefs.getBoolean(KEY_ENABLED, true),
                dbMin = prefs.getFloat(KEY_DB_MIN, -15.0f).toDouble(),
                dbMax = prefs.getFloat(KEY_DB_MAX, 50.0f).toDouble(),
                wbMin = prefs.getFloat(KEY_WB_MIN, -15.0f).toDouble(),
                wbMax = prefs.getFloat(KEY_WB_MAX, 35.0f).toDouble(),
                slpMin = prefs.getFloat(KEY_SLP_MIN, 800.0f).toDouble(),
                slpMax = prefs.getFloat(KEY_SLP_MAX, 880.0f).toDouble(),
                rainMax = prefs.getFloat(KEY_RAIN_MAX, 300.0f).toDouble()
            )
        }

        fun save(context: Context, limits: ValidationLimits) {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_ENABLED, limits.enabled)
                .putFloat(KEY_DB_MIN, limits.dbMin.toFloat())
                .putFloat(KEY_DB_MAX, limits.dbMax.toFloat())
                .putFloat(KEY_WB_MIN, limits.wbMin.toFloat())
                .putFloat(KEY_WB_MAX, limits.wbMax.toFloat())
                .putFloat(KEY_SLP_MIN, limits.slpMin.toFloat())
                .putFloat(KEY_SLP_MAX, limits.slpMax.toFloat())
                .putFloat(KEY_RAIN_MAX, limits.rainMax.toFloat())
                .apply()
        }
    }
}
````

### `app/src/main/java/com/synoptic/logbook/MeteorologicalCalculator800.kt`

````kotlin
package com.synoptic.logbook

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Port of the 800 mb IMD Meteorological Engine from Aman6390/Dew-Point-Calculator-800mb.
 * Performs exact psychrometric table lookups and barometric reduction for MSLP.
 */
object MeteorologicalCalculator800 {

    private val dpTable = mutableMapOf<String, MutableMap<String, Double>>()
    private val rhTable = mutableMapOf<String, MutableMap<String, Double>>()
    private val dpHighTable = mutableMapOf<String, MutableMap<String, Double>>()
    private val rhHighTable = mutableMapOf<String, MutableMap<String, Double>>()
    private val vpTable = mutableMapOf<String, MutableMap<String, Double>>()

    data class BarRow(val lower: Double, val upper: Double, val values: Map<String, Double>)
    private val barRows = mutableListOf<BarRow>()
    private val corrections = mutableMapOf<String, MutableMap<String, Double>>()

    private var stdDbMin = -15.0
    private var stdDbMax = 40.0
    private var stdWbMin = -15.0
    private var stdWbMax = 20.0

    private var hiDbMin = 20.5
    private var hiDbMax = 44.5
    private var hiWbMin = 20.5
    private var hiWbMax = 30.0

    var isLoaded = false
        private set

    data class PsychroResult(
        val dewPoint: Double?,
        val rh: Double?,
        val vp: Double?,
        val error: String? = null
    )

    /**
     * Initializes and parses tables from Android assets.
     */
    @Synchronized
    fun loadTables(context: Context) {
        if (isLoaded) return
        loadTablesFromStreams { fileName ->
            context.assets.open("tables/$fileName")
        }
    }

    /**
     * Generic loader allowing unit test execution from arbitrary input streams.
     */
    @Synchronized
    fun loadTablesFromStreams(openStream: (String) -> InputStream) {
        dpTable.clear()
        rhTable.clear()
        dpHighTable.clear()
        rhHighTable.clear()
        vpTable.clear()
        barRows.clear()
        corrections.clear()

        // 1. Standard tables (header = 1, index_col = 0)
        val stdCols = loadStandard2DTable(openStream("dew_point_table.csv"), dpTable)
        loadStandard2DTable(openStream("rh_table.csv"), rhTable)

        // 2. High tables (header = 0, index_col = 0)
        val highCols = loadHigh2DTable(openStream("dew_point_high.csv"), dpHighTable)
        loadHigh2DTable(openStream("rh_high.csv"), rhHighTable)

        // 3. Vapor Pressure table
        loadVpTable(openStream("vp_table.csv"))

        // 4. Bar Reduction table
        loadBarReductionTable(openStream("bar_reduction_table.csv"))

        // 5. Correction table
        loadCorrectionTable(openStream("correction_table.csv"))

        // Dynamic boundaries matching Python df.index and df.columns
        if (dpTable.isNotEmpty()) {
            val dbKeys = dpTable.keys.mapNotNull { it.toDoubleOrNull() }
            if (dbKeys.isNotEmpty()) {
                stdDbMin = dbKeys.minOrNull() ?: -15.0
                stdDbMax = dbKeys.maxOrNull() ?: 40.0
            }
        }
        if (stdCols.isNotEmpty()) {
            stdWbMin = stdCols.minOrNull() ?: -15.0
            stdWbMax = stdCols.maxOrNull() ?: 20.0
        }

        if (dpHighTable.isNotEmpty()) {
            val dbKeys = dpHighTable.keys.mapNotNull { it.toDoubleOrNull() }
            if (dbKeys.isNotEmpty()) {
                hiDbMin = dbKeys.minOrNull() ?: 20.5
                hiDbMax = dbKeys.maxOrNull() ?: 44.5
            }
        }
        if (highCols.isNotEmpty()) {
            hiWbMin = highCols.minOrNull() ?: 20.5
            hiWbMax = highCols.maxOrNull() ?: 30.0
        }

        isLoaded = true
    }

    private fun formatAxis(raw: String): String? {
        val d = raw.trim().toDoubleOrNull() ?: return null
        return String.format(Locale.US, "%.1f", d)
    }

    private fun loadStandard2DTable(
        stream: InputStream,
        target: MutableMap<String, MutableMap<String, Double>>
    ): List<Double> {
        val reader = BufferedReader(InputStreamReader(stream))
        val lines = reader.readLines()
        if (lines.size < 2) return emptyList()

        // Line 0 is description ("Dry Bulb,wet bult,,,,...")
        // Line 1 contains column headers (wet bulb values)
        val headerParts = lines[1].split(",")
        val colKeys = mutableMapOf<Int, String>()
        val parsedCols = mutableListOf<Double>()
        for (i in 1 until headerParts.size) {
            val axis = formatAxis(headerParts[i])
            if (axis != null) {
                colKeys[i] = axis
                axis.toDoubleOrNull()?.let { parsedCols.add(it) }
            }
        }

        for (r in 2 until lines.size) {
            val parts = lines[r].split(",")
            val rowKey = formatAxis(parts[0]) ?: continue
            val rowMap = target.getOrPut(rowKey) { mutableMapOf() }
            for (c in 1 until parts.size) {
                val colKey = colKeys[c] ?: continue
                val cell = parts[c].trim()
                if (cell.isNotEmpty()) {
                    val value = cell.toDoubleOrNull()
                    if (value != null) {
                        rowMap[colKey] = value
                    }
                }
            }
        }
        return parsedCols
    }

    private fun loadHigh2DTable(
        stream: InputStream,
        target: MutableMap<String, MutableMap<String, Double>>
    ): List<Double> {
        val reader = BufferedReader(InputStreamReader(stream))
        val lines = reader.readLines()
        if (lines.isEmpty()) return emptyList()

        // Line 0 contains column headers (first item is "Dry Bulb")
        val headerParts = lines[0].split(",")
        val colKeys = mutableMapOf<Int, String>()
        val parsedCols = mutableListOf<Double>()
        for (i in 1 until headerParts.size) {
            val axis = formatAxis(headerParts[i])
            if (axis != null) {
                colKeys[i] = axis
                axis.toDoubleOrNull()?.let { parsedCols.add(it) }
            }
        }

        for (r in 1 until lines.size) {
            val parts = lines[r].split(",")
            val rowKey = formatAxis(parts[0]) ?: continue
            val rowMap = target.getOrPut(rowKey) { mutableMapOf() }
            for (c in 1 until parts.size) {
                val colKey = colKeys[c] ?: continue
                val cell = parts[c].trim()
                if (cell.isNotEmpty()) {
                    val value = cell.toDoubleOrNull()
                    if (value != null) {
                        rowMap[colKey] = value
                    }
                }
            }
        }
        return parsedCols
    }

    private fun loadVpTable(stream: InputStream) {
        val reader = BufferedReader(InputStreamReader(stream))
        val lines = reader.readLines()
        if (lines.isEmpty()) return

        // Columns are 0.0, 0.1, 0.2 ... 0.9
        val headerParts = lines[0].split(",")
        val colKeys = mutableMapOf<Int, String>()
        for (i in 1 until headerParts.size) {
            colKeys[i] = "0.${i - 1}"
        }

        for (r in 1 until lines.size) {
            val parts = lines[r].split(",")
            val rawKey = parts[0].trim()
            val rowKey = when {
                rawKey == "-0" -> "-0"
                rawKey == "0" -> "0"
                else -> {
                    val d = rawKey.toDoubleOrNull()
                    if (d != null && d % 1.0 == 0.0) d.toInt().toString() else rawKey
                }
            }
            val rowMap = vpTable.getOrPut(rowKey) { mutableMapOf() }
            for (c in 1 until parts.size) {
                val colKey = colKeys[c] ?: continue
                val cell = parts[c].trim()
                if (cell.isNotEmpty()) {
                    val value = cell.toDoubleOrNull()
                    if (value != null) {
                        rowMap[colKey] = value
                    }
                }
            }
        }
    }

    private fun loadBarReductionTable(stream: InputStream) {
        val reader = BufferedReader(InputStreamReader(stream))
        val lines = reader.readLines()
        if (lines.isEmpty()) return

        val headerParts = lines[0].split(",").map { it.trim() }
        for (r in 1 until lines.size) {
            val parts = lines[r].split(",").map { it.trim() }
            val rangeText = parts[0]
            val rangeSub = rangeText.split(" - ")
            if (rangeSub.size != 2) continue
            val lower = rangeSub[0].trim().toDoubleOrNull() ?: continue
            val upper = rangeSub[1].trim().toDoubleOrNull() ?: continue

            val valMap = mutableMapOf<String, Double>()
            for (c in 1 until parts.size) {
                val col = headerParts.getOrNull(c) ?: continue
                val v = parts[c].toDoubleOrNull() ?: continue
                valMap[col] = v
            }
            barRows.add(BarRow(lower, upper, valMap))
        }
    }

    private fun loadCorrectionTable(stream: InputStream) {
        val reader = BufferedReader(InputStreamReader(stream))
        val lines = reader.readLines()
        if (lines.isEmpty()) return

        val headerParts = lines[0].split(",").map { it.trim() }
        for (r in 1 until lines.size) {
            val parts = lines[r].split(",").map { it.trim() }
            val slpKey = parts[0].toDoubleOrNull() ?: continue
            val rowKey = String.format(Locale.US, "%.1f", slpKey)
            val valMap = corrections.getOrPut(rowKey) { mutableMapOf() }
            for (c in 1 until parts.size) {
                val col = headerParts.getOrNull(c) ?: continue
                val v = parts[c].toDoubleOrNull() ?: continue
                valMap[col] = v
            }
        }
    }

    /**
     * Rounds to the nearest 0.5 without banker's rounding.
     */
    fun roundToNearestHalf(value: Double): Double {
        return floor(value * 2.0 + 0.5) / 2.0
    }

    /**
     * Floors odd decimals to the nearest even 0.2 increment (e.g. 17.9 -> 17.8, 15.7 -> 15.6, -14.7 -> -14.6).
     */
    fun roundToNearestPointTwo(value: Double): Double {
        val valStr = String.format(Locale.US, "%.1f", value)
        val parts = valStr.split('.')
        val integerPart = parts[0]
        var dec = parts[1].toInt()
        if (dec % 2 != 0) {
            dec -= 1
        }
        return "$integerPart.$dec".toDouble()
    }

    /**
     * Preprocesses temperatures according to the 800 mb psychrometric rules.
     */
    fun preprocessTemperatures(actualDb: Double, actualWb: Double): Triple<Double, Double, String> {
        return if (actualWb <= 20.2) {
            var lookupWb = roundToNearestPointTwo(actualWb)
            val lookupDb = roundToNearestPointTwo(actualDb)
            if (lookupWb == 20.2) {
                lookupWb = 20.0
            }
            Triple(lookupDb, lookupWb, "standard")
        } else {
            val lookupWb = roundToNearestHalf(actualWb)
            val lookupDb = roundToNearestHalf(actualDb)
            Triple(lookupDb, lookupWb, "high")
        }
    }

    /**
     * Calculates Dew Point, Relative Humidity %, and Vapour Pressure.
     */
    fun calculatePsychrometrics(actualDb: Double, actualWb: Double): PsychroResult {
        if (actualWb > actualDb) {
            return PsychroResult(null, null, null, "Wet bulb more than dry bulb!")
        }

        val (lookupDb, lookupWb, tableType) = preprocessTemperatures(actualDb, actualWb)

        if (tableType == "standard") {
            if (lookupDb < stdDbMin || lookupDb > stdDbMax || lookupWb < stdWbMin || lookupWb > stdWbMax) {
                return PsychroResult(null, null, null, "Temperature out of range!")
            }
        } else {
            if (lookupDb < hiDbMin || lookupDb > hiDbMax || lookupWb < hiWbMin || lookupWb > hiWbMax) {
                return PsychroResult(null, null, null, "Temperature out of range!")
            }
        }

        val targetDpTable = if (tableType == "standard") dpTable else dpHighTable
        val targetRhTable = if (tableType == "standard") rhTable else rhHighTable

        val rowKey = String.format(Locale.US, "%.1f", lookupDb)
        val colKey = String.format(Locale.US, "%.1f", lookupWb)

        val dp = targetDpTable[rowKey]?.get(colKey)
        val rh = targetRhTable[rowKey]?.get(colKey)

        if (dp == null || rh == null) {
            return PsychroResult(null, null, null, "Temperature out of range!")
        }

        val vp = getVpExact(dp)
        return PsychroResult(dp, rh, vp, null)
    }

    /**
     * Vapor Pressure calculation strictly using string manipulation lookup.
     */
    fun getVpExact(dewPoint: Double): Double? {
        if (dewPoint < -60.0 || dewPoint > 50.9) return null

        val dpStr = String.format(Locale.US, "%.1f", dewPoint)
        val parts = dpStr.split(".")
        var rowStr = parts[0]
        val colStr = "0.${parts[1]}"

        if (dewPoint < 0.0 && rowStr == "0") {
            rowStr = "-0"
        }

        val row = vpTable[rowStr] ?: vpTable[rowStr.toIntOrNull()?.toString()]
        return row?.get(colStr)
    }

    /**
     * MSLP calculation strictly matching IMD 800mb bar reduction & correction tables.
     */
    fun calculateMslp(originalDb: Double, originalSlp: Double): Double? {
        val row = barRows.firstOrNull { originalDb >= it.lower && originalDb <= it.upper } ?: return null

        val nearestEvenSlp = floor(originalSlp / 2.0) * 2.0
        val col = nearestEvenSlp.toInt().toString()

        val baseMslp = row.values[col] ?: return null
        val nextCol = (nearestEvenSlp.toInt() + 2).toString()
        val nextMslp = row.values[nextCol] ?: return null

        val mslpDiff = (nextMslp - baseMslp).roundToInt()
        val pressureDiff = ((originalSlp - nearestEvenSlp) * 10.0).roundToInt() / 10.0

        if (pressureDiff == 0.0) {
            return baseMslp
        }

        val pressureDiffKey = String.format(Locale.US, "%.1f", pressureDiff)
        val diffCol = mslpDiff.toString()

        val correction = corrections[pressureDiffKey]?.get(diffCol) ?: return null
        return baseMslp + correction
    }
}
````

### `app/src/main/java/com/synoptic/logbook/UpdateManager.kt`

````kotlin
package com.synoptic.logbook

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class UpdateInfo(
    val version: String,
    val releaseTitle: String,
    val changelog: String,
    val apkUrl: String,
    val apkFileName: String
)

object UpdateManager {

    private const val GITHUB_REPO_OWNER = "Aman6390"
    private const val GITHUB_REPO_NAME = "synoptic-logbook"
    private const val GITHUB_API_URL =
        "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"

    /**
     * Checks the GitHub Releases API for the latest release.
     * Returns [UpdateInfo] if a newer version is available, or null if up to date / on error.
     */
    suspend fun checkLatestRelease(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "SynopticPad-App")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)

            val tagName = json.optString("tag_name", "").trim()
            val releaseTitle = json.optString("name", tagName)
            val changelog = json.optString("body", "Bug fixes and improvements.")

            if (!isNewerVersion(remoteTag = tagName, currentVersion = currentVersion)) {
                return@withContext null
            }

            // Find the APK file among release assets
            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apkUrl: String? = null
            var apkName: String? = null

            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    apkName = name
                    break
                }
            }

            if (apkUrl.isNullOrBlank() || apkName.isNullOrBlank()) {
                return@withContext null
            }

            UpdateInfo(
                version = tagName,
                releaseTitle = releaseTitle,
                changelog = changelog,
                apkUrl = apkUrl,
                apkFileName = apkName
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Compares remote semantic version against current local version.
     * Handles formats like "v1.2.0", "1.2", "v1.0".
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        if (remoteTag.isBlank() || currentVersion.isBlank()) return false
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersion.trim().removePrefix("v").removePrefix("V")

        val remoteParts = cleanRemote.split(".").mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }
        val currentParts = cleanCurrent.split(".").mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    /**
     * Downloads the APK file to the app's cache directory, calling [onProgress] (0.0 to 1.0).
     * Returns the downloaded [File] upon completion.
     */
    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        fileName: String,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val updatesDir = File(context.cacheDir, "updates")
            if (!updatesDir.exists()) updatesDir.mkdirs()

            val apkFile = File(updatesDir, fileName)

            val url = URL(apkUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SynopticPad-App")
            }

            // GitHub releases redirect from github.com to github-production-release-asset-*.s3.amazonaws.com
            val responseCode = connection.responseCode
            val finalConnection = if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                responseCode == 307 || responseCode == 308
            ) {
                val redirectUrl = connection.getHeaderField("Location")
                connection.disconnect()
                (URL(redirectUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "SynopticPad-App")
                }
            } else {
                connection
            }

            val totalBytes = finalConnection.contentLengthLong
            finalConnection.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var bytesRead: Int
                    var totalRead = 0L

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        if (totalBytes > 0) {
                            val progress = (totalRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            onProgress(progress)
                        }
                    }
                    output.flush()
                }
            }
            apkFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Prompts the Android OS package installer to install the downloaded APK.
     */
    fun installApk(context: Context, apkFile: File) {
        if (!apkFile.exists()) return

        // On Android 8.0+ check if unknown sources permission is granted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permissionIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
````

### `app/src/main/java/com/synoptic/logbook/ObservationViewModel.kt`

````kotlin
package com.synoptic.logbook

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.runtime.MutableState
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
import kotlin.math.roundToInt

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

    val hasAttachedNotes: Boolean
        get() = remarks.value.isNotBlank() || customFieldValues.values.any { it.isNotBlank() }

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
        val fields = listOf(
            dryBulb, wetBulb, dewPoint, rh, vapourPressure,
            windSpeed, windDirection, totalCloud, visibility,
            lowCloudType, mediumCloudType, highCloudType,
            lowCloudAmount, mediumCloudAmount, highCloudAmount,
            slp, pastSlp, mslp, maxTemp, maxTempAfterSet,
            minTemp, minTempAfterSet, rain, ground, evaporation, waterTemp
        )
        return fields.any { it.value.isNotBlank() } || remarks.value.isNotBlank() || customFieldValues.values.any { it.isNotBlank() }
    }

    fun currentSignature(date: String = selectedDate, hour: String = selectedHour): String {
        val fields = listOf(
            dryBulb, wetBulb, dewPoint, rh, vapourPressure,
            windSpeed, windDirection, totalCloud, visibility,
            lowCloudType, mediumCloudType, highCloudType,
            lowCloudAmount, mediumCloudAmount, highCloudAmount,
            slp, pastSlp, mslp, maxTemp, maxTempAfterSet,
            minTemp, minTempAfterSet, rain, ground, evaporation, waterTemp
        )
        val cfPairs = customFieldValues.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" }
        return fields.joinToString("\u0000") { it.value } + "\u0000" + hour + "\u0000" + date + "\u0000" + remarks.value + "\u0000" + cfPairs
    }

    // Main synoptic hours: the only slots where max/min temps and
    // evaporation/water readings are taken (Sections 3 & 5).
    val isMainSynoptic: Boolean get() = selectedHour == "0300" || selectedHour == "1200"

    /** The ONLY auto box: slp - pastSlp. */
    val pressureChange: String get() = formatDifference(slp.value, pastSlp.value)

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
        val id = "cf_" + System.currentTimeMillis() + "_" + trimmedLabel.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]"), "_")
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

    private var isLoadingRecord = false

    // Physical Sanity Checks
    // 1. Wet Bulb <= Dry Bulb
    val isWbExceedsDb: Boolean
        get() {
            val db = dryBulb.value.trim().toDoubleOrNull() ?: return false
            val wb = wetBulb.value.trim().toDoubleOrNull() ?: return false
            return wb > db
        }

    // 2. Max Temp >= Dry Bulb
    val isMaxLessThanDb: Boolean
        get() {
            val max = maxTemp.value.trim().toDoubleOrNull() ?: return false
            val db = dryBulb.value.trim().toDoubleOrNull() ?: return false
            return max < db
        }

    // 3. Max Temp > Min Temp
    val isMaxLessOrEqualToMin: Boolean
        get() {
            val max = maxTemp.value.trim().toDoubleOrNull() ?: return false
            val min = minTemp.value.trim().toDoubleOrNull() ?: return false
            return max <= min
        }

    // Field error indicators (subtle red outline, no layout changes)
    val dryBulbError: Boolean
        get() {
            val v = dryBulb.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            if (lim.enabled && (v < lim.dbMin || v > lim.dbMax)) return true
            if (isWbExceedsDb) return true
            if (isMaxLessThanDb) return true
            return false
        }

    val wetBulbError: Boolean
        get() {
            val v = wetBulb.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            if (lim.enabled && (v < lim.wbMin || v > lim.wbMax)) return true
            if (isWbExceedsDb) return true
            return false
        }

    val maxTempError: Boolean
        get() {
            val v = maxTemp.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            if (lim.enabled && (v < lim.dbMin || v > lim.dbMax)) return true
            if (isMaxLessThanDb) return true
            if (isMaxLessOrEqualToMin) return true
            return false
        }

    val minTempError: Boolean
        get() {
            val v = minTemp.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            if (lim.enabled && (v < lim.dbMin || v > lim.dbMax)) return true
            if (isMaxLessOrEqualToMin) return true
            return false
        }

    val maxTempSetError: Boolean
        get() {
            val v = maxTempAfterSet.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            return lim.enabled && (v < lim.dbMin || v > lim.dbMax)
        }

    val minTempSetError: Boolean
        get() {
            val v = minTempAfterSet.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            return lim.enabled && (v < lim.dbMin || v > lim.dbMax)
        }

    val slpError: Boolean
        get() {
            val v = slp.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            return lim.enabled && (v < lim.slpMin || v > lim.slpMax)
        }

    val pastSlpError: Boolean
        get() {
            val v = pastSlp.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            return lim.enabled && (v < lim.slpMin || v > lim.slpMax)
        }

    val rainError: Boolean
        get() {
            val v = rain.value.trim().toDoubleOrNull() ?: return false
            val lim = validationLimits.value
            return lim.enabled && v > lim.rainMax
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

            val header = "ID,Date_UTC,Hour_UTC,DryBulb_C,WetBulb_C,DewPoint_C,RH_Pct,VapourPressure,WindSpeed_kt,WindDir,TotalCloud,Visibility,LowCloudType,MedCloudType,HighCloudType,LowCloudOkta,MedCloudOkta,HighCloudOkta,SLP_hPa,PastSLP_hPa,PressureDiff,MSLP_hPa,MaxTemp_C,MaxTempSet_C,MinTemp_C,MinTempSet_C,Rain_mm,GroundCondition,Evaporation_mm,WaterTemp_C,Remarks,CustomFields\n"
            val rows = list.joinToString("\n") { e ->
                listOf(
                    e.id, e.dateUtc, e.synopticHourUtc, e.dryBulbC, e.wetBulbC, e.dewPointC,
                    e.relativeHumidityPct, e.vapourPressure, e.windSpeedKt, "\"${e.windDirectionCode}\"",
                    e.totalCloudAmount, e.visibilityCode, e.lowCloudType, e.mediumCloudType,
                    e.highCloudType, e.lowCloudAmount, e.mediumCloudAmount, e.highCloudAmount,
                    e.slp, e.pastSlp, e.pressureChange, e.mslp, e.maxTempC, e.maxTempAfterSetC,
                    e.minTempC, e.minTempAfterSetC, e.rainMm, "\"${e.groundCondition}\"",
                    e.evaporationMm, e.waterTempC,
                    "\"${e.remarks.replace("\"", "\"\"")}\"",
                    "\"${e.customFieldsJson.replace("\"", "\"\"")}\""
                ).joinToString(",")
            }

            val file = File(context.cacheDir, "synoptic_logbook_export.csv")
            file.writeText(header + rows)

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
        }
    }

    val showDeleteConfirm = mutableStateOf(false)

    /**
     * Deletes the record currently attached to the sheet (or the one being viewed)
     * and resets the UI to a blank "NEW" sheet. Safe: guarded by a confirm dialog.
     */
    fun deleteCurrentRecord() {
        val id = editingId.value ?: return
        viewModelScope.launch {
            dao.deleteById(id)
            showDeleteConfirm.value = false
            viewIndex.value = null
            clearSheet()
            saveStatus.value = null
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
                UpdateManager.installApk(context, apkFile)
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
            snapshotFlow { dryBulb.value to wetBulb.value }
                .collectLatest { (dbStr, wbStr) ->
                    if (isLoadingRecord) return@collectLatest
                    val db = dbStr.trim().toDoubleOrNull()
                    val wb = wbStr.trim().toDoubleOrNull()
                    if (db != null && wb != null && wb <= db) {
                        if (MeteorologicalCalculator800.isLoaded) {
                            val res = MeteorologicalCalculator800.calculatePsychrometrics(db, wb)
                            if (res.dewPoint != null) {
                                dewPoint.value = String.format(Locale.US, "%.1f", res.dewPoint)
                            }
                            if (res.rh != null) {
                                rh.value = res.rh.roundToInt().toString()
                            }
                            if (res.vp != null) {
                                vapourPressure.value = String.format(Locale.US, "%.2f", res.vp)
                            }
                        }
                    }
                }
        }

        // Reactive 800mb Barometric Reduction (Dry Bulb + SLP -> MSLP)
        viewModelScope.launch {
            snapshotFlow { dryBulb.value to slp.value }
                .collectLatest { (dbStr, slpStr) ->
                    if (isLoadingRecord) return@collectLatest
                    val db = dbStr.trim().toDoubleOrNull()
                    val s = slpStr.trim().toDoubleOrNull()
                    if (db != null && s != null) {
                        if (MeteorologicalCalculator800.isLoaded) {
                            val mslpVal = MeteorologicalCalculator800.calculateMslp(db, s)
                            if (mslpVal != null) {
                                mslp.value = String.format(Locale.US, "%.1f", mslpVal)
                            }
                        }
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
            if (existing != null) {
                loadRecord(existing, preserveAuto = true)
            }
        }

        // Clock ticker: while the hour is AUTO, keep nowMillis fresh and
        // smoothly transition synoptic slots if the 90-minute window rolls over.
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                if (manualHour.value == null) {
                    nowMillis.value = System.currentTimeMillis()
                    if (viewIndex.value == null) {
                        val newHour = autoHour
                        val newDate = observationDateUtc(nowMillis.value)
                        if (newHour != activeSlotHour.value || newDate != activeSlotDate.value) {
                            switchToSlot(newDate, newHour)
                        }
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
                    if (hasAnyData() && currentSignature(selectedDate, selectedHour) != lastSavedSignature) {
                        persistCurrentSheet(selectedDate, selectedHour)
                    }
                }
        }
    }

    /**
     * Called on Android lifecycle ON_RESUME: immediately syncs the live clock
     * and transitions synoptic windows if time crossed into a new slot while minimized.
     */
    fun onResume() {
        nowMillis.value = System.currentTimeMillis()
        if (isAuto && viewIndex.value == null) {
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
            val curDate = selectedDate
            val curHour = selectedHour
            if (hasAnyData() && currentSignature(curDate, curHour) != lastSavedSignature) {
                persistCurrentSheet(curDate, curHour)
            }
        }
    }

    /**
     * Transitions between synoptic observation slots.
     * Guarantees zero data loss and zero data bleed:
     * 1. Safely flushes and saves any unsaved data from the current sheet to its own slot.
     * 2. Sets the new active slot (date and hour).
     * 3. Queries Room SQLite for that slot: loads existing record if present,
     *    or presents a clean, blank sheet if no record exists yet.
     */
    suspend fun switchToSlot(targetDate: String, targetHour: String) {
        // 1. Flush any pending unsaved changes on the current sheet to its own slot
        val oldDate = activeSlotDate.value
        val oldHour = activeSlotHour.value
        if (hasAnyData() && currentSignature(oldDate, oldHour) != lastSavedSignature) {
            persistCurrentSheet(oldDate, oldHour)
        }

        // 2. Switch active slot
        activeSlotDate.value = targetDate
        activeSlotHour.value = targetHour

        // 3. Look up existing record for target slot
        val existing = dao.findByDateAndHour(targetDate, targetHour)
        if (existing != null) {
            viewIndex.value = records.value.indexOfFirst { it.id == existing.id }.takeIf { it >= 0 }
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

    /** Clears all input field values without altering session slot metadata. */
    fun clearFieldsOnly() {
        isLoadingRecord = true
        listOf(
            dryBulb, wetBulb, dewPoint, rh, vapourPressure,
            windSpeed, windDirection, totalCloud, visibility,
            lowCloudType, mediumCloudType, highCloudType,
            lowCloudAmount, mediumCloudAmount, highCloudAmount,
            slp, pastSlp, mslp,
            maxTemp, maxTempAfterSet, minTemp, minTempAfterSet,
            rain, ground, evaporation, waterTemp
        ).forEach { it.value = "" }
        remarks.value = ""
        customFieldValues.clear()
        isLoadingRecord = false
    }

    // ---------- Record navigation ----------
    fun loadRecord(e: WeatherObservationEntity, preserveAuto: Boolean = false) {
        isLoadingRecord = true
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
        isLoadingRecord = false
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
            val targetHour = hour ?: synopticHourFor(System.currentTimeMillis())
            val targetDate = if (hour == null) observationDateUtc(System.currentTimeMillis()) else selectedDate
            manualHour.value = hour
            if (hour == null) {
                manualDate.value = null
                nowMillis.value = System.currentTimeMillis()
            }
            switchToSlot(targetDate, targetHour)
        }
    }

    fun setManualDate(dateUtc: String?) {
        viewModelScope.launch {
            val targetDate = dateUtc ?: observationDateUtc(System.currentTimeMillis())
            manualDate.value = dateUtc
            switchToSlot(targetDate, selectedHour)
        }
    }

    fun goOlder() {
        val next = (viewIndex.value ?: -1) + 1
        val rec = records.value.getOrNull(next) ?: return
        viewModelScope.launch {
            val curDate = selectedDate
            val curHour = selectedHour
            if (hasAnyData() && currentSignature(curDate, curHour) != lastSavedSignature) {
                persistCurrentSheet(curDate, curHour)
            }
            viewIndex.value = next
            loadRecord(rec, preserveAuto = false)
        }
    }

    fun goNewer() {
        val cur = viewIndex.value ?: return
        viewModelScope.launch {
            val curDate = selectedDate
            val curHour = selectedHour
            if (hasAnyData() && currentSignature(curDate, curHour) != lastSavedSignature) {
                persistCurrentSheet(curDate, curHour)
            }
            if (cur == 0) {
                viewIndex.value = null
                manualHour.value = null
                manualDate.value = null
                val liveHour = synopticHourFor(System.currentTimeMillis())
                val liveDate = observationDateUtc(System.currentTimeMillis())
                switchToSlot(liveDate, liveHour)
            } else {
                val rec = records.value.getOrNull(cur - 1) ?: return@launch
                viewIndex.value = cur - 1
                loadRecord(rec, preserveAuto = false)
            }
        }
    }

    // ---------- Persistence (Thread-safe via saveMutex) ----------
    suspend fun persistCurrentSheet(targetDate: String, targetHour: String) {
        saveMutex.withLock {
            if (!hasAnyData()) return
            saving.value = true
            saveStatus.value = "Saving…"
            try {
                val existing = dao.findByDateAndHour(targetDate, targetHour)
                val targetId = existing?.id ?: editingId.value.takeIf { editingDate.value == targetDate } ?: 0L

                // Hidden-temps guard: sections 3 & 5 only apply at 0300/1200 UTC.
                val isMain = targetHour == "0300" || targetHour == "1200"
                val maxTempV = if (isMain) maxTemp.value else ""
                val maxTempAfterSetV = if (isMain) maxTempAfterSet.value else ""
                val minTempV = if (isMain) minTemp.value else ""
                val minTempAfterSetV = if (isMain) minTempAfterSet.value else ""
                val evaporationV = if (isMain) evaporation.value else ""
                val waterTempV = if (isMain) waterTemp.value else ""

                val savedId = dao.insert(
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
    }

    fun doSave() {
        viewModelScope.launch {
            persistCurrentSheet(selectedDate, selectedHour)
        }
    }
}
````

### `app/src/main/java/com/synoptic/logbook/MainActivity.kt`

````kotlin
package com.synoptic.logbook

import android.app.Activity
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Google Glass HUD & Apple Design System Palette
// ---------------------------------------------------------------------------
val GlassPitchBlack = Color(0xFF000000)
val GlassHudSurface = Color(0xFF0E141D)
val GlassHudSurfaceVariant = Color(0xFF151F2C)
val GlassHudBorder = Color(0xFF1D2E42)
val GlassHudCyan = Color(0xFF00E5FF)
val GlassHudCyanContainer = Color(0xFF003846)
val GlassHudCyanOnContainer = Color(0xFF80F2FF)
val GlassHudTextPrimary = Color(0xFFFFFFFF)
val GlassHudTextSecondary = Color(0xFF8E9BAE)
val GlassHudGreen = Color(0xFF00E676)
val GlassHudAmber = Color(0xFFFFAB00)
val GlassHudNeonRed = Color(0xFFFF3D71)

val AppleSnowBackground = Color(0xFFF2F4F8)
val AppleSnowSurface = Color(0xFFFFFFFF)
val AppleSnowSurfaceVariant = Color(0xFFE8EDF4)
val AppleSnowBorder = Color(0xFFD5DCE6)
val AppleSnowTextPrimary = Color(0xFF141923)
val AppleSnowTextSecondary = Color(0xFF657084)
val AppleSystemBlue = Color(0xFF007AFF)

val SoftDarkBackground = Color(0xFF151820)
val SoftDarkSurface = Color(0xFF1D222C)
val SoftDarkSurfaceVariant = Color(0xFF252B37)
val SoftDarkBorder = Color(0xFF2C3342)
val SoftDarkInputBorder = Color(0xFF323A4A)
val SoftDarkPrimary = Color(0xFF6CA8FF)
val SoftDarkOnPrimary = Color(0xFF0C1524)
val SoftDarkPrimaryContainer = Color(0xFF24344D)
val SoftDarkOnPrimaryContainer = Color(0xFFBFD9FF)
val SoftDarkTextPrimary = Color(0xFFE6EAF2)
val SoftDarkTextSecondary = Color(0xFF909CB0)
val SoftDarkGreen = Color(0xFF5CE0A0)
val SoftDarkAmber = Color(0xFFF0B865)
val SoftDarkError = Color(0xFFF07A8E)

val IconLockOpen: ImageVector by lazy {
    ImageVector.Builder(
        name = "LockOpen",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(12f, 17f)
        curveTo(10.9f, 17f, 10f, 16.1f, 10f, 15f)
        reflectiveCurveTo(10.9f, 13f, 12f, 13f)
        reflectiveCurveTo(14f, 13.9f, 14f, 15f)
        reflectiveCurveTo(13.1f, 17f, 12f, 17f)
        close()
        moveTo(18f, 8f)
        horizontalLineToRelative(-1f)
        verticalLineTo(6f)
        curveTo(17f, 3.24f, 14.76f, 1f, 12f, 1f)
        curveTo(9.56f, 1f, 7.55f, 2.76f, 7.09f, 5.06f)
        lineToRelative(1.96f, 0.44f)
        curveTo(9.3f, 3.94f, 10.53f, 3f, 12f, 3f)
        curveTo(13.66f, 3f, 15f, 4.34f, 15f, 6f)
        verticalLineToRelative(2f)
        horizontalLineTo(6f)
        curveTo(4.9f, 8f, 4f, 8.9f, 4f, 10f)
        verticalLineToRelative(10f)
        curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
        horizontalLineToRelative(12f)
        curveTo(17.1f, 22f, 18f, 21.1f, 18f, 20f)
        verticalLineTo(10f)
        curveTo(18f, 8.9f, 17.1f, 8f, 16f, 8f)
        close()
    }.build()
}

val IconEditNote: ImageVector by lazy {
    ImageVector.Builder(
        name = "EditNote",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(3f, 10f)
        horizontalLineToRelative(11f)
        verticalLineToRelative(2f)
        horizontalLineTo(3f)
        close()
        moveTo(3f, 6f)
        horizontalLineToRelative(11f)
        verticalLineToRelative(2f)
        horizontalLineTo(3f)
        close()
        moveTo(3f, 14f)
        horizontalLineToRelative(7f)
        verticalLineToRelative(2f)
        horizontalLineTo(3f)
        close()
        moveTo(20.71f, 14.04f)
        curveTo(21.1f, 13.65f, 21.1f, 13.02f, 20.71f, 12.63f)
        lineToRelative(-1.34f, -1.34f)
        curveTo(18.97f, 10.9f, 18.34f, 10.9f, 17.95f, 11.29f)
        lineToRelative(-1.14f, 1.14f)
        lineToRelative(2.76f, 2.76f)
        lineToRelative(1.14f, -1.15f)
        close()
        moveTo(12f, 19.88f)
        verticalLineTo(22f)
        horizontalLineToRelative(2.12f)
        lineToRelative(6.12f, -6.12f)
        lineToRelative(-2.12f, -2.12f)
        lineTo(12f, 19.88f)
        close()
    }.build()
}

val IconFlashlight: ImageVector by lazy {
    ImageVector.Builder(
        name = "Flashlight",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(6f, 2f)
        horizontalLineToRelative(12f)
        verticalLineToRelative(3f)
        horizontalLineTo(6f)
        close()
        moveTo(6f, 7f)
        horizontalLineToRelative(12f)
        verticalLineToRelative(1f)
        lineToRelative(-2f, 3f)
        verticalLineToRelative(11f)
        horizontalLineTo(8f)
        verticalLineTo(11f)
        lineTo(6f, 8f)
        close()
        moveTo(12f, 13.5f)
        curveToRelative(-0.83f, 0f, -1.5f, 0.67f, -1.5f, 1.5f)
        reflectiveCurveToRelative(0.67f, 1.5f, 1.5f, 1.5f)
        reflectiveCurveToRelative(1.5f, -0.67f, 1.5f, -1.5f)
        reflectiveCurveToRelative(-0.67f, -1.5f, -1.5f, -1.5f)
        close()
    }.build()
}

private val GlassDarkColorScheme = darkColorScheme(
    primary = GlassHudCyan,
    onPrimary = Color.Black,
    primaryContainer = GlassHudCyanContainer,
    onPrimaryContainer = GlassHudCyanOnContainer,
    background = GlassPitchBlack,
    onBackground = GlassHudTextPrimary,
    surface = GlassHudSurface,
    onSurface = GlassHudTextPrimary,
    surfaceVariant = GlassHudSurfaceVariant,
    onSurfaceVariant = GlassHudTextSecondary,
    outline = Color(0xFF00E5FF).copy(alpha = 0.28f),
    error = GlassHudNeonRed,
    onError = Color.Black
)

private val AppleLightColorScheme = lightColorScheme(
    primary = AppleSystemBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1EFFF),
    onPrimaryContainer = Color(0xFF004EA3),
    background = AppleSnowBackground,
    onBackground = AppleSnowTextPrimary,
    surface = AppleSnowSurface,
    onSurface = AppleSnowTextPrimary,
    surfaceVariant = AppleSnowSurfaceVariant,
    onSurfaceVariant = AppleSnowTextSecondary,
    outline = AppleSnowBorder,
    error = GlassHudNeonRed,
    onError = Color.White
)

private val SoftDarkColorScheme = darkColorScheme(
    primary = SoftDarkPrimary,
    onPrimary = SoftDarkOnPrimary,
    primaryContainer = SoftDarkPrimaryContainer,
    onPrimaryContainer = SoftDarkOnPrimaryContainer,
    background = SoftDarkBackground,
    onBackground = SoftDarkTextPrimary,
    surface = SoftDarkSurface,
    onSurface = SoftDarkTextPrimary,
    surfaceVariant = SoftDarkSurfaceVariant,
    onSurfaceVariant = SoftDarkTextSecondary,
    outline = SoftDarkBorder,
    error = SoftDarkError,
    onError = Color(0xFF1F0C11)
)

private fun isSoftDarkTheme(colors: androidx.compose.material3.ColorScheme): Boolean =
    colors.background == SoftDarkBackground

private fun themeGreen(colors: androidx.compose.material3.ColorScheme): Color =
    if (isSoftDarkTheme(colors)) SoftDarkGreen else GlassHudGreen

private fun themeAmber(colors: androidx.compose.material3.ColorScheme): Color =
    if (isSoftDarkTheme(colors)) SoftDarkAmber else GlassHudAmber

// ---------------------------------------------------------------------------
// Focus chain (FKey & FOCUS_CHAIN live in ObservationViewModel.kt)
val LocalIsScreenLocked = compositionLocalOf { false }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: ObservationViewModel = viewModel()
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val activity = LocalContext.current as? Activity

            // Keep screen on while one-tap screen lock is active
            DisposableEffect(vm.isScreenLocked.value) {
                if (vm.isScreenLocked.value) {
                    activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Lifecycle sync: on resume, check if synoptic window rolled over; on pause, flush unsaved edits
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> vm.onResume()
                        Lifecycle.Event.ON_PAUSE -> vm.flushSave()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            // System back press / gesture navigation handlers
            BackHandler(enabled = vm.showSideNotepad.value) {
                vm.showSideNotepad.value = false
            }
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
            BackHandler(enabled = vm.currentScreen.value == AppScreen.HISTORY) {
                vm.openForm()
            }

            // Light, Soft Dark & Google Glass HUD Theme from Settings
            MaterialTheme(
                colorScheme = when (vm.themeMode.value) {
                    AppThemeMode.LIGHT -> AppleLightColorScheme
                    AppThemeMode.SOFT_DARK -> SoftDarkColorScheme
                    AppThemeMode.GLASS_HUD -> GlassDarkColorScheme
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = MaterialTheme.colorScheme.surface,
                                drawerContentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                // Inset Drawer header
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                                    Text(
                                        "Synoptic Pad",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.5).sp
                                        )
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "Surface Meteorological Logbook",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.2.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                // History navigation target
                                NavigationDrawerItem(
                                    label = { Text("History") },
                                    icon = { Icon(Icons.Filled.List, contentDescription = null) },
                                    selected = vm.currentScreen.value == AppScreen.HISTORY,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        vm.openHistory()
                                    }
                                )

                                // Settings modal trigger (themes, Glass HUD, limits, cursor flow, picker options, updates)
                                NavigationDrawerItem(
                                    label = {
                                        Column {
                                            Text("Settings")
                                            Text(
                                                "${vm.themeMode.value.label} · v${vm.currentAppVersion}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                                    selected = vm.showSettingsDialog.value,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        vm.showSettingsDialog.value = true
                                    }
                                )
                            }
                        }
                    ) {
                        when (vm.currentScreen.value) {
                            AppScreen.FORM -> LogbookScreen(vm) {
                                scope.launch { drawerState.open() }
                            }
                            AppScreen.HISTORY -> HistoryScreen(vm) {
                                scope.launch { drawerState.open() }
                            }
                        }
                    }

                    // Settings Dialog (Themes, Glass HUD, Validation Limits, Cursor Flow, Edit Picker, Updates)
                    if (vm.showSettingsDialog.value) {
                        SettingsDialog(
                            vm = vm,
                            onDismiss = { vm.showSettingsDialog.value = false }
                        )
                    }

                    // Aggressive OTA Update Dialog
                    if (vm.showUpdateDialog.value && vm.updateInfo.value != null) {
                        val info = vm.updateInfo.value!!
                        val progress = vm.downloadProgress.value
                        val isDownloading = progress != null

                        AlertDialog(
                            onDismissRequest = {
                                if (!isDownloading) vm.showUpdateDialog.value = false
                            },
                            shape = RoundedCornerShape(20.dp),
                            title = {
                                Text(
                                    text = "Update Available!",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "A new version (${info.version}) is available.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (info.changelog.isNotBlank()) {
                                        Text(
                                            info.changelog,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isDownloading) {
                                        Spacer(Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = progress ?: 0f,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "Downloading: ${((progress ?: 0f) * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = { vm.startDownloadAndUpdate(context) },
                                    enabled = !isDownloading
                                ) {
                                    Text(
                                        "Update Now!",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { vm.showUpdateDialog.value = false },
                                    enabled = !isDownloading
                                ) {
                                    Text("Later")
                                }
                            }
                        )
                    }

                    // Validation & Limits Dialog
                    if (vm.showLimitsDialog.value) {
                        ValidationLimitsDialog(
                            limits = vm.validationLimits.value,
                            onSave = { newLimits ->
                                vm.updateLimits(newLimits)
                                vm.showLimitsDialog.value = false
                            },
                            onDismiss = { vm.showLimitsDialog.value = false }
                        )
                    }

                    // Add Custom Input Box Dialog
                    if (vm.showAddCustomFieldDialog.value) {
                        AddCustomFieldDialog(
                            onAdd = { label, type, unit ->
                                vm.addCustomFieldTemplate(label, type, unit)
                                vm.showAddCustomFieldDialog.value = false
                            },
                            onDismiss = { vm.showAddCustomFieldDialog.value = false }
                        )
                    }

                    // Per-Box Cursor Flow Dialog (Option B)
                    if (vm.showCursorFlowDialog.value) {
                        CursorFlowDialog(
                            overrides = vm.cursorNextOverrides.value,
                            onSetTarget = { from, target -> vm.setCursorNextTarget(from, target) },
                            onResetAll = { vm.resetAllCursorFlow() },
                            onDismiss = { vm.showCursorFlowDialog.value = false }
                        )
                    }

                    // Editable Picker & Note Tag Options Dialog
                    if (vm.showOptionsEditorDialog.value) {
                        OptionsEditorDialog(
                            selectedCategory = vm.editingOptionCategory.value,
                            onSelectCategory = { vm.editingOptionCategory.value = it },
                            items = vm.optionsStateFor(vm.editingOptionCategory.value).value,
                            onAdd = { text -> vm.addEditableOption(vm.editingOptionCategory.value, text) },
                            onRename = { idx, text -> vm.renameEditableOption(vm.editingOptionCategory.value, idx, text) },
                            onMove = { idx, delta -> vm.moveEditableOption(vm.editingOptionCategory.value, idx, delta) },
                            onRemove = { idx -> vm.removeEditableOption(vm.editingOptionCategory.value, idx) },
                            onReset = { vm.resetEditableOptions(vm.editingOptionCategory.value) },
                            onDismiss = { vm.showOptionsEditorDialog.value = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogbookScreen(vm: ObservationViewModel, onMenuClick: () -> Unit) {
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val context = LocalContext.current
    val cameraManager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val torchCameraId = remember(cameraManager) {
        try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }
    var isFlashlightOn by remember { mutableStateOf(false) }

    DisposableEffect(cameraManager, torchCameraId) {
        if (cameraManager == null || torchCameraId == null) {
            onDispose {}
        } else {
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) {
                        isFlashlightOn = enabled
                    }
                }

                override fun onTorchModeUnavailable(cameraId: String) {
                    if (cameraId == torchCameraId) {
                        isFlashlightOn = false
                    }
                }
            }
            cameraManager.registerTorchCallback(callback, null)
            onDispose {
                cameraManager.unregisterTorchCallback(callback)
            }
        }
    }

    // MVVM: all state + logic lives in ObservationViewModel; this composable
    // only observes it. Aliases keep the UI body readable.
    val showHourPicker = vm.showHourPicker
    val showWindPicker = vm.showWindPicker
    val showGroundPicker = vm.showGroundPicker
    val showLowOktaPicker = vm.showLowOktaPicker
    val showMedOktaPicker = vm.showMedOktaPicker
    val showHighOktaPicker = vm.showHighOktaPicker
    val showTotalOktaPicker = vm.showTotalOktaPicker

    val dryBulb = vm.dryBulb
    val wetBulb = vm.wetBulb
    val dewPoint = vm.dewPoint
    val rh = vm.rh
    val vapourPressure = vm.vapourPressure
    val windSpeed = vm.windSpeed
    val windDirection = vm.windDirection
    val totalCloud = vm.totalCloud
    val visibility = vm.visibility
    val lowCloudType = vm.lowCloudType
    val mediumCloudType = vm.mediumCloudType
    val highCloudType = vm.highCloudType
    val lowCloudAmount = vm.lowCloudAmount
    val mediumCloudAmount = vm.mediumCloudAmount
    val highCloudAmount = vm.highCloudAmount
    val slp = vm.slp
    val pastSlp = vm.pastSlp
    val mslp = vm.mslp
    val maxTemp = vm.maxTemp
    val maxTempAfterSet = vm.maxTempAfterSet
    val minTemp = vm.minTemp
    val minTempAfterSet = vm.minTempAfterSet
    val rain = vm.rain
    val ground = vm.ground
    val evaporation = vm.evaporation
    val waterTemp = vm.waterTemp

    val saveStatus = vm.saveStatus

    val records = vm.records.collectAsState().value
    val viewIndex = vm.viewIndex
    val editingId = vm.editingId

    val autoHour = vm.autoHour
    val isAuto = vm.isAuto
    val selectedHour = vm.selectedHour
    val isMainSynoptic = vm.isMainSynoptic
    val pressureChange = vm.pressureChange
    val posLabel = vm.posLabel
    val canGoOlder = vm.canGoOlder
    val canGoNewer = vm.canGoNewer

    // ---------- Focus chain (auto focus shifting) ----------
    val focusManager = LocalFocusManager.current
    val requesters = remember { FKey.values().associateWith { FocusRequester() } }
    val mainOnlyKeys = remember {
        setOf(FKey.MAX, FKey.MAX_SET, FKey.MIN, FKey.MIN_SET, FKey.EVAP, FKey.WATER)
    }
    val visibleChain = remember(isMainSynoptic) {
        FOCUS_CHAIN.filter { isMainSynoptic || it !in mainOnlyKeys }
    }

    val cursorOverrides = vm.cursorNextOverrides.value

    /** Move focus to the next chosen box (Option B override or default visible sequence); open pickers automatically. */
    fun advance(from: FKey) {
        val nextKey = resolveNextFocusTarget(from, visibleChain, cursorOverrides)
        if (nextKey == null) {
            focusManager.clearFocus() // End of chain or explicit Done: close the keyboard
        } else {
            requesters[nextKey]?.requestFocus()
            when (nextKey) {
                FKey.WIND_DIR -> showWindPicker.value = true
                FKey.GROUND -> showGroundPicker.value = true
                FKey.LOW_OKTA -> showLowOktaPicker.value = true
                FKey.MED_OKTA -> showMedOktaPicker.value = true
                FKey.HIGH_OKTA -> showHighOktaPicker.value = true
                FKey.TOTAL_CLOUD -> showTotalOktaPicker.value = true
                else -> Unit
            }
        }
    }

    /** Focus link for a cell: requester + onNext (null onNext => ImeAction.Done). */
    fun link(key: FKey): Pair<FocusRequester?, (() -> Unit)?> =
        if (resolveNextFocusTarget(key, visibleChain, cursorOverrides) == null) requesters[key] to null
        else requesters[key] to { advance(key) }

    var shortTapUnlockHintTrigger by remember { mutableStateOf(0) }
    var showShortTapUnlockHint by remember { mutableStateOf(false) }

    LaunchedEffect(shortTapUnlockHintTrigger, vm.isScreenLocked.value) {
        if (shortTapUnlockHintTrigger > 0 && vm.isScreenLocked.value) {
            showShortTapUnlockHint = true
            delay(1800L)
            showShortTapUnlockHint = false
        } else {
            showShortTapUnlockHint = false
        }
    }

    CompositionLocalProvider(LocalIsScreenLocked provides vm.isScreenLocked.value) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Top Action Bar: Left (Menu, Delete), Center (Synoptic Hour Capsule), Right (Mini Notepad, Lock Pill)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onMenuClick) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                            }
                            IconButton(
                                onClick = { vm.showDeleteConfirm.value = true },
                                enabled = editingId.value != null && !vm.isScreenLocked.value
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete this observation")
                            }
                        }
                    }
                    SynopticHourCapsule(
                        hourText = "$selectedHour UTC",
                        isAuto = isAuto,
                        onClick = { if (!vm.isScreenLocked.value) showHourPicker.value = true }
                    )
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Mini Notepad Button with active Cyan dot indicator
                            Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = { vm.showSideNotepad.value = true },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        IconEditNote,
                                        contentDescription = "Open Mini Notepad",
                                        tint = if (vm.showSideNotepad.value) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (vm.hasAttachedNotes) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 4.dp, end = 4.dp)
                                            .size(6.dp)
                                            .background(MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50))
                                    )
                                }
                            }
                            // Screen Lock Pill: 1-Tap to Lock, 2-Second Hold to Unlock
                            ScreenLockPillButton(
                                isLocked = vm.isScreenLocked.value,
                                isGlassDark = isGlassDark,
                                onLock = {
                                    focusManager.clearFocus()
                                    vm.lockScreen()
                                },
                                onUnlock = { vm.unlockScreen() },
                                onShortTapWhileLocked = { shortTapUnlockHintTrigger++ }
                            )
                        }
                    }
                }

                // Sub-Header Row: Left (Record Navigation Pill + Flashlight), Right (Auto-save status)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                isGlassDark -> Color.White.copy(alpha = 0.05f)
                                isSoftDark -> SoftDarkSurfaceVariant.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isGlassDark -> Color.White.copy(alpha = 0.12f)
                                    isSoftDark -> SoftDarkBorder
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                }
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                            ) {
                                IconButton(
                                    onClick = { vm.goOlder() },
                                    enabled = canGoOlder && !vm.isScreenLocked.value,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowLeft,
                                        contentDescription = "Older entry",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = posLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { vm.goNewer() },
                                    enabled = canGoNewer && !vm.isScreenLocked.value,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowRight,
                                        contentDescription = "Newer entry",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Flashlight toggle button right next to NEW capsule (locked when screen is locked)
                        val canToggleFlash = torchCameraId != null && !vm.isScreenLocked.value
                        val flashAmber = themeAmber(MaterialTheme.colorScheme)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                isFlashlightOn -> flashAmber.copy(alpha = 0.22f)
                                isGlassDark -> Color.White.copy(alpha = 0.05f)
                                isSoftDark -> SoftDarkSurfaceVariant.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isFlashlightOn -> flashAmber.copy(alpha = 0.75f)
                                    isGlassDark -> Color.White.copy(alpha = 0.12f)
                                    isSoftDark -> SoftDarkBorder
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                }
                            )
                        ) {
                            IconButton(
                                onClick = {
                                    val camId = torchCameraId ?: return@IconButton
                                    val next = !isFlashlightOn
                                    try {
                                        cameraManager?.setTorchMode(camId, next)
                                        isFlashlightOn = next
                                    } catch (_: Exception) {
                                        // Ignore if torch unavailable or restricted
                                    }
                                },
                                enabled = canToggleFlash,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = IconFlashlight,
                                    contentDescription = if (isFlashlightOn) "Turn off flashlight" else "Turn on flashlight",
                                    tint = when {
                                        !canToggleFlash -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        isFlashlightOn -> flashAmber
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = saveStatus.value ?: "Auto-saves as you type",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Locked Banner Indicator
                if (vm.isScreenLocked.value) {
                    val bannerScale by animateFloatAsState(
                        targetValue = if (showShortTapUnlockHint) 1.02f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "lockBannerPulse"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = bannerScale
                                scaleY = bannerScale
                            },
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (showShortTapUnlockHint) 0.22f else 0.12f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = if (showShortTapUnlockHint) 0.9f else 0.45f)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (showShortTapUnlockHint) {
                                    "HOLD LOCKED BUTTON FOR 2 SECONDS TO UNLOCK"
                                } else {
                                    "SCREEN LOCKED • HOLD LOCKED 2s TO UNLOCK"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Note preview snippet chip if notes attached and not locked
                if (vm.hasAttachedNotes && !vm.isScreenLocked.value) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.showSideNotepad.value = true },
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                IconEditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            val previewSnippet = if (vm.remarks.value.isNotBlank()) {
                                "Note: " + vm.remarks.value.replace("\n", " ").take(40) + (if (vm.remarks.value.length > 40) "…" else "")
                            } else {
                                "${vm.customFieldValues.count { it.value.isNotBlank() }} custom reading(s) attached"
                            }
                            Text(
                                previewSnippet,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "EDIT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

        // ---------------- SECTION 1 ----------------
        SectionCard(title = "SURFACE OBSERVATION") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("Dry bulb", dryBulb, Modifier.weight(1f), link(FKey.DRY), isError = vm.dryBulbError)
                DecimalField("Wet bulb", wetBulb, Modifier.weight(1f), link(FKey.WET), isError = vm.wetBulbError)
                DecimalField("Dew pt", dewPoint, Modifier.weight(1f), link(FKey.DEW))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("RH %", rh, Modifier.weight(1f), link(FKey.RH))
                DecimalField("Vapour", vapourPressure, Modifier.weight(1f), link(FKey.VAPOUR))
                VisibilityField(visibility, Modifier.weight(1f), link(FKey.VIS))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IntegerField("Wind kt", windSpeed, Modifier.weight(1f), link(FKey.WIND_SPEED))
                PickerField(
                    "Wind dir", windDirection, Modifier.weight(1f), link(FKey.WIND_DIR)
                ) {
                    showWindPicker.value = true
                }
                PickerField("Cloud amt", totalCloud, Modifier.weight(1f), link(FKey.TOTAL_CLOUD)) {
                    showTotalOktaPicker.value = true
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextFieldCell("Low cloud", lowCloudType, Modifier.weight(1f), link(FKey.LOW_CT))
                TextFieldCell("Med cloud", mediumCloudType, Modifier.weight(1f), link(FKey.MED_CT))
                TextFieldCell("High cloud", highCloudType, Modifier.weight(1f), link(FKey.HIGH_CT))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PickerField("Low okta", lowCloudAmount, Modifier.weight(1f), link(FKey.LOW_OKTA)) {
                    showLowOktaPicker.value = true
                }
                PickerField("Med okta", mediumCloudAmount, Modifier.weight(1f), link(FKey.MED_OKTA)) {
                    showMedOktaPicker.value = true
                }
                PickerField("High okta", highCloudAmount, Modifier.weight(1f), link(FKey.HIGH_OKTA)) {
                    showHighOktaPicker.value = true
                }
            }
        }

        // ---------------- SECTION 2 ----------------
        SectionCard(title = "PRESSURE (hPa)") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("SLP", slp, Modifier.weight(1f), link(FKey.SLP), isError = vm.slpError)
                DecimalField("Past SLP", pastSlp, Modifier.weight(1f), link(FKey.PAST_SLP), isError = vm.pastSlpError)
                val diffColor = when {
                    pressureChange.startsWith("+") -> themeGreen(MaterialTheme.colorScheme)
                    pressureChange.startsWith("-") -> themeAmber(MaterialTheme.colorScheme)
                    else -> MaterialTheme.colorScheme.onSurface
                }
                OutlinedTextField(
                    value = pressureChange,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Diff", maxLines = 1) },
                    singleLine = true,
                    textStyle = CellTextStyle.copy(color = diffColor),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                DecimalField("MSLP", mslp, Modifier.weight(1f), link(FKey.MSLP))
            }
        }

        // ---------------- SECTION 3 (0300 & 1200 UTC only) ----------------
        AnimatedVisibility(
            visible = isMainSynoptic,
            enter = fadeIn(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                    expandVertically(spring(dampingRatio = 0.78f, stiffness = 350f)),
            exit = fadeOut(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                   shrinkVertically(spring(dampingRatio = 0.78f, stiffness = 350f))
        ) {
            SectionCard(title = "MAX / MIN TEMPS (°C)") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DecimalField("Max", maxTemp, Modifier.weight(1f), link(FKey.MAX), isError = vm.maxTempError)
                    DecimalField("Max set", maxTempAfterSet, Modifier.weight(1f), link(FKey.MAX_SET), isError = vm.maxTempSetError)
                    DecimalField("Min", minTemp, Modifier.weight(1f), link(FKey.MIN), isError = vm.minTempError)
                    DecimalField("Min set", minTempAfterSet, Modifier.weight(1f), link(FKey.MIN_SET), isError = vm.minTempSetError)
                }
            }
        }

        // ---------------- SECTION 4 ----------------
        SectionCard(title = "RAIN & GROUND") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("Rain (mm)", rain, Modifier.weight(1f), link(FKey.RAIN), isError = vm.rainError)
                PickerField("Ground", ground, Modifier.weight(1f), link(FKey.GROUND)) {
                    showGroundPicker.value = true
                }
            }
        }

        // ---------------- SECTION 5 (0300 & 1200 UTC only) ----------------
        AnimatedVisibility(
            visible = isMainSynoptic,
            enter = fadeIn(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                    expandVertically(spring(dampingRatio = 0.78f, stiffness = 350f)),
            exit = fadeOut(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                   shrinkVertically(spring(dampingRatio = 0.78f, stiffness = 350f))
        ) {
            SectionCard(title = "EVAPORATION & WATER") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DecimalField("Evaporation (mm)", evaporation, Modifier.weight(1f), link(FKey.EVAP))
                    DecimalField("Water temp", waterTemp, Modifier.weight(1f), link(FKey.WATER))
                }
            }
        }
    }

    // Side Notepad slide-over panel
    AnimatedVisibility(
        visible = vm.showSideNotepad.value,
        enter = fadeIn() + slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
        ),
        exit = fadeOut() + slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
        )
    ) {
        SideNotepadPanel(
            vm = vm,
            onClose = { vm.showSideNotepad.value = false }
        )
    }

    // Unified Ambidextrous Matrix Picker for all 4 Cloud Amount fields
    val activeMatrixPicker = when {
        showTotalOktaPicker.value -> MatrixPickerTarget(
            title = "Total cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = totalCloud.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                totalCloud.value = it
                showTotalOktaPicker.value = false
                advance(FKey.TOTAL_CLOUD)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showTotalOktaPicker.value = false }
        )
        showLowOktaPicker.value -> MatrixPickerTarget(
            title = "Low cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = lowCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                lowCloudAmount.value = it
                showLowOktaPicker.value = false
                advance(FKey.LOW_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showLowOktaPicker.value = false }
        )
        showMedOktaPicker.value -> MatrixPickerTarget(
            title = "Medium cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = mediumCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                mediumCloudAmount.value = it
                showMedOktaPicker.value = false
                advance(FKey.MED_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showMedOktaPicker.value = false }
        )
        showHighOktaPicker.value -> MatrixPickerTarget(
            title = "High cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = highCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                highCloudAmount.value = it
                showHighOktaPicker.value = false
                advance(FKey.HIGH_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showHighOktaPicker.value = false }
        )
        showWindPicker.value -> MatrixPickerTarget(
            title = "Wind direction",
            options = vm.windDirectionOptions.value,
            selected = windDirection.value,
            columns = 3,
            isOkta = false,
            onSelect = {
                windDirection.value = it
                showWindPicker.value = false
                advance(FKey.WIND_DIR)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.WIND_DIR
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showWindPicker.value = false }
        )
        showGroundPicker.value -> MatrixPickerTarget(
            title = "Ground condition",
            options = vm.groundOptions.value,
            selected = ground.value,
            columns = 2,
            isOkta = false,
            onSelect = {
                ground.value = it
                showGroundPicker.value = false
                advance(FKey.GROUND)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.GROUND
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showGroundPicker.value = false }
        )
        else -> null
    }

    BackHandler(enabled = activeMatrixPicker != null) {
        activeMatrixPicker?.onDismiss?.invoke()
    }

    AnimatedVisibility(
        visible = activeMatrixPicker != null,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(140))
    ) {
        activeMatrixPicker?.let { target ->
            OptionMatrixSheet(
                title = target.title,
                options = target.options,
                selected = target.selected,
                columns = target.columns,
                isOkta = target.isOkta,
                thumbDock = vm.oktaThumbDock.value,
                isGlassDark = isGlassDark,
                onSelectDock = { vm.setOktaThumbDock(it) },
                onSelect = target.onSelect,
                onEditOptions = target.onEditOptions,
                onDismiss = target.onDismiss
            )
        }
    }
}
}

    // ---------------- Delete confirmation ----------------
    if (vm.showDeleteConfirm.value) {
        val vi = viewIndex.value
        val v = vi?.let { records.getOrNull(it) }
        AlertDialog(
            onDismissRequest = { vm.showDeleteConfirm.value = false },
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete this observation?") },
            text = {
                Text(
                    if (v != null)
                        "${v.dateUtc} · ${v.synopticHourUtc} UTC will be permanently removed."
                    else "This observation will be permanently removed."
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.deleteCurrentRecord() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.showDeleteConfirm.value = false }) { Text("Cancel") }
            }
        )
    }

    // ---------------- Dialogs ----------------
    if (showHourPicker.value) {
        HourPickerDialog(
            autoHour = autoHour,
            selectedHour = selectedHour,
            isAuto = isAuto,
            selectedDate = vm.selectedDate,
            isAutoDate = vm.isAutoDate,
            onPickHour = { picked ->
                vm.selectHour(picked)
                showHourPicker.value = false
            },
            onPickDate = { pickedDate ->
                vm.setManualDate(pickedDate)
            },
            onDismiss = { showHourPicker.value = false }
        )
    }
}

// ---------------------------------------------------------------------------
// History screen (Milestone 7)
// ---------------------------------------------------------------------------
@Composable
private fun HistoryScreen(vm: ObservationViewModel, onMenuClick: () -> Unit) {
    val records = vm.records.collectAsState().value
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        // Header bar with hamburger + title + export + back
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Filled.Menu, contentDescription = "Open menu")
            }
            Text(
                "History",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (records.isNotEmpty()) {
                IconButton(onClick = { vm.exportCsv(context) }) {
                    Icon(Icons.Filled.Share, contentDescription = "Export to CSV")
                }
            }
            IconButton(onClick = { vm.openForm() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back to form")
            }
        }
        Text(
            "${records.size} saved observation(s) · tap one to open it in the form",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(4.dp))

        if (records.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    "No observations saved yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(records, key = { it.id }) { rec ->
                    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
                    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.openRecord(rec) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isGlassDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                isSoftDark -> SoftDarkBorder
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            }
                        )
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        rec.dateUtc,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.2).sp
                                        )
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            "${rec.synopticHourUtc} UTC",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                buildString {
                                    append("MSLP ")
                                    append(rec.mslp.ifBlank { "—" })
                                    append(" hPa · Wind ")
                                    append(rec.windSpeedKt.ifBlank { "–" })
                                    append(" kt @ ")
                                    append(rec.windDirectionCode.ifBlank { "–" })
                                    append(" · Temp ")
                                    append(rec.dryBulbC.ifBlank { "–" })
                                    append(" °C")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = (-0.1).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Building blocks: Apple HIG Proportional Tabular & Inset Grouped System
// ---------------------------------------------------------------------------
/** Shared input typography: clean proportional system font with optical weights and tight tracking. */
private val CellTextStyle = TextStyle(
    fontSize = 14.sp,
    fontWeight = FontWeight.SemiBold,
    fontFamily = FontFamily.Default,
    letterSpacing = (-0.2).sp
)

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                isGlassDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                isSoftDark -> SoftDarkBorder
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                (if (isGlassDark) "●  " else "") + title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun cellFieldColors(): androidx.compose.material3.TextFieldColors {
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = if (isSoftDark) SoftDarkInputBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        focusedContainerColor = if (isSoftDark) SoftDarkSurfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        unfocusedContainerColor = if (isSoftDark) SoftDarkSurfaceVariant.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
        errorBorderColor = MaterialTheme.colorScheme.error,
        errorContainerColor = MaterialTheme.colorScheme.error.copy(alpha = if (isSoftDark) 0.14f else 0.08f),
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Free-text field (used for cloud types, e.g. Cu, Sc, St). */
@Composable
private fun TextFieldCell(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    OutlinedTextField(
        value = state.value,
        onValueChange = { state.value = it },
        readOnly = isLocked,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
    )
}

/** One-decimal numeric field, e.g. 36.2 (allows a leading minus for temps). */
@Composable
private fun DecimalField(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    isError: Boolean = false
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    OutlinedTextField(
        value = state.value,
        onValueChange = { raw ->
            if (raw.isEmpty() || Regex("^-?\\d*(\\.\\d?)?$").matches(raw)) state.value = raw
        },
        readOnly = isLocked,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        isError = isError,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
    )
}

/** Whole-number field (wind speed only). */
@Composable
private fun IntegerField(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    isError: Boolean = false
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    OutlinedTextField(
        value = state.value,
        onValueChange = { raw ->
            state.value = raw.filter { it.isDigit() || it == '-' }
        },
        readOnly = isLocked,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        isError = isError,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            autoCorrect = false,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
    )
}

/** Visibility: meteorological codes, two digits, 90–99 only. */
@Composable
private fun VisibilityField(
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    OutlinedTextField(
        value = state.value,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(2)
            state.value = when {
                digits.isEmpty() -> ""
                digits.length == 1 -> if (digits == "9") digits else state.value
                else -> if (digits.toInt() in 90..99) digits else state.value
            }
        },
        readOnly = isLocked,
        label = { Text("Visibility", maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
    )
}

/** Read-only field that opens a picker dialog when tapped anywhere on it. */
@Composable
private fun PickerField(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    onClick: () -> Unit
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    Box(modifier) {
        OutlinedTextField(
            value = state.value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, maxLines = 1) },
            singleLine = true,
            textStyle = CellTextStyle,
            shape = RoundedCornerShape(10.dp),
            colors = cellFieldColors(),
            keyboardOptions = KeyboardOptions(
                imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusLink?.second?.invoke() },
                onDone = { fm.clearFocus() }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable {
                    if (!isLocked) {
                        fm.clearFocus()
                        onClick()
                    }
                }
        )
    }
}

private data class MatrixPickerTarget(
    val title: String,
    val options: List<String>,
    val selected: String,
    val columns: Int,
    val isOkta: Boolean,
    val onSelect: (String) -> Unit,
    val onEditOptions: () -> Unit,
    val onDismiss: () -> Unit
)

@Composable
private fun OptionMatrixSheet(
    title: String,
    options: List<String>,
    selected: String,
    columns: Int,
    isOkta: Boolean,
    thumbDock: OktaThumbDock,
    isGlassDark: Boolean,
    onSelectDock: (OktaThumbDock) -> Unit,
    onSelect: (String) -> Unit,
    onEditOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val (gridRows, hasSlash) = remember(options, columns, isOkta) {
        if (isOkta) {
            splitOktaMatrixOptions(options)
        } else {
            options.chunked(columns.coerceAtLeast(1)) to false
        }
    }

    val targetBias = when (thumbDock) {
        OktaThumbDock.LEFT -> -1f
        OktaThumbDock.CENTER -> 0f
        OktaThumbDock.RIGHT -> 1f
    }
    val animatedBias by animateFloatAsState(
        targetValue = targetBias,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "oktaDockBias"
    )
    val animatedWidthFraction by animateFloatAsState(
        targetValue = if (thumbDock == OktaThumbDock.CENTER) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 400f),
        label = "oktaDockWidth"
    )

    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    val accent = MaterialTheme.colorScheme.primary
    val amber = themeAmber(MaterialTheme.colorScheme)
    val sheetBg = if (isGlassDark) Color(0xFF0C131D) else MaterialTheme.colorScheme.surface
    val tileBg = when {
        isGlassDark -> Color(0xFF15202E)
        isSoftDark -> SoftDarkSurfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val tileBorder = when {
        isGlassDark -> Color(0xFF24354B)
        isSoftDark -> SoftDarkInputBorder
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed backdrop scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(24.dp),
            color = sheetBg,
            border = BorderStroke(1.dp, if (isSoftDark) SoftDarkBorder else accent.copy(alpha = 0.45f)),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            RoundedCornerShape(99.dp)
                        )
                )
                Spacer(Modifier.height(10.dp))

                // Header + Edit button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Remembers your preferred thumb side",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clickable { onEditOptions() },
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit okta options",
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                "Edit",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Ambidextrous L / Center / R Thumb Reach Selector
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isGlassDark) Color(0xFF090E16) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, tileBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "THUMB REACH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OktaThumbDock.values().forEach { mode ->
                                val isSel = mode == thumbDock
                                Surface(
                                    modifier = Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectDock(mode)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSel) accent.copy(alpha = 0.2f) else tileBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) accent else tileBorder
                                    )
                                ) {
                                    Text(
                                        mode.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSel) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Thumb-docked Matrix Container
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .align(BiasAlignment(animatedBias, 0f))
                            .fillMaxWidth(animatedWidthFraction),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            gridRows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { opt ->
                                        val isSel = opt == selected
                                        val sub = if (isOkta) oktaSkyMeaning(opt) else ""
                                        val tileInteraction = remember { MutableInteractionSource() }
                                        val pressed by tileInteraction.collectIsPressedAsState()
                                        val tileScale by animateFloatAsState(
                                            targetValue = if (pressed) 0.93f else 1f,
                                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                                            label = "matrixTileScale"
                                        )
                                        val tileHeight = when {
                                            isOkta && thumbDock == OktaThumbDock.CENTER -> 58.dp
                                            isOkta -> 52.dp
                                            thumbDock == OktaThumbDock.CENTER -> 50.dp
                                            else -> 46.dp
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(tileHeight)
                                                .graphicsLayer {
                                                    scaleX = tileScale
                                                    scaleY = tileScale
                                                }
                                                .clickable(
                                                    interactionSource = tileInteraction,
                                                    indication = null
                                                ) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelect(opt)
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSel) accent.copy(alpha = 0.2f) else tileBg,
                                            border = BorderStroke(
                                                if (isSel) 1.5.dp else 1.dp,
                                                if (isSel) accent else tileBorder
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = if (!isOkta && isSel) "$opt ✓" else opt,
                                                    style = if (isOkta) {
                                                        MaterialTheme.typography.titleLarge.copy(
                                                            fontSize = if (opt.length <= 2) 20.sp else 13.sp,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    } else {
                                                        MaterialTheme.typography.labelLarge.copy(
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    },
                                                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = if (isOkta) 1 else 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                                if (sub.isNotEmpty()) {
                                                    Text(
                                                        text = if (isSel) "$sub ✓" else sub,
                                                        style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                                        color = if (isSel) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat((columns - rowItems.size).coerceAtLeast(0)) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        // Bottom Row: '/' Obscured (2 cols) + Close (1 col)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hasSlash) {
                                val isSlashSel = selected == "/"
                                Surface(
                                    modifier = Modifier
                                        .weight(2f)
                                        .height(48.dp)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelect("/")
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSlashSel) accent.copy(alpha = 0.2f) else amber.copy(alpha = 0.1f),
                                    border = BorderStroke(
                                        if (isSlashSel) 1.5.dp else 1.dp,
                                        if (isSlashSel) accent else amber.copy(alpha = 0.45f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "/",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isSlashSel) accent else amber
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            if (isSlashSel) "Obscured ✓" else "Sky Obscured",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSlashSel) accent else amber
                                        )
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onDismiss() },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isGlassDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, tileBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "Close",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Top bar lock pill & synoptic hour capsule
// ---------------------------------------------------------------------------
@Composable
private fun ScreenLockPillButton(
    isLocked: Boolean,
    isGlassDark: Boolean,
    onLock: () -> Unit,
    onUnlock: () -> Unit,
    onShortTapWhileLocked: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val holdProgress = remember { Animatable(0f) }
    var isHoldingToUnlock by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isLocked) {
        isHoldingToUnlock = false
        isPressed = false
        holdProgress.snapTo(0f)
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "lockPillScale"
    )

    val remainingSeconds = unlockRemainingSeconds(holdProgress.value)
    val labelText = when {
        !isLocked -> "LOCK"
        isHoldingToUnlock -> "HOLD ${remainingSeconds}s"
        else -> "LOCKED"
    }

    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    val accent = MaterialTheme.colorScheme.primary
    val bgColor = when {
        isLocked -> accent.copy(alpha = 0.22f)
        isGlassDark -> Color.White.copy(alpha = 0.08f)
        isSoftDark -> SoftDarkSurfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    val borderColor = when {
        isLocked -> accent
        isGlassDark -> Color.White.copy(alpha = 0.18f)
        isSoftDark -> SoftDarkInputBorder
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }
    val contentTint = if (isLocked) accent else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .height(32.dp)
            .widthIn(min = 82.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = if (isLocked) {
                    "Screen locked. Press and hold for 2 seconds to unlock."
                } else {
                    "Lock screen"
                }
                onClick(label = if (isLocked) "Unlock screen" else "Lock screen") {
                    if (!isLocked) onLock() else onShortTapWhileLocked()
                    true
                }
            }
            .pointerInput(isLocked) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        if (!isLocked) {
                            val up = waitForUpOrCancellation()
                            isPressed = false
                            if (up != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLock()
                            }
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isHoldingToUnlock = true
                            var unlocked = false
                            val holdJob = launch {
                                holdProgress.snapTo(0f)
                                holdProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = UNLOCK_HOLD_DURATION_MS.toInt(),
                                        easing = LinearEasing
                                    )
                                )
                                unlocked = true
                                isHoldingToUnlock = false
                                isPressed = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                holdProgress.snapTo(0f)
                                onUnlock()
                            }
                            waitForUpOrCancellation()
                            isPressed = false
                            if (!unlocked) {
                                holdJob.cancel()
                                isHoldingToUnlock = false
                                onShortTapWhileLocked()
                                launch {
                                    holdProgress.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    )
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isLocked && holdProgress.value > 0f) {
                Box(
                    modifier = Modifier.matchParentSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(holdProgress.value)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    )
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Filled.Lock else IconLockOpen,
                    contentDescription = null,
                    tint = if (isHoldingToUnlock) Color.White else contentTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = if (isHoldingToUnlock) Color.White else contentTint,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SynopticHourCapsule(
    hourText: String,
    isAuto: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked = LocalIsScreenLocked.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !isLocked) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
        label = "capsule_press_scale"
    )
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)

    Surface(
        shape = RoundedCornerShape(50),
        color = if (isAuto) {
            when {
                isGlassDark -> GlassHudCyan.copy(alpha = 0.12f)
                isSoftDark -> SoftDarkPrimary.copy(alpha = 0.18f)
                else -> MaterialTheme.colorScheme.primaryContainer
            }
        } else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (isAuto) {
                when {
                    isGlassDark -> GlassHudCyan.copy(alpha = 0.45f)
                    isSoftDark -> SoftDarkPrimary.copy(alpha = 0.50f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                }
            } else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isLocked,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                hourText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = if (isAuto) {
                    when {
                        isGlassDark -> GlassHudCyan
                        isSoftDark -> SoftDarkTextPrimary
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                } else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isAuto) {
                    when {
                        isGlassDark -> GlassHudCyan
                        isSoftDark -> SoftDarkPrimary
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    }
                } else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            ) {
                Text(
                    if (isAuto) "AUTO" else "MANUAL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = if (isAuto) {
                        when {
                            isGlassDark -> Color.Black
                            isSoftDark -> SoftDarkOnPrimary
                            else -> MaterialTheme.colorScheme.primary
                        }
                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun HourPickerDialog(
    autoHour: String,
    selectedHour: String,
    isAuto: Boolean,
    selectedDate: String,
    isAutoDate: Boolean,
    onPickHour: (String?) -> Unit,
    onPickDate: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Observation time & date (UTC)") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Historical Date Selector Card with Inset Grouped style
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Date (UTC)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    formatDisplayDate(selectedDate),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = {
                                    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                                    val d = selectedDate.take(2).toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                    val m = (selectedDate.drop(2).take(2).toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                    val y = selectedDate.takeLast(4).toIntOrNull() ?: cal.get(Calendar.YEAR)

                                    android.app.DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            val picked = String.format(Locale.US, "%02d%02d%04d", dayOfMonth, month + 1, year)
                                            onPickDate(picked)
                                        },
                                        y, m, d
                                    ).show()
                                }
                            ) {
                                Text("Change Date")
                            }
                        }
                        if (!isAutoDate) {
                            TextButton(
                                onClick = { onPickDate(null) },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Reset to Today", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Text(
                    "Synoptic Hour",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                TextButton(onClick = { onPickHour(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text((if (isAuto) "● " else "") + "Auto — follow device clock (now: $autoHour UTC)")
                }
                SYNOPTIC_HOURS.forEach { h ->
                    TextButton(onClick = { onPickHour(h) }, modifier = Modifier.fillMaxWidth()) {
                        Text((if (!isAuto && h == selectedHour) "● " else "") + "$h UTC")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

fun formatDisplayDate(dateUtc: String): String {
    if (dateUtc.length != 8) return dateUtc
    val day = dateUtc.substring(0, 2)
    val month = dateUtc.substring(2, 4)
    val year = dateUtc.substring(4, 8)
    return "$day/$month/$year"
}

@Composable
private fun ValidationLimitsDialog(
    limits: ValidationLimits,
    onSave: (ValidationLimits) -> Unit,
    onDismiss: () -> Unit
) {
    val enabledState = remember { mutableStateOf(limits.enabled) }
    val dbMinState = remember { mutableStateOf(limits.dbMin.toString()) }
    val dbMaxState = remember { mutableStateOf(limits.dbMax.toString()) }
    val wbMinState = remember { mutableStateOf(limits.wbMin.toString()) }
    val wbMaxState = remember { mutableStateOf(limits.wbMax.toString()) }
    val slpMinState = remember { mutableStateOf(limits.slpMin.toString()) }
    val slpMaxState = remember { mutableStateOf(limits.slpMax.toString()) }
    val rainMaxState = remember { mutableStateOf(limits.rainMax.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Validation limits") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Enable Limit Warnings",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = enabledState.value,
                        onCheckedChange = { enabledState.value = it }
                    )
                }

                Text(
                    "Subtle red borders will outline fields when values exceed these limits or violate meteorological sanity checks (e.g. Wet Bulb > Dry Bulb, Max < Dry Bulb, Max ≤ Min).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (enabledState.value) {
                    Divider()
                    Text("Dry Bulb Range (°C)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dbMinState.value,
                            onValueChange = { dbMinState.value = it },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = dbMaxState.value,
                            onValueChange = { dbMaxState.value = it },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    Text("Wet Bulb Range (°C)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = wbMinState.value,
                            onValueChange = { wbMinState.value = it },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = wbMaxState.value,
                            onValueChange = { wbMaxState.value = it },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    Text("Surface Pressure Range (hPa)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = slpMinState.value,
                            onValueChange = { slpMinState.value = it },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = slpMaxState.value,
                            onValueChange = { slpMaxState.value = it },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    OutlinedTextField(
                        value = rainMaxState.value,
                        onValueChange = { rainMaxState.value = it },
                        label = { Text("Max Rain (mm)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    TextButton(
                        onClick = {
                            val def = ValidationLimits.DEFAULT
                            enabledState.value = def.enabled
                            dbMinState.value = def.dbMin.toString()
                            dbMaxState.value = def.dbMax.toString()
                            wbMinState.value = def.wbMin.toString()
                            wbMaxState.value = def.wbMax.toString()
                            slpMinState.value = def.slpMin.toString()
                            slpMaxState.value = def.slpMax.toString()
                            rainMaxState.value = def.rainMax.toString()
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Reset to Defaults", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val def = ValidationLimits.DEFAULT
                    val newLimits = ValidationLimits(
                        enabled = enabledState.value,
                        dbMin = dbMinState.value.toDoubleOrNull() ?: def.dbMin,
                        dbMax = dbMaxState.value.toDoubleOrNull() ?: def.dbMax,
                        wbMin = wbMinState.value.toDoubleOrNull() ?: def.wbMin,
                        wbMax = wbMaxState.value.toDoubleOrNull() ?: def.wbMax,
                        slpMin = slpMinState.value.toDoubleOrNull() ?: def.slpMin,
                        slpMax = slpMaxState.value.toDoubleOrNull() ?: def.slpMax,
                        rainMax = rainMaxState.value.toDoubleOrNull() ?: def.rainMax
                    )
                    onSave(newLimits)
                }
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SideNotepadPanel(
    vm: ObservationViewModel,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Semi-transparent scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable { onClose() }
        )

        // Slide-out Drawer Panel on Right
        val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
        val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
        val accent = MaterialTheme.colorScheme.primary
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.92f)
                .align(Alignment.CenterEnd),
            color = if (isGlassDark) Color(0xFF0A0F17) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (isSoftDark) SoftDarkBorder else accent.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            IconEditNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "MINI NOTEPAD",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            )
                            Text(
                                "${vm.selectedHour} UTC • ${vm.selectedDate}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accent
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close notepad")
                    }
                }

                Divider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                // ---------------- SECTION A: DYNAMIC CUSTOM INPUT BOXES ----------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "CUSTOM INPUT BOXES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier.clickable { vm.showAddCustomFieldDialog.value = true },
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Add Box",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Station template info pill
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = accent.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "Station template definitions persist across all synoptic hours. Values are saved per observation.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (vm.customFieldTemplates.value.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "No custom input boxes added yet. Tap '+ Add Box' above to create custom parameters like Soil Temp, Anemometer Run, or Observer ID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    vm.customFieldTemplates.value.forEach { template ->
                        CustomBoxItem(
                            template = template,
                            value = vm.customFieldValues[template.id] ?: "",
                            onValueChange = { newVal ->
                                val filtered = when (template.type) {
                                    CustomFieldType.DECIMAL -> if (newVal.isEmpty() || Regex("^-?\\d*(\\.\\d*)?$").matches(newVal)) newVal else vm.customFieldValues[template.id] ?: ""
                                    CustomFieldType.INTEGER -> newVal.filter { it.isDigit() || it == '-' }
                                    CustomFieldType.TEXT -> newVal
                                }
                                vm.customFieldValues[template.id] = filtered
                            },
                            onDelete = { vm.removeCustomFieldTemplate(template.id) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                Divider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                // ---------------- SECTION B: STATION REMARKS & PHENOMENA ----------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "STATION REMARKS & PHENOMENA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier.clickable {
                            vm.editingOptionCategory.value = EditableOptionCategory.NOTE_TAGS
                            vm.showOptionsEditorDialog.value = true
                        },
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit tags",
                                tint = accent,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                "Edit Tags",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Quick Meteorological tags (user-editable via OptionsEditorDialog)
                val quickTags = vm.quickTagOptions.value
                quickTags.chunked(3).forEachIndexed { rowIdx, rowTags ->
                    if (rowIdx > 0) Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowTags.forEach { tag ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { vm.appendRemark(tag) },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        repeat(3 - rowTags.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        modifier = Modifier.clickable { vm.appendUtcStamp() },
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "+ UTC Stamp",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent
                            )
                        }
                    }

                    if (vm.remarks.value.isNotBlank()) {
                        Text(
                            "Clear text",
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.error),
                            modifier = Modifier.clickable { vm.remarks.value = "" }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = vm.remarks.value,
                    onValueChange = { vm.remarks.value = it },
                    minLines = 4,
                    maxLines = 8,
                    placeholder = {
                        Text(
                            "Record local station remarks, squalls, optical phenomena, or observer notes here...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    "Auto-saves to ${vm.selectedHour} UTC observation sheet",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun CustomBoxItem(
    template: CustomFieldTemplate,
    value: String,
    onValueChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val green = themeGreen(MaterialTheme.colorScheme)
    val amber = themeAmber(MaterialTheme.colorScheme)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    template.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
                Spacer(Modifier.width(6.dp))

                // Type badge
                val (badgeBg, badgeText) = when (template.type) {
                    CustomFieldType.DECIMAL -> accent.copy(alpha = 0.15f) to accent
                    CustomFieldType.INTEGER -> green.copy(alpha = 0.15f) to green
                    CustomFieldType.TEXT -> amber.copy(alpha = 0.15f) to amber
                }
                Surface(
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeText.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        template.type.name,
                        style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                if (template.unit.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            template.unit,
                            style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Remove field",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = template.type != CustomFieldType.TEXT,
                placeholder = {
                    Text(
                        if (template.unit.isNotBlank()) "Enter ${template.label} (${template.unit})" else "Enter ${template.label}...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = when (template.type) {
                        CustomFieldType.DECIMAL -> KeyboardType.Decimal
                        CustomFieldType.INTEGER -> KeyboardType.Number
                        CustomFieldType.TEXT -> KeyboardType.Text
                    }
                ),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AddCustomFieldDialog(
    onAdd: (label: String, type: CustomFieldType, unit: String) -> Unit,
    onDismiss: () -> Unit
) {
    val labelState = remember { mutableStateOf("") }
    val typeState = remember { mutableStateOf(CustomFieldType.DECIMAL) }
    val unitState = remember { mutableStateOf("") }
    val accent = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Add Custom Input Box", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Field Name
                Text(
                    "FIELD LABEL",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = labelState.value,
                    onValueChange = { labelState.value = it },
                    placeholder = { Text("e.g. Soil Temp 5cm, Run of Wind") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Input Type selector
                Text(
                    "INPUT TYPE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CustomFieldType.DECIMAL to "Decimal (12.3)",
                        CustomFieldType.INTEGER to "Integer (123)",
                        CustomFieldType.TEXT to "Text (ABC)"
                    ).forEach { (t, display) ->
                        val isSel = typeState.value == t
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { typeState.value = t },
                            color = if (isSel) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            border = BorderStroke(
                                1.dp,
                                if (isSel) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    t.name,
                                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    display.substringAfter("(").substringBefore(")"),
                                    style = TextStyle(fontSize = 9.sp),
                                    color = if (isSel) accent.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Unit (optional)
                Text(
                    "UNIT (OPTIONAL)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = unitState.value,
                    onValueChange = { unitState.value = it },
                    placeholder = { Text("e.g. °C, km, mm, hPa, %") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick unit suggestions
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("°C", "km", "mm", "hPa", "kt", "%").forEach { u ->
                        Surface(
                            modifier = Modifier.clickable { unitState.value = u },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                u,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (labelState.value.isNotBlank()) {
                        onAdd(labelState.value, typeState.value, unitState.value)
                    }
                },
                enabled = labelState.value.isNotBlank()
            ) {
                Text("Add Box", fontWeight = FontWeight.Bold, color = accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CursorFlowDialog(
    overrides: Map<FKey, String>,
    onSetTarget: (from: FKey, target: String?) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var pickingFor by remember { mutableStateOf<FKey?>(null) }
    val accent = MaterialTheme.colorScheme.primary
    val amber = themeAmber(MaterialTheme.colorScheme)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Cursor Flow (Next Box)", fontWeight = FontWeight.Bold)
                    Text(
                        "Tap any box to pick where cursor goes next",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (overrides.isNotEmpty()) {
                    TextButton(onClick = onResetAll) {
                        Text("Reset", color = amber, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                FOCUS_CHAIN.forEachIndexed { idx, key ->
                    val defaultNext = FOCUS_CHAIN.getOrNull(idx + 1)
                    val overrideVal = overrides[key]
                    val targetLabel = when (overrideVal) {
                        null -> "Default (${defaultNext?.label ?: "Done"})"
                        CURSOR_TARGET_DONE -> "Done (Close KB)"
                        else -> try {
                            FKey.valueOf(overrideVal).label
                        } catch (_: IllegalArgumentException) {
                            "Default"
                        }
                    }
                    val isCustom = overrideVal != null

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pickingFor = key },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCustom) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        border = BorderStroke(
                            1.dp,
                            if (isCustom) accent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    key.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "After ${key.label} → $targetLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        overrideVal == CURSOR_TARGET_DONE -> amber
                                        isCustom -> accent
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Icon(
                                Icons.Filled.KeyboardArrowRight,
                                contentDescription = "Choose target",
                                tint = if (isCustom) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = accent)
            }
        }
    )

    pickingFor?.let { sourceKey ->
        val defaultIdx = FOCUS_CHAIN.indexOf(sourceKey)
        val defaultNext = FOCUS_CHAIN.getOrNull(defaultIdx + 1)
        val currentOverride = overrides[sourceKey]

        AlertDialog(
            onDismissRequest = { pickingFor = null },
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    "After \"${sourceKey.label}\" move to:",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isDefaultSelected = currentOverride == null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSetTarget(sourceKey, null)
                                pickingFor = null
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDefaultSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        border = BorderStroke(
                            1.dp,
                            if (isDefaultSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Text(
                            (if (isDefaultSelected) "● " else "") + "Use Default (${defaultNext?.label ?: "Done"})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDefaultSelected) accent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    val isDoneSelected = currentOverride == CURSOR_TARGET_DONE
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSetTarget(sourceKey, CURSOR_TARGET_DONE)
                                pickingFor = null
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDoneSelected) amber.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        border = BorderStroke(
                            1.dp,
                            if (isDoneSelected) amber else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Text(
                            (if (isDoneSelected) "● " else "") + "Done (Close Keyboard)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDoneSelected) amber else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    Divider(modifier = Modifier.padding(vertical = 4.dp))

                    FOCUS_CHAIN.filter { it != sourceKey }.forEach { candidate ->
                        val isSelected = currentOverride == candidate.name
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetTarget(sourceKey, candidate.name)
                                    pickingFor = null
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )
                        ) {
                            Text(
                                (if (isSelected) "● " else "") + candidate.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pickingFor = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OptionsEditorDialog(
    selectedCategory: EditableOptionCategory,
    onSelectCategory: (EditableOptionCategory) -> Unit,
    items: List<String>,
    onAdd: (String) -> Unit,
    onRename: (index: Int, newText: String) -> Unit,
    onMove: (index: Int, delta: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var newOptionText by remember(selectedCategory) { mutableStateOf("") }
    var editingIndex by remember(selectedCategory) { mutableStateOf<Int?>(null) }
    var editingText by remember(selectedCategory) { mutableStateOf("") }
    val accent = MaterialTheme.colorScheme.primary
    val amber = themeAmber(MaterialTheme.colorScheme)
    val green = themeGreen(MaterialTheme.colorScheme)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Edit Picker Options", fontWeight = FontWeight.Bold)
                    Text(
                        "Add, rename, reorder or remove options",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = {
                    editingIndex = null
                    onReset()
                }) {
                    Text("Reset", color = amber, fontWeight = FontWeight.Bold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Category switcher chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditableOptionCategory.values().forEach { cat ->
                        val isSel = cat == selectedCategory
                        Surface(
                            modifier = Modifier.clickable { onSelectCategory(cat) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSel) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            border = BorderStroke(
                                1.dp,
                                if (isSel) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                        ) {
                            Text(
                                cat.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSel) accent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Add new option row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newOptionText,
                        onValueChange = { newOptionText = it },
                        placeholder = { Text("Add option...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        modifier = Modifier.clickable(enabled = newOptionText.isNotBlank()) {
                            onAdd(newOptionText)
                            newOptionText = ""
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (newOptionText.isNotBlank()) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Text(
                            "+ Add",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (newOptionText.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                }

                // Reorder / rename / delete list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items.forEachIndexed { idx, opt ->
                        val isEditingThis = editingIndex == idx
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isEditingThis) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                if (isEditingThis) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        ) {
                            if (isEditingThis) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editingText,
                                        onValueChange = { editingText = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (editingText.isNotBlank()) {
                                                onRename(idx, editingText)
                                                editingIndex = null
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = "Save rename", tint = green)
                                    }
                                    IconButton(
                                        onClick = { editingIndex = null },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel rename")
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        opt,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onMove(idx, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.KeyboardArrowUp,
                                            contentDescription = "Move up",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMove(idx, +1) },
                                        enabled = idx < items.lastIndex,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "Move down",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingIndex = idx
                                            editingText = opt
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Rename",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemove(idx) },
                                        enabled = selectedCategory == EditableOptionCategory.NOTE_TAGS || items.size > 1,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = accent)
            }
        }
    )
}

@Composable
private fun SettingsDialog(
    vm: ObservationViewModel,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val currentMode = vm.themeMode.value

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text("Settings", fontWeight = FontWeight.Bold)
                Text(
                    "Appearance, limits, cursor flow & updates",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "APPEARANCE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppThemeMode.values().forEach { mode ->
                        val isSel = currentMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { vm.setThemeMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                if (isSel) 1.5.dp else 1.dp,
                                if (isSel) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    mode.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Google Glass HUD",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                        Switch(
                            checked = currentMode == AppThemeMode.GLASS_HUD,
                            onCheckedChange = { vm.setGlassHudEnabled(it) }
                        )
                    }
                }

                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Text(
                    "OBSERVATION & INPUT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                SettingsActionRow(
                    icon = Icons.Filled.Settings,
                    title = "Validation limits",
                    subtitle = if (vm.validationLimits.value.enabled) "Active" else "Off",
                    onClick = { vm.showLimitsDialog.value = true }
                )

                SettingsActionRow(
                    icon = Icons.Filled.ArrowForward,
                    title = "Cursor flow (next box)",
                    subtitle = if (vm.cursorNextOverrides.value.isEmpty()) "Default sequence" else "${vm.cursorNextOverrides.value.size} custom",
                    onClick = { vm.showCursorFlowDialog.value = true }
                )

                SettingsActionRow(
                    icon = Icons.Filled.Edit,
                    title = "Edit picker options",
                    subtitle = "Wind dir, ground, okta & note tags",
                    onClick = { vm.showOptionsEditorDialog.value = true }
                )

                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Text(
                    "UPDATES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !vm.isCheckingUpdate.value) {
                            vm.checkForUpdates(isManual = true)
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (vm.isCheckingUpdate.value) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "Check for updates",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Check for updates",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "Current: v${vm.currentAppVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            vm.updateStatusMessage.value?.let { msg ->
                                Text(
                                    msg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = accent)
            }
        }
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// UI-only constants (data constants + pure helpers live in ObservationViewModel.kt)
// ---------------------------------------------------------------------------
````

### `app/src/test/java/com/synoptic/logbook/CursorAndOptionsTest.kt`

````kotlin
package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CursorAndOptionsTest {

    private val mainOnly = setOf(FKey.MAX, FKey.MAX_SET, FKey.MIN, FKey.MIN_SET, FKey.EVAP, FKey.WATER)
    private val mainVisible = FOCUS_CHAIN
    private val intermediateVisible = FOCUS_CHAIN.filter { it !in mainOnly }

    @Test
    fun testDefaultSequentialResolutionAndEnd() {
        assertEquals(FKey.WET, resolveNextFocusTarget(FKey.DRY, mainVisible, emptyMap()))
        assertNull(resolveNextFocusTarget(FKey.WATER, mainVisible, emptyMap()))
        assertNull(resolveNextFocusTarget(FKey.GROUND, intermediateVisible, emptyMap()))
    }

    @Test
    fun testCustomNextBoxJumpOverride() {
        val overrides = mapOf(
            FKey.WET to FKey.WIND_SPEED.name,
            FKey.RAIN to CURSOR_TARGET_DONE
        )
        // Wet bulb jumps straight to Wind kt
        assertEquals(FKey.WIND_SPEED, resolveNextFocusTarget(FKey.WET, mainVisible, overrides))
        // Rain stops cursor (Done / close keyboard)
        assertNull(resolveNextFocusTarget(FKey.RAIN, mainVisible, overrides))
    }

    @Test
    fun testHiddenTargetFallsBackSafelyAtIntermediateHour() {
        val overrides = mapOf(FKey.PAST_SLP to FKey.MAX.name)
        // Main synoptic hour (0300/1200): MAX is visible -> jumps to MAX
        assertEquals(FKey.MAX, resolveNextFocusTarget(FKey.PAST_SLP, mainVisible, overrides))
        // Intermediate hour (0600): MAX is hidden -> falls back to next visible field (RAIN)
        assertEquals(FKey.RAIN, resolveNextFocusTarget(FKey.PAST_SLP, intermediateVisible, overrides))
    }

    @Test
    fun testEditableOptionAddRenameMoveRemove() {
        val added = addOptionItem(GROUND_OPTIONS, "  Frozen/frost  ")
        assertEquals("Frozen/frost", added.last())
        // Duplicate (case-insensitive) and blank should be ignored
        assertEquals(added, addOptionItem(added, "frozen/frost"))
        assertEquals(added, addOptionItem(added, "   "))

        // Move "Frozen/frost" up two slots
        val movedUp = moveOptionItem(added, added.lastIndex, -1)
        assertEquals("Frozen/frost", movedUp[movedUp.size - 2])

        // Rename item cleanly
        val renamed = renameOptionItem(movedUp, 0, "Wet / Puddles")
        assertEquals("Wet / Puddles", renamed[0])

        // Remove item cleanly
        val removed = removeOptionItem(renamed, 0)
        assertEquals(added.size - 1, removed.size)
    }

    @Test
    fun testOktaMatrixSplitsThreeByThreeAndSlash() {
        val (rows, hasSlash) = splitOktaMatrixOptions(OKTA_OPTIONS)
        assertEquals(true, hasSlash)
        assertEquals(listOf(listOf("0", "1", "2"), listOf("3", "4", "5"), listOf("6", "7", "8")), rows)
        assertEquals("Clear", oktaSkyMeaning("0"))
        assertEquals("Overcast", oktaSkyMeaning("8"))

        // Custom okta list without '/'
        val (customRows, noSlash) = splitOktaMatrixOptions(listOf("0", "2", "4", "TR"))
        assertEquals(false, noSlash)
        assertEquals(listOf(listOf("0", "2", "4"), listOf("TR")), customRows)
        assertEquals("", oktaSkyMeaning("TR"))
    }
}
````

### `app/src/test/java/com/synoptic/logbook/MeteorologicalCalculator800Test.kt`

````kotlin
package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class MeteorologicalCalculator800Test {

    companion object {
        @BeforeClass
        @JvmStatic
        fun setUp() {
            val tablesDir = File("src/main/assets/tables")
            MeteorologicalCalculator800.loadTablesFromStreams { name ->
                FileInputStream(File(tablesDir, name))
            }
        }
    }

    @Test
    fun testStandardPsychrometricLookup() {
        // Test vector from IMD manual: DB 10.8, WB 4.4
        val result = MeteorologicalCalculator800.calculatePsychrometrics(10.8, 4.4)
        assertNotNull(result)
        assertEquals(-4.2, result.dewPoint ?: 0.0, 0.01)
        assertEquals(33.0, result.rh ?: 0.0, 0.01)
        assertEquals(4.3, result.vp ?: 0.0, 0.01)
    }

    @Test
    fun testHighPsychrometricLookup() {
        // High table vector: DB 25.0, WB 22.0
        val result = MeteorologicalCalculator800.calculatePsychrometrics(25.0, 22.0)
        assertNotNull(result)
        assertEquals(20.7, result.dewPoint ?: 0.0, 0.01)
        assertEquals(77.0, result.rh ?: 0.0, 0.01)
        assertEquals(24.41, result.vp ?: 0.0, 0.01)
    }

    @Test
    fun testWetBulbGreaterThanDryBulb() {
        val result = MeteorologicalCalculator800.calculatePsychrometrics(20.0, 21.0)
        assertEquals("Wet bulb more than dry bulb!", result.error)
    }

    @Test
    fun testMslpCalculation() {
        // DB 10.8, SLP 820.0 -> 1284.0
        val mslp1 = MeteorologicalCalculator800.calculateMslp(10.8, 820.0)
        assertEquals(1284.0, mslp1 ?: 0.0, 0.01)

        // DB 10.8, SLP 821.3 -> 1297.7
        val mslp2 = MeteorologicalCalculator800.calculateMslp(10.8, 821.3)
        assertEquals(1297.7, mslp2 ?: 0.0, 0.01)

        // DB 25.0, SLP 821.3 -> 1283.7
        val mslp3 = MeteorologicalCalculator800.calculateMslp(25.0, 821.3)
        assertEquals(1283.7, mslp3 ?: 0.0, 0.01)
    }
}
````

### `app/src/test/java/com/synoptic/logbook/ScreenLockTest.kt`

````kotlin
package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenLockTest {

    @Test
    fun testUnlockHoldDurationIsTwoSeconds() {
        assertEquals(2000L, UNLOCK_HOLD_DURATION_MS)
    }

    @Test
    fun testUnlockHoldFractionClamping() {
        assertEquals(0f, unlockHoldFraction(-100L), 0.0001f)
        assertEquals(0f, unlockHoldFraction(0L), 0.0001f)
        assertEquals(0.25f, unlockHoldFraction(500L), 0.0001f)
        assertEquals(0.5f, unlockHoldFraction(1000L), 0.0001f)
        assertEquals(0.9995f, unlockHoldFraction(1999L), 0.0001f)
        assertEquals(1f, unlockHoldFraction(2000L), 0.0001f)
        assertEquals(1f, unlockHoldFraction(2500L), 0.0001f)
    }

    @Test
    fun testUnlockRemainingSecondsCountdown() {
        // Start of hold -> shows 2s remaining
        assertEquals(2, unlockRemainingSeconds(0f))
        // At 500ms held (1500ms left) -> still rounds up to 2s
        assertEquals(2, unlockRemainingSeconds(0.25f))
        // At 1000ms held (1000ms left) -> drops to 1s
        assertEquals(1, unlockRemainingSeconds(0.5f))
        // At 1500ms held (500ms left) -> stays 1s until completion
        assertEquals(1, unlockRemainingSeconds(0.75f))
        // At completion -> clamped at minimum 1s before unlock callback clears label
        assertEquals(1, unlockRemainingSeconds(1f))
    }
}
````

### `app/src/test/java/com/synoptic/logbook/SynopticHourSessionTest.kt`

````kotlin
package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class SynopticHourSessionTest {

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(year, month - 1, day, hour, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun testSynopticHourRounding() {
        // 02:55 UTC should belong to 0300 UTC synoptic window
        val t0255 = utcMillis(2026, 11, 5, 2, 55)
        assertEquals("0300", synopticHourFor(t0255))

        // 03:00 UTC exactly belongs to 0300 UTC
        val t0300 = utcMillis(2026, 11, 5, 3, 0)
        assertEquals("0300", synopticHourFor(t0300))

        // 04:29 UTC is still within 0300 UTC window (half window is 90 mins -> 01:30 to 04:30)
        val t0429 = utcMillis(2026, 11, 5, 4, 29)
        assertEquals("0300", synopticHourFor(t0429))

        // 04:30 UTC crosses into 0600 UTC window
        val t0430 = utcMillis(2026, 11, 5, 4, 30)
        assertEquals("0600", synopticHourFor(t0430))

        // 06:00 UTC belongs to 0600 UTC
        val t0600 = utcMillis(2026, 11, 5, 6, 0)
        assertEquals("0600", synopticHourFor(t0600))
    }

    @Test
    fun testMidnightDateRollover() {
        // 23:45 UTC on Nov 5 rolls over to Nov 6 0000 UTC
        val t2345 = utcMillis(2026, 11, 5, 23, 45)
        assertEquals("0000", synopticHourFor(t2345))
        assertEquals("06112026", observationDateUtc(t2345))

        // 22:20 UTC on Nov 5 belongs to Nov 5 2100 UTC
        val t2220 = utcMillis(2026, 11, 5, 22, 20)
        assertEquals("2100", synopticHourFor(t2220))
        assertEquals("05112026", observationDateUtc(t2220))
    }

    @Test
    fun testDifferenceFormatting() {
        assertEquals("+1.2", formatDifference("820.0", "818.8"))
        assertEquals("-0.6", formatDifference("821.4", "822.0"))
        assertEquals("0.0", formatDifference("820.0", "820.0"))
        assertEquals("", formatDifference("", "820.0"))
        assertEquals("", formatDifference("820.0", ""))
    }
}
````

### `app/src/test/java/com/synoptic/logbook/ThemeModeTest.kt`

````kotlin
package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {

    @Test
    fun testLegacyThemeMigrationAndSavedResolution() {
        assertEquals(AppThemeMode.LIGHT, resolveThemeMode(null, legacyDarkTheme = false))
        assertEquals(AppThemeMode.GLASS_HUD, resolveThemeMode(null, legacyDarkTheme = true))
        assertEquals(AppThemeMode.SOFT_DARK, resolveThemeMode("soft_dark", legacyDarkTheme = false))
        assertEquals(AppThemeMode.LIGHT, resolveThemeMode("unknown_key", legacyDarkTheme = true))
    }
}
````

### `app/src/main/assets/tables/bar_reduction_table.csv`

````csv
Temp_Range_C,816,818,820,822,824,826,828,830,832,834,836,838,840,842,844,846,848,850,852,854,856,858,860,862,864,866
-21.9 - -21,1282,1300,1318,1337,1355,1373,1391,1409,1427,1444,1462,1480,1498,1515,1533,1551,1568,1585,1603,1620,1638,1655,1672,1689,1706,1723
-20.9 - -20.0,1281,1299,1317,1336,1354,1372,1390,1408,1426,1444,1462,1480,1498,1515,1533,1550,1568,1585,1603,1620,1638,1655,1672,1689,1707,1723
-19.9 - -19.0,1280,1298,1316,1335,1353,1371,1389,1407,1425,1443,1461,1479,1497,1515,1533,1550,1568,1585,1603,1621,1638,1655,1673,1690,1707,1724
-18.9 - -18.0,1278,1297,1315,1334,1352,1370,1388,1407,1425,1443,1461,1479,1497,1515,1532,1550,1568,1585,1603,1621,1638,1656,1673,1690,1708,1725
-17.9 - -17.0,1277,1296,1314,1333,1351,1369,1388,1406,1424,1442,1460,1478,1496,1514,1532,1550,1568,1585,1603,1621,1638,1656,1673,1691,1708,1726
-16.9 - -16.0,1276,1295,1313,1332,1350,1369,1387,1405,1423,1442,1460,1478,1496,1514,1532,1550,1568,1585,1603,1621,1639,1656,1674,1691,1709,1726
-15.9 - -15.0,1275,1293,1312,1331,1349,1368,1386,1405,1423,1441,1459,1478,1496,1514,1532,1550,1568,1585,1603,1621,1639,1656,1674,1692,1709,1727
-14.9 - -14.0,1273,1292,1311,1330,1348,1367,1385,1404,1422,1441,1459,1477,1495,1513,1532,1550,1568,1585,1603,1621,1639,1657,1674,1692,1710,1727
-13.9 - -13.0,1272,1291,1310,1329,1347,1366,1385,1403,1422,1440,1458,1477,1495,1513,1531,1549,1567,1585,1603,1621,1639,1657,1675,1693,1710,1728
-12.9 - -12.0,1271,1290,1309,1328,1346,1365,1384,1402,1421,1439,1458,1476,1495,1513,1531,1549,1567,1585,1604,1622,1639,1657,1675,1693,1711,1728
-11.9 - -11.0,1270,1289,1308,1327,1346,1364,1383,1402,1420,1439,1457,1476,1494,1513,1531,1549,1567,1585,1604,1622,1640,1658,1675,1693,1711,1729
-10.9 - -10.0,1269,1288,1307,1326,1345,1363,1382,1401,1420,1438,1457,1475,1494,1512,1531,1549,1567,1585,1604,1622,1640,1658,1676,1694,1712,1729
-9.9 - -9.0,1267,1287,1306,1325,1344,1363,1381,1400,1419,1438,1456,1475,1494,1512,1530,1549,1567,1585,1604,1622,1640,1658,1676,1694,1712,1730
-8.9 - -8.0,1266,1285,1305,1324,1343,1362,1381,1400,1418,1437,1456,1475,1493,1512,1530,1549,1567,1585,1604,1622,1640,1658,1676,1695,1713,1731
-7.9 - -7.0,1265,1284,1304,1323,1342,1361,1380,1399,1418,1437,1455,1474,1493,1511,1530,1549,1567,1585,1604,1622,1640,1659,1677,1695,1713,1731
-6.9 - -6.0,1264,1283,1302,1322,1341,1360,1379,1398,1417,1436,1455,1474,1493,1511,1530,1548,1567,1585,1604,1622,1641,1659,1677,1695,1714,1732
-5.9 - -5.0,1263,1282,1301,1321,1340,1359,1378,1397,1417,1436,1454,1473,1492,1511,1530,1548,1567,1585,1604,1622,1641,1659,1678,1696,1714,1732
-4.9 - -4.0,1261,1281,1300,1320,1339,1358,1378,1397,1416,1435,1454,1473,1492,1511,1529,1548,1567,1585,1604,1623,1641,1660,1678,1696,1714,1733
-3.9 - -3.0,1260,1280,1299,1319,1338,1358,1377,1396,1415,1434,1453,1472,1491,1510,1529,1548,1567,1585,1604,1623,1641,1660,1678,1697,1715,1733
-2.9 - -2.0,1259,1279,1298,1318,1337,1357,1376,1395,1415,1434,1453,1472,1491,1510,1529,1548,1567,1585,1604,1623,1642,1660,1679,1697,1715,1734
-1.9 - -1.0,1258,1278,1297,1317,1336,1356,1375,1395,1414,1433,1452,1472,1491,1510,1529,1548,1567,1585,1604,1623,1642,1660,1679,1697,1716,1734
-0.9 - -0.0,1257,1276,1296,1316,1335,1355,1375,1394,1413,1433,1452,1471,1490,1510,1529,1548,1567,1585,1604,1623,1642,1661,1679,1698,1716,1735
0.1 - 1.0,1255,1275,1295,1315,1335,1354,1374,1393,1413,1432,1452,1471,1490,1509,1528,1547,1567,1585,1604,1623,1642,1661,1680,1698,1717,1735
1.1 - 2.0,1254,1274,1294,1314,1334,1353,1373,1393,1412,1432,1451,1470,1489,1509,1528,1547,1566,1585,1604,1623,1642,1661,1680,1699,1717,1736
2.1 - 3.0,1253,1273,1293,1313,1333,1352,1372,1392,1411,1431,1451,1470,1489,1509,1528,1547,1566,1585,1605,1624,1643,1661,1680,1699,1718,1737
3.1 - 4.0,1252,1272,1292,1312,1332,1352,1371,1391,1411,1430,1450,1470,1489,1508,1528,1547,1566,1585,1605,1624,1643,1662,1681,1700,1718,1737
4.1 - 5.0,1251,1271,1291,1311,1331,1351,1371,1390,1410,1430,1450,1469,1489,1508,1528,1547,1566,1585,1605,1624,1643,1662,1681,1700,1719,1738
5.1 - 6.0,1249,1270,1290,1310,1330,1350,1369,1389,1409,1429,1449,1468,1488,1508,1527,1547,1566,1585,1605,1624,1643,1662,1681,1700,1719,1738
6.1 - 7.0,1248,1268,1289,1309,1329,1349,1369,1389,1409,1428,1449,1468,1488,1508,1527,1547,1566,1585,1605,1624,1644,1663,1682,1701,1720,1739
7.1 - 8.0,1247,1267,1288,1308,1328,1348,1368,1388,1408,1428,1448,1468,1488,1507,1527,1547,1566,1585,1605,1624,1644,1663,1682,1701,1720,1739
8.1 - 9.0,1246,1266,1287,1307,1327,1347,1368,1388,1408,1428,1448,1467,1487,1507,1527,1546,1566,1585,1605,1624,1644,1663,1682,1702,1721,1740
9.1 - 10.0,1245,1265,1286,1306,1326,1347,1367,1387,1407,1427,1447,1467,1487,1507,1527,1546,1566,1585,1605,1625,1644,1663,1683,1702,1721,1740
10.1 - 11.0,1243,1264,1284,1305,1325,1346,1366,1386,1406,1427,1447,1467,1487,1506,1526,1546,1566,1585,1605,1625,1644,1664,1683,1702,1722,1741
11.1 - 12.0,1242,1263,1283,1304,1324,1345,1365,1386,1406,1426,1446,1466,1486,1506,1526,1546,1566,1585,1605,1625,1645,1664,1683,1703,1722,1741
12.1 - 13.0,1241,1262,1282,1303,1324,1344,1364,1385,1405,1425,1446,1466,1486,1506,1526,1546,1566,1585,1605,1625,1645,1664,1684,1703,1723,1742
13.1 - 14.0,1240,1261,1281,1302,1323,1344,1364,1384,1405,1425,1445,1465,1486,1506,1526,1546,1566,1585,1605,1625,1645,1664,1684,1704,1723,1742
14.1 - 15.0,1238,1259,1280,1301,1322,1342,1363,1383,1404,1424,1445,1465,1485,1505,1525,1546,1566,1585,1605,1625,1645,1665,1684,1704,1724,1743
15.1 - 16.0,1237,1258,1279,1300,1321,1341,1362,1383,1403,1424,1444,1465,1485,1505,1525,1545,1565,1585,1605,1625,1645,1665,1685,1704,1724,1743
16.1 - 17.0,1236,1257,1278,1299,1320,1341,1361,1382,1403,1423,1444,1464,1484,1505,1525,1545,1565,1585,1606,1626,1645,1665,1685,1705,1725,1744
17.1 - 18.0,1235,1256,1277,1298,1319,1340,1361,1381,1402,1423,1443,1464,1484,1505,1525,1545,1565,1585,1606,1626,1646,1666,1685,1705,1725,1744
18.1 - 19.0,1234,1255,1276,1297,1318,1339,1360,1381,1401,1422,1443,1463,1484,1504,1525,1545,1565,1585,1606,1626,1646,1666,1686,1706,1726,1745
19.1 - 20.0,1232,1254,1275,1296,1317,1338,1359,1380,1401,1422,1442,1463,1483,1504,1524,1545,1565,1585,1606,1626,1646,1666,1686,1706,1726,1746
20.1 - 21.0,1231,1253,1274,1295,1316,1337,1358,1379,1400,1421,1442,1462,1483,1504,1524,1545,1565,1585,1606,1626,1646,1666,1687,1707,1726,1746
21.1 - 22.0,1230,1251,1273,1294,1315,1336,1357,1379,1399,1420,1441,1462,1483,1503,1524,1545,1565,1585,1606,1626,1646,1667,1687,1707,1727,1747
22.1 - 23.0,1229,1250,1272,1293,1314,1336,1357,1378,1399,1420,1441,1462,1482,1503,1524,1544,1565,1585,1606,1626,1647,1667,1687,1707,1727,1748
23.1 - 24.0,1228,1249,1271,1292,1313,1335,1356,1377,1398,1419,1440,1461,1482,1503,1524,1544,1565,1585,1606,1626,1647,1667,1688,1708,1728,1748
24.1 - 25.0,1226,1248,1270,1291,1313,1334,1355,1376,1398,1419,1440,1461,1482,1503,1523,1544,1565,1585,1606,1627,1647,1668,1688,1708,1728,1749
25.1 - 26.0,1225,1247,1269,1290,1312,1333,1354,1376,1397,1418,1439,1460,1481,1502,1523,1544,1565,1585,1606,1627,1647,1668,1688,1709,1729,1749
26.1 - 27.0,1224,1246,1267,1289,1311,1332,1354,1375,1396,1418,1439,1460,1481,1502,1523,1544,1565,1585,1606,1627,1648,1668,1689,1709,1729,1750
27.1 - 28.0,1223,1245,1266,1288,1310,1331,1353,1374,1396,1417,1438,1459,1481,1502,1523,1544,1565,1585,1606,1627,1648,1668,1689,1709,1730,1750
28.1 - 29.0,1222,1244,1265,1287,1309,1330,1352,1374,1395,1416,1438,1459,1480,1501,1523,1544,1565,1585,1606,1627,1648,1669,1689,1710,1730,1751
29.1 - 30.0,1220,1242,1264,1286,1308,1330,1351,1373,1394,1416,1437,1459,1480,1501,1522,1543,1565,1585,1606,1627,1648,1669,1690,1710,1731,1751
30.1 - 31.0,1219,1241,1263,1285,1307,1329,1351,1372,1394,1415,1437,1458,1480,1501,1522,1543,1564,1585,1607,1627,1648,1669,1690,1711,1731,1752
31.1 - 32.0,1218,1240,1262,1284,1306,1328,1350,1371,1393,1415,1436,1458,1479,1501,1522,1543,1564,1585,1607,1628,1649,1669,1690,1711,1732,1752
32.1 - 33.0,1217,1239,1261,1283,1305,1327,1349,1371,1393,1414,1436,1457,1479,1500,1522,1543,1564,1585,1607,1628,1649,1670,1691,1711,1732,1753
33.1 - 34.0,1216,1238,1260,1282,1304,1326,1348,1370,1392,1414,1435,1457,1479,1500,1522,1543,1564,1585,1607,1628,1649,1670,1691,1712,1733,1754
34.1 - 35.0,1214,1237,1259,1281,1303,1325,1347,1369,1391,1413,1435,1457,1478,1500,1521,1543,1564,1585,1607,1628,1649,1670,1691,1712,1733,1754
35.1 - 36.0,1213,1236,1258,1280,1302,1324,1347,1369,1391,1413,1434,1456,1478,1500,1521,1543,1564,1585,1607,1628,1649,1671,1692,1713,1734,1755
36.1 - 37.0,1212,1234,1257,1279,1301,1324,1346,1368,1390,1412,1434,1456,1478,1499,1521,1542,1564,1585,1607,1628,1650,1671,1692,1713,1734,1755
37.1 - 38.0,1211,1233,1256,1278,1301,1323,1345,1367,1389,1411,1433,1455,1477,1499,1521,1542,1564,1585,1607,1628,1650,1671,1692,1713,1735,1756
````

### `app/src/main/assets/tables/correction_table.csv`

````csv
For_SLP,18,19,20,21,22,23
0.1,0.9,1.0,1.0,1.0,1.1,1.1
0.2,1.8,1.9,2.0,2.1,2.2,2.3
0.3,2.7,2.9,3.0,3.1,3.3,3.5
0.4,3.6,3.8,4.0,4.2,4.4,4.6
0.5,4.5,4.7,5.0,5.3,5.5,5.7
0.6,5.4,5.7,6.0,6.3,6.6,6.9
0.7,6.3,6.7,7.0,7.3,7.7,8.1
0.8,7.2,7.6,8.0,8.4,8.8,9.2
0.9,8.1,8.5,9.0,9.5,9.9,10.3
1.0,9.0,9.5,10.0,10.5,11.0,11.5
1.1,9.9,10.5,11.0,11.5,12.1,12.7
1.2,10.8,11.4,12.0,12.6,13.2,13.8
1.3,11.7,12.3,13.0,13.7,14.3,14.9
1.4,12.6,13.3,14.0,14.7,15.4,16.1
1.5,13.5,14.3,15.0,15.7,16.5,17.3
1.6,14.4,15.2,16.0,16.8,17.6,18.4
1.7,15.3,16.1,17.0,17.9,18.7,19.5
1.8,16.2,17.1,18.0,18.9,19.8,20.7
1.9,17.1,18.1,19.0,19.9,20.9,21.9
2.0,18.0,19.0,20.0,21.0,22.0,23.0
````

### `app/src/main/assets/tables/dew_point_high.csv`

````csv
Dry Bulb,20.5,21,21.5,22,22.5,23,23.5,24,24.5,25,25.5,26,26.5,27,27.5,28,28.5,29,29.5,30
20.5,20.5,,,,,,,,,,,,,,,,,,,
21,20.3,21,,,,,,,,,,,,,,,,,,
21.5,20.1,20.8,21.5,,,,,,,,,,,,,,,,,
22,19.8,20.6,21.3,22,,,,,,,,,,,,,,,,
22.5,19.6,20.3,21.1,21.8,22.5,,,,,,,,,,,,,,,
23,19.4,20.1,20.9,21.6,22.3,23,,,,,,,,,,,,,,
23.5,19.1,19.9,20.6,21.4,22.1,22.8,23.5,,,,,,,,,,,,,
24,18.9,19.7,20.4,21.2,21.9,22.6,23.3,24,,,,,,,,,,,,
24.5,18.7,19.4,20.2,21,21.7,22.4,23.1,23.8,24.5,,,,,,,,,,,
25,18.4,19.2,20,20.7,21.5,22.2,22.9,23.6,24.3,25,,,,,,,,,,
25.5,18.2,19,19.8,20.5,21.3,22,22.7,23.4,24.1,24.8,25.5,,,,,,,,,
26,17.9,18.7,19.5,20.3,21.1,21.8,22.5,23.3,23.9,24.6,25.3,26,,,,,,,,
26.5,17.7,18.5,19.3,20.1,20.8,21.6,22.3,23.1,23.8,24.5,25.2,25.8,26.5,,,,,,,
27,17.4,18.2,19.1,19.9,20.6,21.4,22.1,22.9,23.6,24.3,25,25.7,26.3,27,,,,,,
27.5,17.1,18,18.8,19.6,20.4,21.2,21.9,22.7,23.4,24.1,24.8,25.5,26.2,26.8,27.5,,,,,
28,16.9,17.7,18.6,19.4,20.2,21,21.7,22.5,23.2,24.1,24.6,25.3,26,26.7,27.3,28,,,,
28.5,16.6,17.5,18.3,19.2,20,20.8,21.5,22.3,23,23.9,24.5,25.2,25.8,26.5,27.2,27.9,28.5,,,
29,16.3,17.2,18.1,18.9,19.7,20.5,21.3,22.1,23,23.7,24.3,25,25.7,26.4,27,27.7,28.4,29,,
29.5,16.1,17,17.8,18.7,19.5,20.3,21.1,21.9,22.8,23.6,24.1,24.8,25.5,16.2,26.9,27.5,28.2,28.9,29.5,
30,15.8,16.7,17.6,18.4,19.3,20.1,20.9,21.7,22.6,23.4,23.9,24.6,25.3,26,26.7,27.4,28.1,28.7,29.4,30
30.5,15.5,16.4,17.3,18.2,19,19.9,20.7,21.5,22.4,23.2,23.7,24.5,25.2,25.9,26.6,27.2,27.9,28.6,29.2,29.9
31,15.2,16.1,17.1,17.9,18.8,19.6,20.5,21.2,22.2,23,23.5,24.3,25,25.7,26.4,27.1,27.8,28.4,29.1,29.7
31.5,14.9,15.9,16.8,17.7,18.6,19.4,20.2,21.2,22,22.8,23.4,24.1,24.8,25.5,26.2,26.9,27.6,28.3,28.9,29.6
32,14.6,15.6,16.5,17.4,16.3,19.2,20.2,21,21.8,22.6,23.2,23.9,24.6,25.4,26.1,26.8,27.5,28.1,28.8,29.5
32.5,14.3,15.3,16.2,17.2,18.1,18.9,19.2,19.8,20.6,22.4,23,23.7,24.5,25.2,25.9,26.6,27.3,28,28.6,29.3
33,14,15,16,16.9,17.8,18.7,19.6,20.4,21.2,22,22.8,23.5,24.3,25,25.7,26.4,27.1,27.8,28.5,29.2
33.5,13.7,14.7,15.7,16.6,17.6,18.4,19.3,20.2,21,21.8,22.6,23.3,24.1,24.8,25.6,26.3,27,27.7,28.4,29
34,13.3,14.4,15.4,16.4,17.3,18.2,19.1,19.9,20.8,21.6,22.4,23.2,23.9,24.7,25.4,26.1,26.8,27.5,28.2,28.9
34.5,13,14.1,15.1,16.1,17,17.9,18.8,19.7,20.5,21.4,22.2,23,23.7,24.5,25.2,26,26.7,27.4,28.1,28.7
35,12.7,13.8,14.8,15.8,16.8,17.7,18.6,19.5,20.3,21.2,22,22.8,23.5,24.3,25.1,25.8,26.5,27.2,27.9,28.6
35.5,12.3,13.4,14.5,15.5,16.5,17.4,18.4,19.2,20.1,20.9,21.8,22.6,23.4,24.1,24.9,25.6,26.3,27.1,27.8,28.4
36,12,13.1,14.2,15.2,16.2,17.2,18.1,19,19.9,20.7,21.6,22.4,23.2,23.9,24.7,25.4,26.2,26.9,27.6,28.3
36.5,11.6,12.8,13.9,14.9,15.9,16.9,17.9,18.8,19.6,20.5,21.3,22.2,23,23.8,24.5,25.3,26,26.7,27.5,28.1
37,11.3,12.4,13.6,14.6,15.7,16.6,17.6,18.5,19.4,20.3,21.1,22,22.8,23.6,24.3,25.1,25.8,26.6,27.3,28
37.5,10.9,12.1,13.2,14.3,15.4,16.4,17.3,18.3,19.2,20.1,20.9,21.8,22.6,23.4,24.2,24.9,25.7,26.4,27.1,27.8
38,10.5,11.7,12.9,14,15.1,16.1,17.1,18,18.9,19.8,,,,,,,,,,
38.5,10.1,11.4,12.6,13.7,14.8,15.8,16.8,17.8,18.7,19.6,,,,,,,,,,
39,9.7,11,12.2,13.4,14.5,15.5,16.5,17.5,18.5,19.4,,,,,,,,,,
39.5,9.3,10.6,11.8,13,14.2,15.2,16.3,17.2,18.2,19.1,,,,,,,,,,
40,8.9,10.2,11.5,12.7,13.8,14.9,16,17,18,18.9,,,,,,,,,,
40.5,8.5,9.9,11.1,12.4,13.5,14.6,15.7,16.7,17.7,18.7,,,,,,,,,,
41,8,9.4,10.8,12,13.2,14.3,15.4,16.4,17.4,18.4,,,,,,,,,,
41.5,7.6,9,10.4,11.7,12.9,14,15.1,16.2,17.2,18.2,,,,,,,,,,
42,7.1,8.6,10,11.3,12.5,13.7,14.8,15.9,16.9,17.9,,,,,,,,,,
42.5,6.7,8.2,9.6,10.9,12.2,13.4,14.5,15.6,16.6,17.6,,,,,,,,,,
43,6.2,7.7,9.2,10.5,11.8,13,14.2,15.3,16.4,17.4,,,,,,,,,,
43.5,5.7,7.3,8.7,10.1,11.5,12.7,13.9,15,16.1,17.1,,,,,,,,,,
44,5.1,6.8,8.3,9.7,11.1,12.4,13.6,14.7,15.8,16.9,,,,,,,,,,
44.5,,,,,,,,,,,,,,,,,,,,
````

### `app/src/main/assets/tables/dew_point_table.csv`

````csv
Dry Bulb,wet bult,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
,-15.0,-14.8,-14.6,-14.4,-14.2,-14.0,-13.8,-13.6,-13.4,-13.2,-13.0,-12.8,-12.6,-12.4,-12.2,-12.0,-11.8,-11.6,-11.4,-11.2,-11.0,-10.8,-10.6,-10.4,-10.2,-10.0,-9.8,-9.6,-9.4,-9.2,-9.0,-8.8,-8.6,-8.4,-8.2,-8.0,-7.8,-7.6,-7.4,-7.2,-7.0,-6.8,-6.6,-6.4,-6.2,-6.0,-5.8,-5.6,-5.4,-5.2,-5.0,-4.8,-4.6,-4.4,-4.2,-4.0,-3.8,-3.6,-3.4,-3.2,-3.0,-2.8,-2.6,-2.4,-2.2,-2.0,-1.8,-1.6,-1.4,-1.2,-1.0,-0.8,-0.6,-0.4,-0.2,0.0,0.2,0.4,0.6,0.8,1.0,1.2,1.4,1.6,1.8,2.0,2.2,2.4,2.6,2.8,3.0,3.2,3.4,3.6,3.8,4.0,4.2,4.4,4.6,4.8,5.0,5.2,5.4,5.6,5.8,6.0,6.2,6.4,6.6,6.8,7.0,7.2,7.4,7.6,7.8,8.0,8.2,8.4,8.6,8.8,9.0,9.2,9.4,9.6,9.8,10.0,10.2,10.4,10.6,10.8,11.0,11.2,11.4,11.6,11.8,12.0,12.2,12.4,12.6,12.8,13.0,13.2,13.4,13.6,13.8,14.0,14.2,14.4,14.6,14.8,15.0,15.2,15.4,15.6,15.8,16.0,16.2,16.4,16.6,16.8,17.0,17.2,17.4,17.6,17.8,18.0,18.2,18.4,18.6,18.8,19.0,19.2,19.4,19.6,19.8,20.0
-15.0,-15.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.8,-15.8,-14.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.6,-16.6,-15.6,-14.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.4,-17.4,-16.3,-15.3,-14.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.2,-18.4,-17.2,-16.1,-15.1,-14.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.0,-19.4,-18.1,-17.0,-15.9,-14.9,-14.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.8,-20.5,-19.1,-17.9,-16.7,-15.7,-14.7,-13.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.6,-21.8,-20.2,-18.8,-17.6,-16.5,-15.4,-14.5,-13.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.4,-23.2,-21.4,-19.9,-18.5,-17.3,-16.2,-15.2,-14.3,-13.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.2,-24.8,-22.8,-21.1,-19.6,-18.3,-17.1,-16.0,-15.0,-14.1,-13.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.0,-26.7,-24.3,-22.4,-20.7,-19.3,-18.0,-16.8,-15.7,-14.8,-13.9,-13.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.8,-29.0,-26.2,-23.9,-22.0,-20.4,-19.0,-17.7,-16.6,-15.5,-14.5,-13.6,-12.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.6,-32.0,-28.3,-25.6,-23.5,-21.6,-20.1,-18.7,-17.4,-16.3,-15.3,-14.3,-13.4,-12.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.4,-36.2,-31.1,-27.7,-25.1,-23.0,-21.3,-19.7,-18.4,-17.2,-16.0,-15.0,-14.1,-13.2,-12.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.2,-43.7,-34.9,-30.2,-27.1,-24.6,-22.6,-20.9,-19.4,-18.1,-16.9,-15.8,-14.8,-13.9,-13.0,-12.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.0,,-41.0,-33.7,-29.5,-26.5,-24.1,-22.2,-20.5,-19.1,-17.8,-16.6,-15.5,-14.6,-13.7,-12.8,-12.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.8,,-83.1,-38.9,-32.6,-28.7,-25.9,-23.6,-21.8,-20.2,-18.8,-17.5,-16.3,-15.3,-14.3,-13.4,-12.6,-11.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.6,,,-51.6,-37.1,-31.6,-28.0,-25.3,-23.2,-21.4,-19.8,-18.4,-17.2,-16.1,-15.0,-14.1,-13.2,-12.4,-11.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.4,,,,-46.0,-35.6,-30.7,-27.4,-24.8,-22.7,-21.0,-19.5,-18.1,-16.9,-15.8,-14.8,-13.9,-13.0,-12.2,-11.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.2,,,,,-42.5,-34.3,-29.8,-26.7,-24.3,-22.3,-20.6,-19.1,-17.8,-16.6,-15.5,-14.6,-13.6,-12.8,-12.0,-11.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.0,,,,,,-40.0,-33.1,-29.0,-26.1,-23.8,-21.9,-20.2,-18.8,-17.5,-16.3,-15.3,-14.3,-13.4,-12.6,-11.8,-11.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.8,,,,,,-57.4,-37.9,-32.0,-28.3,-25.5,-23.3,-21.4,-19.9,-18.5,-17.2,-16.1,-15.0,-14.1,-13.2,-12.3,-11.6,-10.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.6,,,,,,,-48.2,-36.2,-31.0,-27.5,-24.9,-22.8,-21.0,-19.5,-18.1,-16.9,-15.8,-14.8,-13.8,-12.9,-12.1,-11.3,-10.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.4,,,,,,,,-43.8,-34.7,-30.1,-26.9,-24.4,-22.3,-20.6,-19.1,-17.8,-16.6,-15.5,-14.5,-13.6,-12.7,-11.9,-11.1,-10.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.2,,,,,,,,,-40.8,-33.4,-29.2,-26.2,-23.8,-21.9,-20.2,-18.8,-17.5,-16.3,-15.2,-14.2,-13.3,-12.5,-11.7,-10.9,-10.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.0,,,,,,,,,-68.5,-38.5,-32.2,-28.4,-25.6,-23.3,-21.4,-19.8,-18.4,-17.2,-16.0,-15.0,-14.0,-13.1,-12.3,-11.5,-10.7,-10.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.8,,,,,,,,,,-50.1,-36.6,-31.2,-27.6,-25.0,-22.8,-21.0,-19.5,-18.1,-16.8,-15.7,-14.7,-13.7,-12.9,-12.0,-11.2,-10.5,-9.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.6,,,,,,,,,,,-44.7,-35.0,-30.2,-26.9,-24.4,-22.3,-20.6,-19.1,-17.7,-16.5,-15.4,-14.4,-13.5,-12.6,-11.8,-11.0,-10.3,-9.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.4,,,,,,,,,,,,-41.3,-33.6,-29.3,-26.2,-23.8,-21.9,-20.2,-18.7,-17.4,-16.2,-15.1,-14.1,-13.2,-12.4,-11.6,-10.8,-10.1,-9.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.2,,,,,,,,,,,,,-38.8,-32.3,-28.4,-25.6,-23.3,-21.4,-19.8,-18.3,-17.1,-15.9,-14.9,-13.9,-13.0,-12.1,-11.3,-10.6,-9.9,-9.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.0,,,,,,,,,,,,,-51.2,-36.7,-31.2,-27.6,-24.9,-22.8,-20.9,-19.4,-18.0,-16.7,-15.6,-14.6,-13.6,-12.7,-11.9,-11.1,-10.4,-9.7,-9.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.8,,,,,,,,,,,,,,-45.1,-35.0,-30.2,-26.8,-24.3,-22.2,-20.5,-19.0,-17.6,-16.4,-15.3,-14.3,-13.4,-12.5,-11.7,-10.9,-10.2,-9.5,-8.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.6,,,,,,,,,,,,,,,-41.4,-33.6,-29.2,-26.1,-23.7,-21.7,-20.1,-18.6,-17.3,-16.1,-15.0,-14.0,-13.1,-12.2,-11.4,-10.7,-9.9,-9.3,-8.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.4,,,,,,,,,,,,,,,,-38.7,-32.3,-28.3,-25.4,-23.2,-21.3,-19.6,-18.2,-16.9,-15.8,-14.7,-13.7,-12.8,-12.0,-11.2,-10.4,-9.7,-9.1,-8.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.2,,,,,,,,,,,,,,,,-51.1,-36.6,-31.1,-27.5,-24.8,-22.6,-20.8,-19.2,-17.8,-16.6,-15.5,-14.4,-13.5,-12.6,-11.7,-11.0,-10.2,-9.5,-8.8,-8.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.0,,,,,,,,,,,,,,,,,-44.8,-34.8,-30.0,-26.7,-24.2,-22.1,-20.3,-18.8,-17.5,-16.3,-15.1,-14.1,-13.2,-12.3,-11.5,-10.7,-10.0,-9.3,-8.6,-8.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.8,,,,,,,,,,,,,,,,,,-41.1,-33.3,-29.0,-25.9,-23.5,-21.6,-19.9,-18.4,-17.1,-15.9,-14.8,-13.8,-12.9,-12.1,-11.3,-10.5,-9.8,-9.1,-8.4,-7.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.6,,,,,,,,,,,,,,,,,,,-38.4,-32.0,-28.1,-25.2,-23.0,-21.1,-19.5,-18.0,-16.7,-15.6,-14.5,-13.6,-12.7,-11.8,-11.0,-10.3,-9.5,-8.9,-8.2,-7.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.4,,,,,,,,,,,,,,,,,,,-49.7,-36.2,-30.8,-27.2,-24.6,-22.4,-20.6,-19.0,-17.6,-16.4,-15.3,-14.2,-13.3,-12.4,-11.6,-10.8,-10.0,-9.3,-8.7,-8.0,-7.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.2,,,,,,,,,,,,,,,,,,,,-43.9,-34.4,-29.7,-26.4,-23.9,-21.9,-20.1,-18.6,-17.3,-16.0,-14.9,-13.9,-13.0,-12.1,-11.3,-10.5,-9.8,-9.1,-8.4,-7.8,-7.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.0,,,,,,,,,,,,,,,,,,,,,-40.3,-32.9,-28.7,-25.7,-23.3,-21.3,-19.7,-18.2,-16.9,-15.7,-14.6,-13.6,-12.7,-11.9,-11.1,-10.3,-9.6,-8.9,-8.2,-7.6,-7.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.8,,,,,,,,,,,,,,,,,,,,,-60.7,-37.7,-31.6,-27.7,-24.9,-22.7,-20.8,-19.2,-17.8,-16.5,-15.4,-14.3,-13.3,-12.4,-11.6,-10.8,-10.0,-9.3,-8.7,-8.0,-7.4,-6.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.6,,,,,,,,,,,,,,,,,,,,,,-47.6,-35.6,-30.3,-26.9,-24.2,-22.1,-20.3,-18.8,-17.4,-16.2,-15.0,-14.0,-13.1,-12.2,-11.3,-10.6,-9.8,-9.1,-8.4,-7.8,-7.2,-6.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.4,,,,,,,,,,,,,,,,,,,,,,,-42.5,-33.8,-29.2,-26.1,-23.6,-21.6,-19.8,-18.3,-17.0,-15.8,-14.7,-13.7,-12.8,-11.9,-11.1,-10.3,-9.6,-8.9,-8.2,-7.6,-7.0,-6.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.2,,,,,,,,,,,,,,,,,,,,,,,,-39.2,-32.3,-28.2,-25.3,-23.0,-21.0,-19.4,-17.9,-16.6,-15.4,-14.4,-13.4,-12.5,-11.6,-10.8,-10.1,-9.3,-8.7,-8.0,-7.4,-6.8,-6.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.0,,,,,,,,,,,,,,,,,,,,,,,,-53.2,-36.7,-31.0,-27.3,-24.5,-22.3,-20.5,-18.9,-17.5,-16.3,-15.1,-14.1,-13.1,-12.2,-11.3,-10.6,-9.8,-9.1,-8.4,-7.8,-7.2,-6.6,-6.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.8,,,,,,,,,,,,,,,,,,,,,,,,,-45.1,-34.7,-29.8,-26.4,-23.8,-21.8,-20.0,-18.5,-17.1,-15.9,-14.8,-13.7,-12.8,-11.9,-11.1,-10.3,-9.6,-8.9,-8.2,-7.6,-7.0,-6.4,-5.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.6,,,,,,,,,,,,,,,,,,,,,,,,,,-40.8,-33.0,-28.7,-25.6,-23.2,-21.2,-19.5,-18.0,-16.7,-15.5,-14.4,-13.4,-12.5,-11.6,-10.8,-10.0,-9.3,-8.6,-8.0,-7.3,-6.7,-6.2,-5.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.4,,,,,,,,,,,,,,,,,,,,,,,,,,-70.9,-37.9,-31.6,-27.7,-24.8,-22.5,-20.6,-19.0,-17.6,-16.3,-15.1,-14.1,-13.1,-12.2,-11.3,-10.5,-9.8,-9.1,-8.4,-7.7,-7.1,-6.5,-6.0,-5.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.2,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.2,-35.6,-30.2,-26.7,-24.1,-21.9,-20.1,-18.6,-17.2,-15.9,-14.8,-13.8,-12.8,-11.9,-11.1,-10.3,-9.5,-8.8,-8.2,-7.5,-6.9,-6.3,-5.8,-5.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.5,-33.7,-29.1,-25.9,-23.4,-21.3,-19.6,-18.1,-16.8,-15.6,-14.4,-13.4,-12.5,-11.6,-10.8,-10.0,-9.3,-8.6,-7.9,-7.3,-6.7,-6.1,-5.5,-5.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.0,-32.1,-28.0,-25.0,-22.7,-20.8,-19.1,-17.7,-16.4,-15.2,-14.1,-13.1,-12.2,-11.3,-10.5,-9.8,-9.0,-8.4,-7.7,-7.1,-6.5,-5.9,-5.3,-4.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-52.2,-36.4,-30.7,-27.0,-24.3,-22.1,-20.2,-18.6,-17.2,-16.0,-14.8,-13.8,-12.8,-11.9,-11.0,-10.3,-9.5,-8.8,-8.1,-7.5,-6.9,-6.3,-5.7,-5.1,-4.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.3,-34.3,-29.4,-26.1,-23.5,-21.4,-19.7,-18.2,-16.8,-15.6,-14.4,-13.4,-12.5,-11.6,-10.8,-10.0,-9.2,-8.5,-7.9,-7.2,-6.6,-6.0,-5.5,-4.9,-4.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.0,-32.5,-28.3,-25.2,-22.8,-20.9,-19.2,-17.7,-16.4,-15.2,-14.1,-13.1,-12.2,-11.3,-10.5,-9.7,-9.0,-8.3,-7.6,-7.0,-6.4,-5.8,-5.3,-4.7,-4.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-58.3,-37.1,-31.0,-27.2,-24.4,-22.2,-20.3,-18.7,-17.2,-16.0,-14.8,-13.7,-12.8,-11.9,-11.0,-10.2,-9.4,-8.7,-8.0,-7.4,-6.8,-6.2,-5.6,-5.1,-4.5,-4.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.0,-34.8,-29.7,-26.2,-23.6,-21.5,-19.7,-18.2,-16.8,-15.6,-14.4,-13.4,-12.4,-11.5,-10.7,-9.9,-9.2,-8.5,-7.8,-7.2,-6.5,-6.0,-5.4,-4.8,-4.3,-3.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.0,-32.9,-28.5,-25.3,-22.9,-20.9,-19.2,-17.7,-16.4,-15.2,-14.1,-13.1,-12.1,-11.2,-10.4,-9.6,-8.9,-8.2,-7.6,-6.9,-6.3,-5.7,-5.2,-4.6,-4.1,-3.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-96.4,-37.7,-31.3,-27.4,-24.5,-22.2,-20.3,-18.7,-17.2,-15.9,-14.8,-13.7,-12.7,-11.8,-10.9,-10.1,-9.4,-8.7,-8.0,-7.3,-6.7,-6.1,-5.5,-5.0,-4.4,-3.9,-3.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.6,-35.2,-29.9,-26.3,-23.7,-21.5,-19.7,-18.2,-16.8,-15.5,-14.4,-13.3,-12.4,-11.5,-10.6,-9.9,-9.1,-8.4,-7.7,-7.1,-6.5,-5.9,-5.3,-4.7,-4.2,-3.7,-3.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.7,-33.2,-28.6,-25.4,-22.9,-20.9,-19.2,-17.7,-16.3,-15.1,-14.0,-13.0,-12.0,-11.2,-10.3,-9.6,-8.8,-8.1,-7.5,-6.8,-6.2,-5.6,-5.1,-4.5,-4.0,-3.5,-3.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.1,-31.5,-27.4,-24.5,-22.2,-20.3,-18.6,-17.2,-15.9,-14.7,-13.6,-12.6,-11.7,-10.9,-10.1,-9.3,-8.6,-7.9,-7.2,-6.6,-6.0,-5.4,-4.9,-4.3,-3.8,-3.3,-2.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-49.0,-35.5,-30.0,-26.4,-23.7,-21.5,-19.7,-18.1,-16.7,-15.5,-14.3,-13.3,-12.3,-11.4,-10.6,-9.8,-9.0,-8.3,-7.6,-7.0,-6.4,-5.8,-5.2,-4.6,-4.1,-3.6,-3.1,-2.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.3,-33.3,-28.7,-25.4,-22.9,-20.9,-19.1,-17.6,-16.3,-15.0,-13.9,-12.9,-12.0,-11.1,-10.3,-9.5,-8.7,-8.0,-7.4,-6.7,-6.1,-5.5,-5.0,-4.4,-3.9,-3.4,-2.9,-2.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.4,-31.5,-27.5,-24.5,-22.2,-20.2,-18.6,-17.1,-15.8,-14.6,-13.6,-12.6,-11.6,-10.8,-10.0,-9.2,-8.5,-7.8,-7.1,-6.5,-5.9,-5.3,-4.7,-4.2,-3.7,-3.2,-2.7,-2.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-50.0,-35.6,-30.0,-26.4,-23.7,-21.5,-19.6,-18.0,-16.6,-15.4,-14.2,-13.2,-12.2,-11.3,-10.5,-9.7,-8.9,-8.2,-7.5,-6.9,-6.2,-5.6,-5.1,-4.5,-4.0,-3.5,-3.0,-2.5,-2.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.6,-33.4,-28.6,-25.4,-22.9,-20.8,-19.1,-17.5,-16.2,-15.0,-13.8,-12.8,-11.9,-11.0,-10.1,-9.4,-8.6,-7.9,-7.2,-6.6,-6.0,-5.4,-4.8,-4.3,-3.8,-3.3,-2.8,-2.3,-1.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.5,-31.5,-27.4,-24.5,-22.1,-20.2,-18.5,-17.0,-15.7,-14.5,-13.5,-12.5,-11.5,-10.7,-9.8,-9.1,-8.3,-7.6,-7.0,-6.4,-5.7,-5.2,-4.6,-4.1,-3.5,-3.0,-2.5,-2.1,-1.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-50.2,-35.6,-29.9,-26.3,-23.6,-21.4,-19.5,-17.9,-16.5,-15.3,-14.1,-13.1,-12.1,-11.2,-10.3,-9.5,-8.8,-8.1,-7.4,-6.7,-6.1,-5.5,-4.9,-4.4,-3.8,-3.3,-2.8,-2.3,-1.9,-1.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.5,-33.3,-28.5,-25.3,-22.8,-20.7,-18.9,-17.4,-16.1,-14.8,-13.7,-12.7,-11.7,-10.8,-10.0,-9.2,-8.5,-7.8,-7.1,-6.5,-5.9,-5.3,-4.7,-4.1,-3.6,-3.1,-2.6,-2.1,-1.7,-1.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.3,-31.4,-27.3,-24.3,-22.0,-20.0,-18.4,-16.9,-15.6,-14.4,-13.3,-12.3,-11.4,-10.5,-9.7,-8.9,-8.2,-7.5,-6.8,-6.2,-5.6,-5.0,-4.5,-3.9,-3.4,-2.9,-2.4,-1.9,-1.5,-1.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-49.8,-35.4,-29.8,-26.2,-23.4,-21.2,-19.4,-17.8,-16.4,-15.1,-14.0,-12.9,-12.0,-11.0,-10.2,-9.4,-8.6,-7.9,-7.2,-6.6,-6.0,-5.4,-4.8,-4.2,-3.7,-3.2,-2.7,-2.2,-1.7,-1.3,-0.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.2,-33.1,-28.4,-25.1,-22.6,-20.5,-18.8,-17.3,-15.9,-14.7,-13.6,-12.5,-11.6,-10.7,-9.9,-9.1,-8.3,-7.6,-7.0,-6.3,-5.7,-5.1,-4.5,-4.0,-3.5,-3.0,-2.5,-2.0,-1.5,-1.1,-0.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.0,-31.2,-27.1,-24.2,-21.8,-19.9,-18.2,-16.7,-15.4,-14.3,-13.2,-12.2,-11.2,-10.4,-9.5,-8.8,-8.0,-7.4,-6.7,-6.1,-5.5,-4.9,-4.3,-3.8,-3.2,-2.7,-2.2,-1.8,-1.3,-0.8,-0.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.6,-35.0,-29.5,-26.0,-23.3,-21.1,-19.2,-17.6,-16.2,-15.0,-13.8,-12.8,-11.8,-10.9,-10.0,-9.2,-8.5,-7.8,-7.1,-6.4,-5.8,-5.2,-4.6,-4.1,-3.5,-3.0,-2.5,-2.0,-1.6,-1.1,-0.6,-0.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.5,-32.7,-28.1,-24.9,-22.4,-20.4,-18.6,-17.1,-15.7,-14.5,-13.4,-12.4,-11.4,-10.5,-9.7,-8.9,-8.2,-7.5,-6.8,-6.2,-5.5,-5.0,-4.4,-3.8,-3.3,-2.8,-2.3,-1.8,-1.3,-0.9,-0.4,0.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.5,-30.8,-26.8,-23.9,-21.6,-19.7,-18.0,-16.6,-15.3,-14.1,-13.0,-12.0,-11.1,-10.2,-9.4,-8.6,-7.9,-7.2,-6.5,-5.9,-5.3,-4.7,-4.1,-3.6,-3.1,-2.6,-2.1,-1.6,-1.1,-0.7,-0.3,0.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.1,-34.6,-29.2,-25.7,-23.0,-20.8,-19.0,-17.4,-16.0,-14.8,-13.6,-12.6,-11.6,-10.7,-9.9,-9.1,-8.3,-7.6,-6.9,-6.3,-5.6,-5.0,-4.5,-3.9,-3.4,-2.8,-2.3,-1.9,-1.4,-0.9,-0.5,-0.1,0.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.6,-32.3,-27.8,-24.6,-22.2,-20.1,-18.4,-16.9,-15.5,-14.3,-13.2,-12.2,-11.3,-10.4,-9.5,-8.7,-8.0,-7.3,-6.6,-6.0,-5.4,-4.8,-4.2,-3.7,-3.1,-2.6,-2.1,-1.6,-1.2,-0.8,-0.3,0.1,0.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-66.1,-36.8,-30.4,-26.5,-23.6,-21.4,-19.4,-17.8,-16.3,-15.1,-13.9,-12.8,-11.8,-10.9,-10.0,-9.2,-8.4,-7.7,-7.0,-6.3,-5.7,-5.1,-4.5,-4.0,-3.4,-2.9,-2.4,-1.9,-1.4,-1.0,-0.6,-0.2,0.3,0.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-45.3,-34.0,-28.8,-25.4,-22.7,-20.6,-18.8,-17.2,-15.8,-14.6,-13.4,-12.4,-11.4,-10.5,-9.7,-8.9,-8.1,-7.4,-6.7,-6.1,-5.4,-4.8,-4.3,-3.7,-3.2,-2.7,-2.2,-1.7,-1.3,-0.9,-0.4,0.0,0.5,1.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.5,-31.8,-27.4,-24.3,-21.9,-19.9,-18.2,-16.7,-15.3,-14.1,-13.0,-12.0,-11.0,-10.2,-9.3,-8.5,-7.8,-7.1,-6.4,-5.8,-5.2,-4.6,-4.0,-3.5,-2.9,-2.4,-1.9,-1.6,-1.1,-0.7,-0.2,0.2,0.7,1.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-55.2,-35.9,-29.9,-26.1,-23.3,-21.1,-19.2,-17.5,-16.1,-14.8,-13.7,-12.6,-11.6,-10.7,-9.8,-9.0,-8.2,-7.5,-6.8,-6.1,-5.5,-4.9,-4.3,-3.8,-3.2,-2.7,-2.2,-1.9,-1.4,-0.9,-0.5,0.0,0.4,0.9,1.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.3,-33.3,-28.3,-25.0,-22.4,-20.3,-18.5,-17.0,-15.6,-14.3,-13.2,-12.2,-11.2,-10.3,-9.5,-8.7,-7.9,-7.2,-6.5,-5.9,-5.2,-4.6,-4.1,-3.5,-3.0,-2.5,-2.2,-1.7,-1.2,-0.7,-0.3,0.2,0.7,1.1,1.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.3,-31.1,-26.9,-23.9,-21.5,-19.6,-17.9,-16.4,-15.1,-13.9,-12.8,-11.8,-10.8,-9.9,-9.1,-8.3,-7.6,-6.9,-6.2,-5.6,-5.0,-4.4,-3.8,-3.3,-2.7,-2.5,-2.0,-1.5,-1.0,-0.5,-0.1,0.4,0.9,1.3,1.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-49.8,-35.0,-29.3,-25.7,-22.9,-20.7,-18.9,-17.3,-15.8,-14.6,-13.4,-12.3,-11.4,-10.4,-9.6,-8.8,-8.0,-7.3,-6.6,-5.9,-5.3,-4.7,-4.1,-3.6,-3.0,-2.8,-2.3,-1.8,-1.3,-0.8,-0.4,0.1,0.6,1.1,1.5,2.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.4,-32.5,-27.8,-24.5,-22.0,-20.0,-18.2,-16.7,-15.3,-14.1,-13.0,-11.9,-11.0,-10.1,-9.2,-8.5,-7.7,-7.0,-6.3,-5.7,-5.0,-4.4,-3.9,-3.3,-3.1,-2.6,-2.1,-1.6,-1.1,-0.6,-0.2,0.3,0.8,1.3,1.7,2.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.0,-30.4,-26.4,-23.5,-21.2,-19.2,-17.6,-16.1,-14.8,-13.6,-12.5,-11.5,-10.6,-9.7,-8.9,-8.1,-7.4,-6.7,-6.0,-5.4,-4.8,-4.2,-3.6,-3.4,-2.9,-2.3,-1.8,-1.4,-0.9,-0.4,0.0,0.5,1.0,1.5,1.9,2.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.0,-34.0,-28.7,-25.2,-22.5,-20.4,-18.5,-16.9,-15.5,-14.3,-13.1,-12.1,-11.1,-10.2,-9.4,-8.6,-7.8,-7.1,-6.4,-5.7,-5.1,-4.5,-3.9,-3.7,-3.2,-2.6,-2.1,-1.6,-1.1,-0.7,-0.2,0.3,0.7,1.2,1.7,2.1,2.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.5,-31.6,-27.2,-24.1,-21.6,-19.6,-17.9,-16.4,-15.0,-13.8,-12.7,-11.7,-10.7,-9.8,-9.0,-8.2,-7.5,-6.8,-6.1,-5.4,-4.8,-4.2,-4.1,-3.5,-3.0,-2.4,-1.9,-1.4,-0.9,-0.5,0.0,0.5,1.0,1.4,1.9,2.3,2.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-55.4,-35.7,-29.7,-25.8,-23.0,-20.8,-18.9,-17.2,-15.8,-14.5,-13.3,-12.2,-11.3,-10.3,-9.5,-8.6,-7.9,-7.1,-6.4,-5.8,-5.1,-4.5,-4.4,-3.8,-3.3,-2.7,-2.2,-1.7,-1.2,-0.7,-0.3,0.2,0.7,1.2,1.6,2.1,2.6,3.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.9,-32.9,-28.0,-24.6,-22.1,-19.9,-18.2,-16.6,-15.2,-14.0,-12.9,-11.8,-10.8,-9.9,-9.1,-8.3,-7.5,-6.8,-6.1,-5.5,-4.9,-4.8,-4.2,-3.6,-3.0,-2.5,-2.0,-1.5,-1.0,-0.5,-0.1,0.4,0.9,1.4,1.9,2.3,2.8,3.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.7,-30.7,-26.5,-23.5,-21.2,-19.2,-17.5,-16.0,-14.7,-13.5,-12.4,-11.4,-10.4,-9.6,-8.7,-8.0,-7.2,-6.5,-5.8,-5.2,-5.1,-4.5,-3.9,-3.4,-2.8,-2.3,-1.8,-1.3,-0.8,-0.3,0.1,0.6,1.1,1.6,2.1,2.5,3.0,3.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.0,-34.4,-28.8,-25.2,-22.5,-20.3,-18.5,-16.9,-15.4,-14.2,-13.0,-11.9,-11.0,-10.1,-9.2,-8.4,-7.6,-6.9,-6.2,-5.5,-5.5,-4.9,-4.3,-3.7,-3.1,-2.6,-2.1,-1.6,-1.1,-0.6,-0.1,0.4,0.9,1.3,1.8,2.3,2.7,3.2,3.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.2,-31.8,-27.2,-24.0,-21.6,-19.5,-17.8,-16.2,-14.9,-13.7,-12.5,-11.5,-10.6,-9.7,-8.8,-8.0,-7.3,-6.6,-5.9,-5.9,-5.2,-4.6,-4.0,-3.4,-2.9,-2.4,-1.8,-1.3,-0.9,-0.4,0.1,0.6,1.1,1.6,2.0,2.5,2.9,3.4,3.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-61.0,-36.0,-29.7,-25.8,-23.0,-20.7,-18.8,-17.1,-15.6,-14.3,-13.2,-12.1,-11.1,-10.2,-9.3,-8.5,-7.7,-7.0,-6.3,-6.3,-5.6,-5.0,-4.4,-3.8,-3.2,-2.7,-2.1,-1.6,-1.1,-0.6,-0.2,0.3,0.8,1.3,1.8,2.2,2.7,3.1,3.6,4.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.6,-33.0,-28.0,-24.6,-22.0,-19.8,-18.0,-16.5,-15.1,-13.8,-12.7,-11.6,-10.7,-9.8,-8.9,-8.1,-7.3,-6.6,-6.7,-6.0,-5.4,-4.7,-4.1,-3.5,-3.0,-2.4,-1.9,-1.4,-0.9,-0.4,0.0,0.5,1.0,1.5,2.0,2.4,2.9,3.3,3.8,4.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.9,-30.7,-26.5,-23.4,-21.0,-19.0,-17.4,-15.9,-14.5,-13.3,-12.2,-11.2,-10.3,-9.4,-8.5,-7.8,-7.0,-7.1,-6.4,-5.7,-5.1,-4.5,-3.9,-3.3,-2.7,-2.2,-1.7,-1.2,-0.7,-0.2,0.3,0.8,1.3,1.7,2.2,2.7,3.1,3.5,4.0,4.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.6,-34.4,-28.8,-25.1,-22.4,-20.2,-18.3,-16.7,-15.3,-14.0,-12.8,-11.8,-10.8,-9.8,-9.0,-8.2,-7.4,-7.6,-6.8,-6.1,-5.5,-4.8,-4.2,-3.6,-3.0,-2.5,-2.0,-1.5,-1.0,-0.5,0.0,0.5,1.0,1.5,2.0,2.4,2.9,3.3,3.7,4.2,4.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.3,-31.7,-27.1,-23.9,-21.4,-19.3,-17.6,-16.1,-14.7,-13.5,-12.3,-11.3,-10.3,-9.5,-8.6,-7.8,-8.0,-7.3,-6.5,-5.9,-5.2,-4.6,-3.9,-3.4,-2.8,-2.3,-1.7,-1.2,-0.7,-0.3,0.2,0.7,1.2,1.7,2.2,2.6,3.1,3.5,4.0,4.4,4.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-61.2,-35.9,-29.6,-25.7,-22.8,-20.5,-18.6,-16.9,-15.4,-14.1,-13.0,-11.9,-10.9,-9.9,-9.1,-8.2,-8.5,-7.7,-7.0,-6.2,-5.6,-4.9,-4.3,-3.7,-3.1,-2.6,-2.0,-1.5,-1.0,-0.5,-0.1,0.4,1.0,1.4,1.9,2.4,2.8,3.3,3.7,4.2,4.6,5.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.2,-32.8,-27.8,-24.4,-21.7,-19.6,-17.8,-16.3,-14.9,-13.6,-12.5,-11.4,-10.4,-9.5,-8.7,-9.0,-8.2,-7.4,-6.7,-6.0,-5.3,-4.6,-4.0,-3.4,-2.9,-2.3,-1.8,-1.3,-0.8,-0.3,0.2,0.7,1.2,1.7,2.1,2.6,3.1,3.5,3.9,4.4,4.8,5.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.6,-30.4,-26.2,-23.2,-20.8,-18.8,-17.1,-15.6,-14.3,-13.1,-12.0,-11.0,-10.0,-9.1,-9.5,-8.7,-7.8,-7.1,-6.4,-5.7,-5.0,-4.4,-3.8,-3.2,-2.6,-2.1,-1.6,-1.1,-0.6,-0.1,0.4,0.9,1.4,1.9,2.4,2.8,3.3,3.7,4.1,4.6,5.0,5.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.5,-34.0,-28.4,-24.8,-22.1,-19.9,-18.0,-16.4,-15.0,-13.7,-12.6,-11.5,-10.5,-9.6,-10.1,-9.2,-8.3,-7.5,-6.8,-6.1,-5.4,-4.7,-4.1,-3.5,-2.9,-2.4,-1.9,-1.3,-0.8,-0.4,0.1,0.6,1.1,1.6,2.1,2.6,3.0,3.5,3.9,4.4,4.8,5.2,5.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.6,-31.3,-26.8,-23.6,-21.1,-19.1,-17.3,-15.8,-14.4,-13.2,-12.1,-11.0,-10.1,-10.6,-9.7,-8.8,-8.0,-7.2,-6.5,-5.8,-5.1,-4.5,-3.8,-3.3,-2.7,-2.1,-1.6,-1.1,-0.6,-0.1,0.4,0.9,1.4,1.9,2.3,2.8,3.3,3.7,4.1,4.6,5.0,5.4,5.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-55.5,-35.2,-29.1,-25.3,-22.4,-20.2,-18.3,-16.6,-15.2,-13.9,-12.7,-11.6,-10.6,-11.2,-10.2,-9.3,-8.4,-7.6,-6.9,-6.2,-5.5,-4.8,-4.2,-3.6,-3.0,-2.4,-1.9,-1.4,-0.9,-0.4,0.1,0.6,1.1,1.6,2.1,2.6,3.0,3.5,3.9,4.3,4.8,5.2,5.6,6.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.9,-32.2,-27.3,-24.0,-21.4,-19.3,-17.5,-16.0,-14.6,-13.3,-12.2,-11.1,-11.8,-10.8,-9.8,-8.9,-8.1,-7.3,-6.6,-5.9,-5.2,-4.5,-3.9,-3.3,-2.7,-2.2,-1.7,-1.2,-0.7,-0.2,0.3,0.8,1.4,1.8,2.3,2.8,3.2,3.7,4.1,4.6,5.0,5.4,5.8,6.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.7,-29.9,-25.8,-22.8,-20.4,-18.5,-16.8,-15.3,-14.0,-12.8,-11.7,-12.5,-11.4,-10.4,-9.4,-8.6,-7.8,-7.0,-6.3,-5.6,-4.9,-4.3,-3.6,-3.1,-2.5,-2.0,-1.4,-0.9,-0.4,0.1,0.6,1.1,1.6,2.1,2.5,3.0,3.5,3.9,4.3,4.8,5.2,5.6,6.0,6.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-45.1,-33.2,-27.9,-24.4,-21.7,-19.5,-17.7,-16.1,-14.7,-13.4,-12.3,-13.1,-12.0,-11.0,-10.0,-9.1,-8.2,-7.4,-6.7,-6.0,-5.3,-4.6,-4.0,-3.4,-2.8,-2.2,-1.7,-1.2,-0.7,-0.2,0.3,0.8,1.3,1.8,2.3,2.8,3.2,3.7,4.1,4.6,5.0,5.4,5.8,6.2,6.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.2,-30.6,-26.2,-23.1,-20.7,-18.7,-17.0,-15.4,-14.1,-12.9,-13.9,-12.7,-11.6,-10.5,-9.6,-8.7,-7.9,-7.1,-6.4,-5.6,-5.0,-4.3,-3.7,-3.1,-2.6,-2.0,-1.5,-1.0,-0.5,0.0,0.5,1.1,1.6,2.1,2.5,3.0,3.5,3.9,4.3,4.8,5.2,5.6,6.0,6.4,6.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-49.6,-34.2,-28.5,-24.8,-22.0,-19.8,-17.9,-16.3,-14.8,-13.5,-14.7,-13.4,-12.2,-11.1,-10.1,-9.2,-8.3,-7.5,-6.8,-6.0,-5.3,-4.7,-4.1,-3.5,-2.9,-2.3,-1.8,-1.2,-0.7,-0.2,0.3,0.8,1.3,1.8,2.3,2.8,3.2,3.7,4.1,4.6,5.0,5.4,5.8,6.2,6.6,7.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.0,-31.3,-26.7,-23.5,-20.9,-18.9,-17.1,-15.6,-14.2,-15.5,-14.1,-12.9,-11.7,-10.7,-9.7,-8.8,-8.0,-7.2,-6.4,-5.7,-5.1,-4.4,-3.8,-3.2,-2.6,-2.0,-1.5,-1.0,-0.5,0.0,0.5,1.0,1.5,2.0,2.5,3.0,3.4,3.9,4.3,4.8,5.2,5.6,6.0,6.4,6.8,7.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-59.0,-35.3,-29.1,-25.2,-22.3,-20.0,-18.0,-16.4,-14.9,-16.4,-14.9,-13.6,-12.4,-11.3,-10.3,-9.3,-8.5,-7.6,-6.9,-6.1,-5.4,-4.8,-4.1,-3.5,-2.9,-2.3,-1.8,-1.3,-0.8,-0.3,0.2,0.8,1.3,1.8,2.3,2.8,3.2,3.7,4.1,4.6,5.0,5.4,5.8,6.2,6.6,7.0,7.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.1,-32.1,-27.2,-23.8,-21.2,-19.1,-17.3,-15.7,-17.3,-15.7,-14.3,-13.1,-11.9,-10.8,-9.9,-9.0,-8.1,-7.3,-6.5,-5.8,-5.1,-4.5,-3.8,-3.2,-2.7,-2.1,-1.5,-1.0,-0.5,0.0,0.5,1.0,1.5,2.0,2.5,3.0,3.4,3.9,4.3,4.8,5.2,5.6,6.0,6.4,6.8,7.2,7.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.5,-29.6,-25.5,-22.5,-20.2,-18.2,-16.5,-18.4,-16.7,-15.1,-13.8,-12.6,-11.4,-10.4,-9.5,-8.6,-7.7,-7.0,-6.2,-5.5,-4.8,-4.2,-3.6,-3.0,-2.4,-1.8,-1.3,-0.8,-0.3,0.2,0.8,1.3,1.8,2.3,2.7,3.2,3.7,4.1,4.6,5.0,5.4,5.8,6.2,6.6,7.0,7.4,7.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.7,-32.9,-27.6,-24.1,-21.4,-19.2,-17.4,-19.6,-17.7,-16.0,-14.6,-13.3,-12.1,-11.0,-10.0,-9.1,-8.2,-7.4,-6.6,-5.9,-5.2,-4.5,-3.9,-3.3,-2.7,-2.1,-1.6,-1.1,-0.5,-0.1,0.5,1.0,1.5,2.0,2.5,3.0,3.4,3.9,4.3,4.8,5.2,5.6,6.0,6.4,6.8,7.2,7.6,8.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.8,-30.2,-25.9,-22.8,-20.4,-18.4,-20.9,-18.7,-16.9,-15.4,-14.0,-12.7,-11.6,-10.6,-9.6,-8.7,-7.8,-7.0,-6.3,-5.6,-4.9,-4.2,-3.6,-3.0,-2.4,-1.9,-1.3,-0.8,-0.3,0.2,0.7,1.3,1.8,2.3,2.7,3.2,3.7,4.1,4.6,5.0,5.4,5.8,6.3,6.7,7.0,7.4,7.8,8.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.1,-33.7,-28.1,-24.4,-21.6,-19.4,-22.3,-19.9,-18.0,-16.3,-14.8,-13.5,-12.3,-11.1,-10.1,-9.2,-8.3,-7.5,-6.7,-6.0,-5.3,-4.6,-3.9,-3.3,-2.7,-2.2,-1.6,-1.1,-0.6,-0.1,0.5,1.0,1.5,2.0,2.5,3.0,3.4,3.9,4.4,4.8,5.2,5.6,6.1,6.5,6.9,7.3,7.6,8.0,8.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.1,-30.8,-26.3,-23.1,-20.6,-24.0,-21.3,-19.1,-17.2,-15.6,-14.2,-12.9,-11.8,-10.7,-9.7,-8.8,-7.9,-7.1,-6.4,-5.6,-4.9,-4.3,-3.7,-3.1,-2.5,-1.9,-1.4,-0.8,-0.3,0.2,0.7,1.2,1.8,2.3,2.7,3.2,3.7,4.1,4.6,5.0,5.4,5.9,6.3,6.7,7.1,7.5,7.8,8.2,8.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-53.3,-34.6,-28.5,-24.7,-21.8,-26.0,-22.8,-20.3,-18.3,-16.5,-15.0,-13.6,-12.4,-11.3,-10.3,-9.3,-8.4,-7.6,-6.8,-6.0,-5.3,-4.6,-4.0,-3.4,-2.8,-2.2,-1.7,-1.1,-0.6,-0.1,0.4,1.0,1.5,2.0,2.5,3.0,3.5,3.9,4.4,4.8,5.2,5.7,6.1,6.5,6.9,7.3,7.7,8.0,8.4,8.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.6,-31.4,-26.6,-23.3,-28.4,-24.6,-21.7,-19.4,-17.5,-15.9,-14.4,-13.1,-11.9,-10.8,-9.8,-8.9,-8.0,-7.2,-6.4,-5.7,-5.0,-4.3,-3.7,-3.1,-2.5,-1.9,-1.4,-0.9,-0.3,0.2,0.7,1.2,1.8,2.3,2.7,3.2,3.7,4.1,4.6,5.0,5.5,5.9,6.3,6.7,7.1,7.5,7.9,8.2,8.6,9.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-68.1,-35.4,-28.9,-25.0,-31.6,-26.7,-23.3,-20.7,-18.6,-16.8,-15.2,-13.8,-12.6,-11.4,-10.4,-9.4,-8.5,-7.7,-6.9,-6.1,-5.4,-4.7,-4.0,-3.4,-2.8,-2.2,-1.7,-1.1,-0.6,-0.1,0.4,1.0,1.5,2.0,2.5,3.0,3.5,3.9,4.4,4.8,5.3,5.7,6.1,6.5,6.9,7.3,7.7,8.1,8.5,8.8,9.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.3,-32.0,-26.9,-36.2,-29.3,-25.1,-22.1,-19.8,-17.8,-16.1,-14.6,-13.3,-12.1,-11.0,-9.9,-9.0,-8.1,-7.3,-6.5,-5.8,-5.1,-4.4,-3.7,-3.1,-2.5,-2.0,-1.4,-0.9,-0.4,0.2,0.7,1.2,1.8,2.3,2.7,3.2,3.7,4.2,4.6,5.0,5.5,5.9,6.3,6.7,7.1,7.5,7.9,8.3,8.7,9.0,9.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.3,-29.3,-45.5,-32.8,-27.4,-23.8,-21.1,-18.9,-17.0,-15.4,-14.0,-12.7,-11.6,-10.5,-9.5,-8.6,-7.7,-6.9,-6.2,-5.4,-4.7,-4.1,-3.4,-2.8,-2.3,-1.7,-1.2,-0.6,-0.1,0.4,1.0,1.5,2.0,2.5,3.0,3.5,3.9,4.4,4.8,5.3,5.7,6.1,6.5,6.9,7.3,7.7,8.1,8.5,8.9,9.2,9.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.2,-32.5,,-38.2,-30.2,-25.7,-22.6,-20.1,-18.1,-16.3,-14.8,-13.4,-12.2,-11.1,-10.0,-9.1,-8.2,-7.4,-6.6,-5.8,-5.1,-4.4,-3.8,-3.2,-2.6,-2.0,-1.4,-0.9,-0.4,0.1,0.7,1.2,1.8,2.3,2.8,3.2,3.7,4.2,4.6,5.1,5.5,5.9,6.3,6.8,7.2,7.5,7.9,8.3,8.7,9.1,9.4,9.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.1,,-52.4,-34.1,-28.1,-24.3,-21.5,-19.2,-17.3,-15.6,-14.2,-12.9,-11.7,-10.6,-9.6,-8.7,-7.8,-7.0,-6.2,-5.5,-4.8,-4.1,-3.5,-2.9,-2.3,-1.7,-1.2,-0.6,-0.1,0.4,1.0,1.5,2.0,2.5,3.0,3.5,4.0,4.4,4.9,5.3,5.7,6.1,6.6,7.0,7.4,7.8,8.1,8.5,8.9,9.3,9.6,10.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.3,,,-40.7,-31.2,-26.3,-23.0,-20.4,-18.3,-16.5,-15.0,-13.6,-12.3,-11.2,-10.1,-9.2,-8.3,-7.4,-6.6,-5.9,-5.1,-4.5,-3.8,-3.2,-2.6,-2.0,-1.4,-0.9,-0.4,0.1,0.7,1.2,1.8,2.3,2.8,3.3,3.7,4.2,4.6,5.1,5.5,6.0,6.4,6.8,7.2,7.6,8.0,8.4,8.7,9.1,9.5,9.8,10.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.6,-28.9,-24.8,-21.8,-19.5,-17.5,-15.8,-14.3,-13.0,-11.8,-10.7,-9.7,-8.8,-7.9,-7.0,-6.3,-5.5,-4.8,-4.2,-3.5,-2.9,-2.3,-1.7,-1.2,-0.7,-0.1,0.4,1.0,1.5,2.0,2.5,3.0,3.5,4.0,4.4,4.9,5.3,5.8,6.2,6.6,7.0,7.4,7.8,8.2,8.6,8.9,9.3,9.7,10.0,10.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.9,-32.2,-27.0,-23.4,-20.8,-18.6,-16.7,-15.2,-13.7,-12.5,-11.3,-10.3,-9.3,-8.3,-7.5,-6.7,-5.9,-5.2,-4.5,-3.8,-3.2,-2.6,-2.0,-1.5,-0.9,-0.4,0.1,0.7,1.2,1.8,2.3,2.8,3.3,3.7,4.2,4.7,5.1,5.6,6.0,6.4,6.8,7.2,7.6,8.0,8.4,8.8,9.1,9.5,9.9,10.2,10.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.3,-29.7,-25.3,-22.2,-19.8,-17.8,-16.0,-14.5,-13.2,-11.9,-10.8,-9.8,-8.8,-7.9,-7.1,-6.3,-5.6,-4.9,-4.2,-3.5,-2.9,-2.3,-1.7,-1.2,-0.7,-0.1,0.4,1.0,1.5,2.0,2.5,3.0,3.5,4.0,4.5,4.9,5.3,5.8,6.2,6.6,7.0,7.4,7.8,8.2,8.6,9.0,9.4,9.7,10.1,10.4,10.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.6,-33.4,-27.6,-23.9,-21.1,-18.8,-17.0,-15.3,-13.9,-12.6,-11.4,-10.4,-9.3,-8.4,-7.6,-6.7,-6.0,-5.2,-4.5,-3.9,-3.2,-2.6,-2.0,-1.5,-0.9,-0.4,0.1,0.7,1.2,1.8,2.3,2.8,3.3,3.8,4.2,4.7,5.1,5.6,6.0,6.4,6.9,7.3,7.7,8.1,8.4,8.8,9.2,9.6,9.9,10.3,10.6,11.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.3,-30.5,-25.9,-22.6,-20.1,-18.0,-16.2,-14.7,-13.3,-12.1,-10.9,-9.9,-8.9,-8.0,-7.2,-6.4,-5.6,-4.9,-4.2,-3.6,-2.9,-2.3,-1.8,-1.2,-0.7,-0.1,0.4,1.0,1.5,2.0,2.6,3.1,3.5,4.0,4.5,4.9,5.4,5.8,6.2,6.7,7.1,7.5,7.9,8.3,8.7,9.0,9.4,9.8,10.1,10.5,10.8,11.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-59.3,-34.6,-28.3,-24.3,-21.4,-19.1,-17.2,-15.5,-14.0,-12.7,-11.5,-10.4,-9.4,-8.5,-7.6,-6.8,-6.0,-5.3,-4.6,-3.9,-3.2,-2.6,-2.0,-1.5,-0.9,-0.4,0.1,0.7,1.3,1.8,2.3,2.8,3.3,3.8,4.3,4.7,5.2,5.6,6.0,6.5,6.9,7.3,7.7,8.1,8.5,8.9,9.2,9.6,10.0,10.3,10.7,11.0,11.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.6,-31.4,-26.4,-23.0,-20.3,-18.2,-16.4,-14.8,-13.4,-12.2,-11.0,-10.0,-9.0,-8.1,-7.2,-6.4,-5.6,-4.9,-4.2,-3.6,-2.9,-2.3,-1.8,-1.2,-0.7,-0.1,0.4,1.0,1.5,2.1,2.6,3.1,3.6,4.0,4.5,5.0,5.4,5.9,6.3,6.7,7.1,7.5,7.9,8.3,8.7,9.1,9.5,9.8,10.2,10.5,10.9,11.2,11.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.9,-28.9,-24.8,-21.7,-19.4,-17.4,-15.7,-14.2,-12.8,-11.6,-10.5,-9.5,-8.5,-7.7,-6.8,-6.0,-5.3,-4.6,-3.9,-3.3,-2.6,-2.0,-1.5,-0.9,-0.4,0.1,0.7,1.3,1.8,2.3,2.8,3.3,3.8,4.3,4.8,5.2,5.7,6.1,6.5,6.9,7.3,7.7,8.1,8.5,8.9,9.3,9.7,10.0,10.4,10.7,11.1,11.4,11.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.7,-32.3,-26.9,-23.3,-20.6,-18.4,-16.6,-15.0,-13.5,-12.3,-11.1,-10.0,-9.1,-8.1,-7.3,-6.4,-5.7,-4.9,-4.3,-3.6,-3.0,-2.3,-1.8,-1.2,-0.7,-0.1,0.4,1.0,1.5,2.1,2.6,3.1,3.6,4.1,4.5,5.0,5.4,5.9,6.3,6.7,7.2,7.6,8.0,8.4,8.7,9.1,9.5,9.9,10.2,10.6,11.0,11.3,11.6,12.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.5,-29.6,-25.2,-22.1,-19.6,-17.6,-15.8,-14.3,-12.9,-11.7,-10.6,-9.6,-8.6,-7.7,-6.9,-6.1,-5.3,-4.6,-3.9,-3.3,-2.7,-2.1,-1.5,-0.9,-0.4,0.2,0.7,1.3,1.8,2.4,2.9,3.4,3.8,4.3,4.8,5.2,5.7,6.1,6.6,7.0,7.4,7.8,8.2,8.6,9.0,9.3,9.7,10.1,10.4,10.8,11.2,11.5,11.9,12.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-49.2,-33.3,-27.5,-23.7,-20.9,-18.6,-16.8,-15.1,-13.7,-12.4,-11.2,-10.1,-9.1,-8.2,-7.3,-6.5,-5.7,-5.0,-4.3,-3.6,-3.0,-2.3,-1.8,-1.2,-0.6,-0.1,0.5,1.0,1.6,2.1,2.6,3.1,3.6,4.1,4.6,5.0,5.5,5.9,6.4,6.8,7.2,7.6,8.0,8.4,8.8,9.2,9.6,9.9,10.3,10.7,11.0,11.4,11.7,12.1,12.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.2,-30.4,-25.7,-22.4,-19.8,-17.8,-16.0,-14.4,-13.1,-11.8,-10.7,-9.6,-8.7,-7.7,-6.9,-6.1,-5.3,-4.6,-3.9,-3.3,-2.7,-2.1,-1.5,-0.9,-0.4,0.2,0.7,1.3,1.8,2.4,2.9,3.4,3.9,4.4,4.8,5.3,5.7,6.2,6.6,7.0,7.4,7.8,8.2,8.6,9.0,9.4,9.8,10.1,10.5,10.9,11.2,11.6,11.9,12.3,12.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-58.5,-34.3,-28.0,-24.1,-21.2,-18.9,-16.9,-15.2,-13.8,-12.5,-11.3,-10.2,-9.2,-8.2,-7.3,-6.5,-5.7,-5.0,-4.3,-3.6,-3.0,-2.3,-1.8,-1.2,-0.6,-0.1,0.5,1.0,1.6,2.1,2.7,3.2,3.7,4.1,4.6,5.1,5.5,6.0,6.4,6.8,7.3,7.7,8.1,8.5,8.9,9.2,9.6,10.0,10.4,10.7,11.1,11.4,11.8,12.1,12.5,12.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.1,-31.1,-26.1,-22.7,-20.1,-17.9,-16.1,-14.5,-13.2,-11.9,-10.7,-9.7,-8.7,-7.8,-6.9,-6.1,-5.4,-4.6,-3.9,-3.3,-2.7,-2.0,-1.5,-0.9,-0.4,0.2,0.8,1.3,1.9,2.4,2.9,3.4,3.9,4.4,4.9,5.3,5.8,6.2,6.6,7.1,7.5,7.9,8.3,8.7,9.1,9.5,9.8,10.2,10.6,10.9,11.3,11.6,12.0,12.3,12.7,13.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.5,-28.6,-24.4,-21.4,-19.1,-17.1,-15.4,-13.9,-12.5,-11.3,-10.2,-9.2,-8.3,-7.4,-6.5,-5.7,-5.0,-4.3,-3.6,-3.0,-2.3,-1.7,-1.2,-0.6,-0.1,0.5,1.1,1.6,2.2,2.7,3.2,3.7,4.2,4.7,5.1,5.6,6.0,6.5,6.9,7.3,7.7,8.1,8.5,8.9,9.3,9.7,10.0,10.4,10.8,11.1,11.5,11.8,12.2,12.5,12.9,13.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.5,-31.8,-26.5,-23.0,-20.3,-18.1,-16.3,-14.7,-13.2,-12.0,-10.8,-9.7,-8.7,-7.8,-7.0,-6.1,-5.4,-4.6,-3.9,-3.3,-2.6,-2.0,-1.5,-0.9,-0.3,0.2,0.8,1.4,1.9,2.4,2.9,3.5,4.0,4.4,4.9,5.4,5.8,6.3,6.7,7.1,7.5,7.9,8.3,8.7,9.1,9.5,9.9,10.3,10.6,11.0,11.3,11.7,12.0,12.4,12.7,13.1,13.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.6,-29.1,-24.8,-21.7,-19.2,-17.2,-15.5,-14.0,-12.6,-11.4,-10.3,-9.3,-8.3,-7.4,-6.6,-5.8,-5.0,-4.3,-3.6,-3.0,-2.3,-1.7,-1.2,-0.6,-0.1,0.5,1.1,1.6,2.2,2.7,3.2,3.7,4.2,4.7,5.2,5.6,6.1,6.5,6.9,7.4,7.8,8.2,8.6,9.0,9.4,9.7,10.1,10.5,10.8,11.2,11.6,11.9,12.3,12.6,12.9,13.3,13.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.6,-32.6,-27.0,-23.3,-20.5,-18.3,-16.4,-14.8,-13.3,-12.0,-10.9,-9.8,-8.8,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.3,-2.6,-2.0,-1.4,-0.9,-0.3,0.2,0.8,1.4,1.9,2.5,3.0,3.5,4.0,4.5,5.0,5.4,5.9,6.3,6.7,7.2,7.6,8.0,8.4,8.8,9.2,9.6,10.0,10.3,10.7,11.1,11.4,11.8,12.1,12.5,12.8,13.1,13.5,13.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.9,-29.7,-25.1,-21.9,-19.4,-17.4,-15.6,-14.1,-12.7,-11.5,-10.3,-9.3,-8.3,-7.4,-6.6,-5.8,-5.0,-4.3,-3.6,-3.0,-2.3,-1.7,-1.1,-0.6,0.0,0.5,1.1,1.7,2.2,2.7,3.3,3.8,4.3,4.7,5.2,5.7,6.1,6.6,7.0,7.4,7.8,8.2,8.6,9.0,9.4,9.8,10.2,10.5,10.9,11.3,11.6,12.0,12.3,12.7,13.0,13.3,13.7,14.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-51.1,-33.4,-27.4,-23.6,-20.7,-18.4,-16.5,-14.9,-13.4,-12.1,-10.9,-9.8,-8.8,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.3,-2.6,-2.0,-1.4,-0.8,-0.3,0.3,0.8,1.4,2.0,2.5,3.0,3.5,4.0,4.5,5.0,5.5,5.9,6.4,6.8,7.2,7.6,8.1,8.5,8.9,9.3,9.6,10.0,10.4,10.8,11.1,11.5,11.8,12.2,12.5,12.9,13.2,13.5,13.9,14.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.3,-30.2,-25.5,-22.2,-19.6,-17.5,-15.7,-14.2,-12.8,-11.5,-10.4,-9.3,-8.4,-7.4,-6.6,-5.8,-5.0,-4.3,-3.6,-2.9,-2.3,-1.7,-1.1,-0.6,0.0,0.6,1.2,1.7,2.3,2.8,3.3,3.8,4.3,4.8,5.3,5.7,6.2,6.6,7.0,7.5,7.9,8.3,8.7,9.1,9.5,9.9,10.2,10.6,11.0,11.3,11.7,12.0,12.4,12.7,13.1,13.4,13.7,14.1,14.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-60.3,-34.2,-27.8,-23.8,-20.9,-18.6,-16.6,-15.0,-13.5,-12.2,-11.0,-9.9,-8.8,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.3,-2.6,-2.0,-1.4,-0.8,-0.3,0.3,0.9,1.5,2.0,2.5,3.1,3.6,4.1,4.6,5.1,5.5,6.0,6.4,6.9,7.3,7.7,8.1,8.5,8.9,9.3,9.7,10.1,10.5,10.8,11.2,11.6,11.9,12.3,12.6,12.9,13.3,13.6,13.9,14.3,14.6,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.9,-30.8,-25.8,-22.4,-19.8,-17.6,-15.8,-14.2,-12.8,-11.6,-10.4,-9.4,-8.4,-7.5,-6.6,-5.8,-5.0,-4.3,-3.6,-2.9,-2.3,-1.7,-1.1,-0.5,0.0,0.6,1.2,1.8,2.3,2.8,3.4,3.9,4.3,4.8,5.3,5.8,6.2,6.7,7.1,7.5,7.9,8.4,8.8,9.2,9.5,9.9,10.3,10.7,11.0,11.4,11.8,12.1,12.5,12.8,13.2,13.5,13.8,14.1,14.5,14.8,,,,,,,,,,,,,,,,,,,,,,,,,,
15.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.0,-28.2,-24.1,-21.1,-18.7,-16.7,-15.0,-13.5,-12.2,-11.0,-9.9,-8.9,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.2,-2.6,-2.0,-1.4,-0.8,-0.2,0.3,0.9,1.5,2.1,2.6,3.1,3.6,4.1,4.6,5.1,5.6,6.0,6.5,6.9,7.3,7.8,8.2,8.6,9.0,9.4,9.8,10.2,10.5,10.9,11.3,11.6,12.0,12.3,12.7,13.0,13.4,13.7,14.0,14.3,14.7,15.0,,,,,,,,,,,,,,,,,,,,,,,,,
15.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.6,-31.3,-26.1,-22.6,-19.9,-17.7,-15.9,-14.3,-12.9,-11.6,-10.4,-9.4,-8.4,-7.5,-6.6,-5.8,-5.0,-4.3,-3.6,-2.9,-2.3,-1.7,-1.1,-0.5,0.1,0.7,1.2,1.8,2.3,2.9,3.4,3.9,4.4,4.9,5.4,5.8,6.3,6.7,7.2,7.6,8.0,8.4,8.8,9.2,9.6,10.0,10.4,10.8,11.1,11.5,11.8,12.2,12.5,12.9,13.2,13.6,13.9,14.2,14.6,14.9,15.2,,,,,,,,,,,,,,,,,,,,,,,,
15.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.9,-28.6,-24.3,-21.3,-18.8,-16.8,-15.1,-13.6,-12.2,-11.0,-9.9,-8.9,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.2,-2.6,-1.9,-1.3,-0.8,-0.2,0.4,1.0,1.5,2.1,2.6,3.2,3.7,4.2,4.7,5.2,5.6,6.1,6.5,7.0,7.4,7.8,8.2,8.7,9.1,9.5,9.8,10.2,10.6,11.0,11.3,11.7,12.1,12.4,12.8,13.1,13.4,13.8,14.1,14.4,14.8,15.1,15.4,,,,,,,,,,,,,,,,,,,,,,,
15.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.6,-31.9,-26.4,-22.8,-20.1,-17.9,-16.0,-14.4,-12.9,-11.6,-10.5,-9.4,-8.4,-7.5,-6.6,-5.8,-5.0,-4.3,-3.6,-2.9,-2.2,-1.6,-1.0,-0.5,0.1,0.7,1.3,1.8,2.4,2.9,3.5,4.0,4.5,4.9,5.4,5.9,6.3,6.8,7.2,7.7,8.1,8.5,8.9,9.3,9.7,10.1,10.5,10.8,11.2,11.6,11.9,12.3,12.6,13.0,13.3,13.6,14.0,14.3,14.6,15.0,15.3,15.6,,,,,,,,,,,,,,,,,,,,,,
15.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.7,-29.0,-24.6,-21.4,-19.0,-16.9,-15.2,-13.6,-12.3,-11.0,-9.9,-8.9,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.2,-2.5,-1.9,-1.3,-0.7,-0.2,0.4,1.0,1.6,2.1,2.7,3.2,3.7,4.2,4.7,5.2,5.7,6.1,6.6,7.0,7.5,7.9,8.3,8.7,9.1,9.5,9.9,10.3,10.7,11.0,11.4,11.8,12.1,12.5,12.8,13.2,13.5,13.9,14.2,14.5,14.8,15.2,15.5,15.8,,,,,,,,,,,,,,,,,,,,,
16.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.0,-32.4,-26.7,-23.0,-20.2,-17.9,-16.1,-14.4,-13.0,-11.7,-10.5,-9.4,-8.4,-7.5,-6.6,-5.8,-5.0,-4.2,-3.5,-2.9,-2.2,-1.6,-1.0,-0.4,0.1,0.7,1.3,1.9,2.4,3.0,3.5,4.0,4.5,5.0,5.5,6.0,6.4,6.9,7.3,7.7,8.1,8.6,9.0,9.4,9.8,10.1,10.5,10.9,11.3,11.6,12.0,12.4,12.7,13.0,13.4,13.7,14.1,14.4,14.7,15.0,15.4,15.7,16.0,,,,,,,,,,,,,,,,,,,,
16.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.6,-29.4,-24.8,-21.6,-19.1,-17.0,-15.2,-13.7,-12.3,-11.1,-9.9,-8.9,-7.9,-7.0,-6.2,-5.4,-4.6,-3.9,-3.2,-2.5,-1.9,-1.3,-0.7,-0.1,0.5,1.1,1.6,2.2,2.7,3.3,3.8,4.3,4.8,5.3,5.7,6.2,6.7,7.1,7.5,8.0,8.4,8.8,9.2,9.6,10.0,10.4,10.8,11.1,11.5,11.9,12.2,12.6,12.9,13.3,13.6,13.9,14.3,14.6,14.9,15.2,15.6,15.9,16.2,,,,,,,,,,,,,,,,,,,
16.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-49.9,-32.9,-27.0,-23.1,-20.3,-18.0,-16.1,-14.5,-13.0,-11.7,-10.5,-9.4,-8.4,-7.4,-6.6,-5.7,-5.0,-4.2,-3.5,-2.8,-2.2,-1.6,-1.0,-0.4,0.2,0.8,1.4,1.9,2.5,3.0,3.6,4.1,4.6,5.1,5.5,6.0,6.5,6.9,7.4,7.8,8.2,8.6,9.0,9.4,9.8,10.2,10.6,11.0,11.4,11.7,12.1,12.4,12.8,13.1,13.5,13.8,14.1,14.5,14.8,15.1,15.4,15.8,16.1,16.4,,,,,,,,,,,,,,,,,,
16.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.5,-29.7,-25.0,-21.7,-19.2,-17.1,-15.3,-13.7,-12.3,-11.1,-9.9,-8.9,-7.9,-7.0,-6.1,-5.3,-4.6,-3.8,-3.1,-2.5,-1.8,-1.2,-0.7,-0.1,0.5,1.1,1.7,2.3,2.8,3.3,3.9,4.4,4.9,5.3,5.8,6.3,6.7,7.2,7.6,8.0,8.5,8.9,9.3,9.7,10.1,10.5,10.8,11.2,11.6,11.9,12.3,12.7,13.0,13.3,13.7,14.0,14.4,14.7,15.0,15.3,15.7,16.0,16.3,16.6,,,,,,,,,,,,,,,,,
16.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-54.0,-33.4,-27.2,-23.3,-20.4,-18.1,-16.2,-14.5,-13.0,-11.7,-10.5,-9.4,-8.4,-7.4,-6.5,-5.7,-4.9,-4.2,-3.5,-2.8,-2.1,-1.5,-0.9,-0.3,0.2,0.8,1.4,2.0,2.6,3.1,3.6,4.1,4.6,5.1,5.6,6.1,6.5,7.0,7.4,7.9,8.3,8.7,9.1,9.5,9.9,10.3,10.7,11.1,11.4,11.8,12.2,12.5,12.9,13.2,13.6,13.9,14.2,14.6,14.9,15.2,15.5,15.9,16.2,16.5,16.8,,,,,,,,,,,,,,,,
17.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.4,-30.0,-25.2,-21.8,-19.2,-17.1,-15.3,-13.7,-12.3,-11.1,-9.9,-8.9,-7.9,-7.0,-6.1,-5.3,-4.5,-3.8,-3.1,-2.4,-1.8,-1.2,-0.6,0.0,0.6,1.2,1.7,2.3,2.9,3.4,3.9,4.4,4.9,5.4,5.9,6.3,6.8,7.3,7.7,8.1,8.5,8.9,9.4,9.8,10.1,10.5,10.9,11.3,11.7,12.0,12.4,12.7,13.1,13.4,13.8,14.1,14.4,14.8,15.1,15.4,15.7,16.1,16.4,16.7,17.0,,,,,,,,,,,,,,,
17.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-61.2,-33.9,-27.4,-23.4,-20.5,-18.2,-16.2,-14.5,-13.0,-11.7,-10.5,-9.4,-8.4,-7.4,-6.5,-5.7,-4.9,-4.2,-3.4,-2.8,-2.1,-1.5,-0.9,-0.3,0.3,0.9,1.5,2.1,2.6,3.2,3.7,4.2,4.7,5.2,5.7,6.1,6.6,7.1,7.5,7.9,8.4,8.8,9.2,9.6,10.0,10.4,10.8,11.1,11.5,11.9,12.2,12.6,13.0,13.3,13.6,14.0,14.3,14.7,15.0,15.3,15.6,15.9,16.3,16.6,16.9,17.2,,,,,,,,,,,,,,
17.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.3,-30.3,-25.3,-21.9,-19.3,-17.2,-15.3,-13.8,-12.3,-11.1,-9.9,-8.9,-7.9,-6.9,-6.1,-5.3,-4.5,-3.8,-3.1,-2.4,-1.8,-1.2,-0.6,0.0,0.6,1.2,1.8,2.4,2.9,3.5,4.0,4.5,5.0,5.5,5.9,6.4,6.9,7.3,7.8,8.2,8.6,9.0,9.4,9.8,10.2,10.6,11.0,11.4,11.7,12.1,12.5,12.8,13.2,13.5,13.9,14.2,14.5,14.9,15.2,15.5,15.8,16.2,16.5,16.8,17.1,17.4,,,,,,,,,,,,,
17.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.3,-27.6,-23.6,-20.6,-18.2,-16.2,-14.5,-13.0,-11.7,-10.5,-9.4,-8.3,-7.4,-6.5,-5.7,-4.9,-4.1,-3.4,-2.7,-2.1,-1.4,-0.8,-0.3,0.3,1.0,1.6,2.1,2.7,3.2,3.8,4.3,4.8,5.3,5.8,6.2,6.7,7.1,7.6,8.0,8.4,8.9,9.3,9.7,10.1,10.5,10.8,11.2,11.6,12.0,12.3,12.7,13.0,13.4,13.7,14.1,14.4,14.7,15.1,15.4,15.7,16.0,16.4,16.7,17.0,17.3,17.6,,,,,,,,,,,,
17.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.1,-30.6,-25.5,-22.0,-19.4,-17.2,-15.4,-13.8,-12.3,-11.1,-9.9,-8.8,-7.8,-6.9,-6.1,-5.2,-4.5,-3.7,-3.0,-2.4,-1.7,-1.1,-0.5,0.1,0.7,1.3,1.9,2.4,3.0,3.5,4.1,4.6,5.1,5.5,6.0,6.5,6.9,7.4,7.8,8.3,8.7,9.1,9.5,9.9,10.3,10.7,11.1,11.5,11.8,12.2,12.6,12.9,13.3,13.6,14.0,14.3,14.6,15.0,15.3,15.6,15.9,16.2,16.6,16.9,17.2,17.5,17.8,,,,,,,,,,,
18.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.7,-27.8,-23.7,-20.6,-18.2,-16.2,-14.5,-13.0,-11.7,-10.5,-9.3,-8.3,-7.4,-6.5,-5.6,-4.8,-4.1,-3.4,-2.7,-2.0,-1.4,-0.8,-0.2,0.4,1.0,1.6,2.2,2.8,3.3,3.8,4.3,4.9,5.3,5.8,6.3,6.8,7.2,7.7,8.1,8.5,8.9,9.4,9.8,10.2,10.5,10.9,11.3,11.7,12.1,12.4,12.8,13.1,13.5,13.8,14.2,14.5,14.8,15.2,15.5,15.8,16.1,16.5,16.8,17.1,17.4,17.7,18.0,,,,,,,,,,
18.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.0,-30.8,-25.6,-22.1,-19.4,-17.2,-15.4,-13.8,-12.3,-11.0,-9.9,-8.8,-7.8,-6.9,-6.0,-5.2,-4.4,-3.7,-3.0,-2.3,-1.7,-1.1,-0.5,0.1,0.8,1.4,1.9,2.5,3.1,3.6,4.1,4.6,5.1,5.6,6.1,6.6,7.0,7.5,7.9,8.4,8.8,9.2,9.6,10.0,10.4,10.8,11.2,11.5,11.9,12.3,12.6,13.0,13.4,13.7,14.0,14.4,14.7,15.1,15.4,15.7,16.0,16.3,16.7,17.0,17.3,17.6,17.9,18.2,,,,,,,,,
18.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.1,-28.0,-23.7,-20.7,-18.3,-16.3,-14.5,-13.0,-11.7,-10.4,-9.3,-8.3,-7.3,-6.4,-5.6,-4.8,-4.0,-3.3,-2.6,-2.0,-1.3,-0.7,-0.1,0.5,1.1,1.7,2.3,2.8,3.4,3.9,4.4,4.9,5.4,5.9,6.4,6.8,7.3,7.7,8.2,8.6,9.0,9.4,9.8,10.2,10.6,11.0,11.4,11.8,12.1,12.5,12.9,13.2,13.6,13.9,14.3,14.6,14.9,15.3,15.6,15.9,16.2,16.6,16.9,17.2,17.5,17.8,18.1,18.4,,,,,,,,
18.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.7,-31.0,-25.7,-22.1,-19.4,-17.2,-15.4,-13.7,-12.3,-11.0,-9.8,-8.8,-7.8,-6.8,-6.0,-5.2,-4.4,-3.6,-2.9,-2.3,-1.6,-1.0,-0.4,0.2,0.8,1.4,2.0,2.6,3.1,3.7,4.2,4.7,5.2,5.7,6.2,6.6,7.1,7.6,8.0,8.4,8.9,9.3,9.7,10.1,10.5,10.9,11.3,11.6,12.0,12.4,12.7,13.1,13.4,13.8,14.1,14.5,14.8,15.2,15.5,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.3,18.6,,,,,,,
18.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.4,-28.1,-23.8,-20.7,-18.3,-16.3,-14.5,-13.0,-11.6,-10.4,-9.3,-8.2,-7.3,-6.4,-5.5,-4.7,-4.0,-3.3,-2.6,-1.9,-1.3,-0.7,-0.1,0.5,1.2,1.8,2.3,2.9,3.4,4.0,4.5,5.0,5.5,6.0,6.5,6.9,7.4,7.8,8.3,8.7,9.1,9.5,9.9,10.3,10.7,11.1,11.5,11.9,12.2,12.6,13.0,13.3,13.7,14.0,14.4,14.7,15.0,15.4,15.7,16.0,16.3,16.7,17.0,17.3,17.6,17.9,18.2,18.5,18.8,,,,,,
19.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.4,-31.2,-25.8,-22.2,-19.4,-17.2,-15.3,-13.7,-12.3,-11.0,-9.8,-8.7,-7.7,-6.8,-5.9,-5.1,-4.3,-3.6,-2.9,-2.2,-1.6,-0.9,-0.3,0.3,0.9,1.5,2.1,2.7,3.2,3.8,4.3,4.8,5.3,5.8,6.3,6.7,7.2,7.6,8.1,8.5,8.9,9.4,9.8,10.2,10.6,11.0,11.3,11.7,12.1,12.5,12.8,13.2,13.5,13.9,14.2,14.6,14.9,15.3,15.6,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.1,18.4,18.7,19.0,,,,,
19.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.6,-28.2,-23.8,-20.7,-18.3,-16.2,-14.5,-13.0,-11.6,-10.4,-9.2,-8.2,-7.2,-6.3,-5.5,-4.7,-3.9,-3.2,-2.5,-1.9,-1.2,-0.6,0.0,0.6,1.2,1.8,2.4,3.0,3.5,4.1,4.6,5.1,5.6,6.1,6.5,7.0,7.5,7.9,8.3,8.8,9.2,9.6,10.0,10.4,10.8,11.2,11.6,12.0,12.3,12.7,13.1,13.4,13.8,14.1,14.5,14.8,15.1,15.5,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.3,18.6,18.9,19.2,,,,
19.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.1,-31.3,-25.8,-22.2,-19.4,-17.2,-15.3,-13.7,-12.3,-10.9,-9.8,-8.7,-7.7,-6.7,-5.9,-5.0,-4.3,-3.5,-2.8,-2.1,-1.5,-0.9,-0.3,0.3,1.0,1.6,2.2,2.7,3.3,3.8,4.4,4.9,5.4,5.9,6.3,6.8,7.3,7.7,8.2,8.6,9.0,9.5,9.9,10.3,10.7,11.1,11.4,11.8,12.2,12.6,12.9,13.3,13.6,14.0,14.3,14.7,15.0,15.4,15.7,16.0,16.3,16.6,17.0,17.3,17.6,17.9,18.2,18.5,18.8,19.1,19.4,,,
19.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.8,-28.2,-23.9,-20.7,-18.3,-16.2,-14.5,-12.9,-11.6,-10.3,-9.2,-8.1,-7.2,-6.3,-5.4,-4.6,-3.9,-3.1,-2.4,-1.8,-1.2,-0.5,0.1,0.7,1.3,1.9,2.5,3.1,3.6,4.1,4.7,5.2,5.7,6.2,6.6,7.1,7.5,8.0,8.4,8.9,9.3,9.7,10.1,10.5,10.9,11.3,11.7,12.1,12.4,12.8,13.2,13.5,13.9,14.2,14.6,14.9,15.2,15.6,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.1,18.4,18.7,19.0,19.3,19.6,,
19.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.6,-31.4,-25.8,-22.2,-19.4,-17.2,-15.3,-13.7,-12.2,-10.9,-9.7,-8.6,-7.6,-6.7,-5.8,-5.0,-4.2,-3.5,-2.8,-2.1,-1.4,-0.8,-0.2,0.4,1.0,1.7,2.2,2.8,3.4,3.9,4.4,5.0,5.5,6.0,6.4,6.9,7.4,7.8,8.3,8.7,9.1,9.5,10.0,10.4,10.8,11.2,11.5,11.9,12.3,12.7,13.0,13.4,13.7,14.1,14.4,14.8,15.1,15.5,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.3,18.6,18.9,19.2,19.5,19.8,
20.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.0,-28.3,-23.9,-20.7,-18.2,-16.2,-14.4,-12.9,-11.5,-10.3,-9.1,-8.1,-7.1,-6.2,-5.4,-4.6,-3.8,-3.1,-2.4,-1.7,-1.1,-0.5,0.1,0.8,1.4,2.0,2.6,3.1,3.7,4.2,4.7,5.3,5.8,6.2,6.7,7.2,7.6,8.1,8.5,9.0,9.4,9.8,10.2,10.6,11.0,11.4,11.8,12.2,12.5,12.9,13.3,13.6,14.0,14.3,14.7,15.0,15.3,15.7,16.0,16.3,16.6,17.0,17.3,17.6,17.9,18.2,18.5,18.8,19.1,19.4,19.7,20.0
20.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.9,-31.4,-25.8,-22.2,-19.4,-17.1,-15.2,-13.6,-12.2,-10.9,-9.7,-8.6,-7.6,-6.6,-5.7,-4.9,-4.1,-3.4,-2.7,-2.0,-1.4,-0.7,-0.1,0.5,1.1,1.7,2.3,2.9,3.5,4.0,4.5,5.1,5.6,6.0,6.5,7.0,7.5,7.9,8.4,8.8,9.2,9.6,10.1,10.5,10.9,11.3,11.6,12.0,12.4,12.8,13.1,13.5,13.8,14.2,14.5,14.9,15.2,15.6,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.1,18.4,18.7,19.0,19.3,19.6,19.9
20.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.0,-28.3,-23.8,-20.7,-18.2,-16.1,-14.4,-12.8,-11.5,-10.2,-9.1,-8.0,-7.1,-6.1,-5.3,-4.5,-3.7,-3.0,-2.3,-1.6,-1.0,-0.4,0.2,0.9,1.5,2.1,2.7,3.2,3.8,4.3,4.8,5.3,5.8,6.3,6.8,7.3,7.7,8.2,8.6,9.0,9.5,9.9,10.3,10.7,11.1,11.5,11.9,12.3,12.6,13.0,13.4,13.7,14.1,14.4,14.8,15.1,15.4,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.3,18.6,18.9,19.2,19.5,19.8
20.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-45.1,-31.4,-25.8,-22.1,-19.3,-17.1,-15.2,-13.5,-12.1,-10.8,-9.6,-8.5,-7.5,-6.6,-5.7,-4.9,-4.1,-3.3,-2.6,-1.9,-1.3,-0.7,-0.1,0.6,1.2,1.8,2.4,3.0,3.6,4.1,4.6,5.1,5.6,6.1,6.6,7.1,7.6,8.0,8.4,8.9,9.3,9.7,10.1,10.6,11.0,11.3,11.7,12.1,12.5,12.9,13.2,13.6,13.9,14.3,14.6,15.0,15.3,15.7,16.0,16.3,16.6,17.0,17.3,17.6,17.9,18.2,18.5,18.8,19.1,19.4,19.7
20.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.0,-28.2,-23.8,-20.6,-18.1,-16.1,-14.3,-12.8,-11.4,-10.2,-9.0,-8.0,-7.0,-6.1,-5.2,-4.4,-3.7,-2.9,-2.2,-1.6,-0.9,-0.3,0.3,0.9,1.6,2.2,2.8,3.3,3.9,4.4,4.9,5.4,5.9,6.4,6.9,7.4,7.8,8.3,8.7,9.1,9.6,10.0,10.4,10.8,11.2,11.6,12.0,12.4,12.7,13.1,13.5,13.8,14.2,14.5,14.9,15.2,15.5,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.1,18.4,18.7,19.0,19.3,19.6
21.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-45.1,-31.4,-25.8,-22.1,-19.3,-17.0,-15.1,-13.5,-12.0,-10.7,-9.5,-8.4,-7.4,-6.5,-5.6,-4.8,-4.0,-3.2,-2.5,-1.9,-1.2,-0.6,0.0,0.7,1.3,1.9,2.5,3.1,3.6,4.2,4.7,5.2,5.7,6.2,6.7,7.2,7.6,8.1,8.5,9.0,9.4,9.8,10.2,10.6,11.1,11.5,11.8,12.2,12.6,13.0,13.3,13.7,14.1,14.4,14.7,15.1,15.4,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.3,18.6,18.9,19.2,19.5
21.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.0,-28.2,-23.7,-20.5,-18.1,-16.0,-14.2,-12.7,-11.3,-10.1,-8.9,-7.9,-6.9,-6.0,-5.1,-4.3,-3.6,-2.9,-2.2,-1.5,-0.9,-0.2,0.4,1.0,1.7,2.3,2.8,3.4,4.0,4.5,5.0,5.5,6.0,6.5,7.0,7.5,7.9,8.4,8.8,9.2,9.7,10.1,10.5,10.9,11.3,11.7,12.1,12.5,12.8,13.2,13.6,13.9,14.3,14.6,15.0,15.3,15.7,16.0,16.3,16.6,17.0,17.3,17.6,17.9,18.2,18.5,18.8,19.1,19.4
21.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.9,-31.3,-25.7,-22.0,-19.2,-16.9,-15.1,-13.4,-12.0,-10.6,-9.5,-8.4,-7.4,-6.4,-5.5,-4.7,-3.9,-3.2,-2.5,-1.8,-1.1,-0.5,0.1,0.8,1.4,2.0,2.6,3.2,3.7,4.3,4.8,5.3,5.8,6.3,6.8,7.3,7.7,8.2,8.6,9.1,9.5,9.9,10.3,10.8,11.2,11.6,11.9,12.3,12.7,13.1,13.4,13.8,14.2,14.5,14.9,15.2,15.5,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.1,18.4,18.7,19.0,19.4
21.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.8,-28.1,-23.6,-20.5,-18.0,-15.9,-14.2,-12.6,-11.2,-10.0,-8.9,-7.8,-6.8,-5.9,-5.1,-4.3,-3.5,-2.8,-2.1,-1.4,-0.8,-0.2,0.5,1.1,1.8,2.4,2.9,3.5,4.1,4.6,5.1,5.6,6.1,6.6,7.1,7.6,8.0,8.5,8.9,9.3,9.8,10.2,10.6,11.0,11.4,11.8,12.2,12.6,12.9,13.3,13.7,14.0,14.4,14.7,15.1,15.4,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.3,18.6,19.0,19.3
21.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.6,-31.2,-25.6,-21.9,-19.1,-16.9,-15.0,-13.3,-11.9,-10.6,-9.4,-8.3,-7.3,-6.3,-5.4,-4.6,-3.8,-3.1,-2.4,-1.7,-1.0,-0.4,0.2,0.9,1.5,2.1,2.7,3.3,3.8,4.4,4.9,5.4,5.9,6.4,6.9,7.4,7.9,8.3,8.7,9.2,9.6,10.0,10.4,10.9,11.3,11.7,12.0,12.4,12.8,13.2,13.5,13.9,14.3,14.6,15.0,15.3,15.7,16.0,16.3,16.6,17.0,17.3,17.6,17.9,18.2,18.6,18.9,19.2
22.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.6,-27.9,-23.5,-20.4,-17.9,-15.8,-14.1,-12.5,-11.2,-9.9,-8.8,-7.7,-6.7,-5.8,-5.0,-4.2,-3.4,-2.7,-2.0,-1.3,-0.7,-0.1,0.6,1.2,1.9,2.5,3.0,3.6,4.2,4.7,5.2,5.7,6.2,6.7,7.2,7.7,8.1,8.6,9.0,9.5,9.9,10.3,10.7,11.1,11.5,11.9,12.3,12.7,13.0,13.4,13.8,14.1,14.5,14.8,15.2,15.5,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.1,18.5,18.8,19.1
22.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.1,-31.0,-25.4,-21.8,-19.0,-16.8,-14.9,-13.2,-11.8,-10.5,-9.3,-8.2,-7.2,-6.2,-5.4,-4.5,-3.7,-3.0,-2.3,-1.6,-1.0,-0.3,0.3,1.0,1.6,2.2,2.8,3.4,3.9,4.5,5.0,5.5,6.0,6.5,7.0,7.5,8.0,8.4,8.9,9.3,9.7,10.1,10.6,11.0,11.4,11.8,12.2,12.5,12.9,13.3,13.7,14.0,14.4,14.7,15.1,15.4,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.0,18.4,18.7,19.0
22.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.4,-27.8,-23.4,-20.2,-17.8,-15.7,-14.0,-12.4,-11.1,-9.8,-8.7,-7.6,-6.7,-5.7,-4.9,-4.1,-3.3,-2.6,-1.9,-1.2,-0.6,0.0,0.7,1.3,2.0,2.6,3.1,3.7,4.3,4.8,5.3,5.8,6.3,6.8,7.3,7.8,8.2,8.7,9.1,9.6,10.0,10.4,10.8,11.2,11.6,12.0,12.4,12.8,13.2,13.5,13.9,14.3,14.6,15.0,15.3,15.6,16.0,16.3,16.7,17.0,17.3,17.6,17.9,18.3,18.6,18.9
22.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.5,-30.8,-25.3,-21.6,-18.9,-16.6,-14.8,-13.1,-11.7,-10.4,-9.2,-8.1,-7.1,-6.1,-5.3,-4.4,-3.7,-2.9,-2.2,-1.5,-0.9,-0.2,0.4,1.1,1.7,2.3,2.9,3.5,4.0,4.6,5.1,5.6,6.1,6.6,7.1,7.6,8.1,8.5,9.0,9.4,9.8,10.2,10.7,11.1,11.5,11.9,12.3,12.7,13.0,13.4,13.8,14.1,14.5,14.8,15.2,15.5,15.9,16.2,16.5,16.9,17.2,17.5,17.8,18.2,18.5,18.8
22.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.0,-27.6,-23.2,-20.1,-17.7,-15.6,-13.9,-12.3,-11.0,-9.7,-8.6,-7.5,-6.6,-5.7,-4.8,-4.0,-3.2,-2.5,-1.8,-1.1,-0.5,0.1,0.8,1.4,2.1,2.7,3.2,3.8,4.4,4.9,5.4,5.9,6.4,6.9,7.4,7.9,8.3,8.8,9.2,9.7,10.1,10.5,10.9,11.3,11.7,12.1,12.5,12.9,13.3,13.6,14.0,14.4,14.7,15.1,15.4,15.8,16.1,16.4,16.8,17.1,17.4,17.7,18.1,18.4,18.7
23.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.7,-30.5,-25.1,-21.5,-18.8,-16.5,-14.6,-13.0,-11.6,-10.3,-9.1,-8.0,-7.0,-6.0,-5.2,-4.3,-3.6,-2.8,-2.1,-1.4,-0.8,-0.2,0.5,1.2,1.8,2.4,3.0,3.6,4.2,4.7,5.2,5.7,6.3,6.7,7.2,7.7,8.2,8.6,9.1,9.5,9.9,10.4,10.8,11.2,11.6,12.0,12.4,12.8,13.1,13.5,13.9,14.2,14.6,15.0,15.3,15.6,16.0,16.3,16.7,17.0,17.3,17.6,18.0,18.3,18.6
23.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.7,-27.4,-23.1,-20.0,-17.5,-15.5,-13.7,-12.2,-10.9,-9.6,-8.5,-7.4,-6.5,-5.6,-4.7,-3.9,-3.1,-2.4,-1.7,-1.0,-0.4,0.2,0.9,1.5,2.2,2.8,3.4,3.9,4.5,5.0,5.5,6.1,6.6,7.0,7.5,8.0,8.5,8.9,9.3,9.8,10.2,10.6,11.0,11.4,11.8,12.2,12.6,13.0,13.4,13.8,14.1,14.5,14.8,15.2,15.5,15.9,16.2,16.6,16.9,17.2,17.5,17.9,18.2,18.5
23.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.9,-30.2,-24.9,-21.3,-18.6,-16.4,-14.5,-12.9,-11.5,-10.2,-9.0,-7.9,-6.9,-5.9,-5.1,-4.2,-3.5,-2.7,-2.0,-1.3,-0.7,-0.1,0.6,1.3,1.9,2.5,3.1,3.7,4.3,4.8,5.3,5.9,6.4,6.9,7.3,7.8,8.3,8.7,9.2,9.6,10.1,10.5,10.9,11.3,11.7,12.1,12.5,12.9,13.3,13.6,14.0,14.4,14.7,15.1,15.4,15.8,16.1,16.4,16.8,17.1,17.4,17.8,18.1,18.4
23.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.2,-27.1,-22.9,-19.8,-17.4,-15.4,-13.6,-12.1,-10.7,-9.5,-8.4,-7.3,-6.4,-5.4,-4.6,-3.8,-3.0,-2.3,-1.6,-0.9,-0.3,0.3,1.0,1.6,2.3,2.9,3.5,4.0,4.6,5.1,5.7,6.2,6.7,7.2,7.6,8.1,8.6,9.0,9.5,9.9,10.3,10.7,11.2,11.6,12.0,12.3,12.7,13.1,13.5,13.9,14.2,14.6,15.0,15.3,15.7,16.0,16.3,16.7,17.0,17.3,17.7,18.0,18.3
23.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.0,-29.9,-24.7,-21.2,-18.4,-16.2,-14.4,-12.8,-11.3,-10.0,-8.9,-7.8,-6.8,-5.8,-5.0,-4.1,-3.4,-2.6,-1.9,-1.2,-0.6,0.1,0.7,1.4,2.0,2.6,3.2,3.8,4.4,4.9,5.5,6.0,6.5,7.0,7.5,7.9,8.4,8.9,9.3,9.7,10.2,10.6,11.0,11.4,11.8,12.2,12.6,13.0,13.4,13.7,14.1,14.5,14.8,15.2,15.5,15.9,16.2,16.6,16.9,17.2,17.6,17.9,18.2
24.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.8,-26.9,-22.7,-19.6,-17.2,-15.2,-13.5,-12.0,-10.6,-9.4,-8.3,-7.2,-6.2,-5.3,-4.5,-3.7,-2.9,-2.2,-1.5,-0.8,-0.2,0.5,1.1,1.8,2.4,3.0,3.6,4.2,4.7,5.2,5.8,6.3,6.8,7.3,7.8,8.2,8.7,9.1,9.6,10.0,10.4,10.9,11.3,11.7,12.1,12.5,12.9,13.2,13.6,14.0,14.4,14.7,15.1,15.4,15.8,16.1,16.5,16.8,17.1,17.5,17.8,18.1
24.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.1,-29.6,-24.4,-21.0,-18.3,-16.1,-14.2,-12.6,-11.2,-9.9,-8.7,-7.7,-6.7,-5.7,-4.8,-4.0,-3.2,-2.5,-1.8,-1.1,-0.5,0.2,0.8,1.5,2.1,2.7,3.3,3.9,4.5,5.0,5.6,6.1,6.6,7.1,7.6,8.0,8.5,9.0,9.4,9.9,10.3,10.7,11.1,11.5,11.9,12.3,12.7,13.1,13.5,13.9,14.2,14.6,15.0,15.3,15.7,16.0,16.3,16.7,17.0,17.3,17.7,18.0
24.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.3,-26.6,-22.5,-19.4,-17.1,-15.1,-13.3,-11.8,-10.5,-9.3,-8.1,-7.1,-6.1,-5.2,-4.4,-3.6,-2.8,-2.1,-1.4,-0.7,-0.1,0.6,1.2,1.9,2.5,3.1,3.7,4.3,4.8,5.4,5.9,6.4,6.9,7.4,7.9,8.3,8.8,9.3,9.7,10.1,10.6,11.0,11.4,11.8,12.2,12.6,13.0,13.4,13.7,14.1,14.5,14.8,15.2,15.5,15.9,16.2,16.6,16.9,17.2,17.6,17.9
24.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.2,-29.2,-24.2,-20.7,-18.1,-15.9,-14.1,-12.5,-11.1,-9.8,-8.6,-7.5,-6.5,-5.6,-4.7,-3.9,-3.1,-2.4,-1.7,-1.0,-0.4,0.3,1.0,1.6,2.3,2.9,3.5,4.0,4.6,5.2,5.7,6.2,6.7,7.2,7.7,8.2,8.6,9.1,9.5,10.0,10.4,10.8,11.2,11.6,12.1,12.4,12.8,13.2,13.6,14.0,14.3,14.7,15.1,15.4,15.8,16.1,16.5,16.8,17.1,17.5,17.8
24.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-59.2,-32.7,-26.2,-22.2,-19.2,-16.9,-14.9,-13.2,-11.7,-10.3,-9.1,-8.0,-7.0,-6.0,-5.1,-4.3,-3.5,-2.7,-2.0,-1.3,-0.6,0.0,0.7,1.4,2.0,2.6,3.2,3.8,4.4,4.9,5.5,6.0,6.5,7.0,7.5,8.0,8.5,8.9,9.4,9.8,10.2,10.7,11.1,11.5,11.9,12.3,12.7,13.1,13.5,13.8,14.2,14.6,15.0,15.3,15.7,16.0,16.4,16.7,17.0,17.4,17.7
25.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.2,-28.8,-23.9,-20.5,-17.9,-15.8,-13.9,-12.3,-10.9,-9.7,-8.5,-7.4,-6.4,-5.5,-4.6,-3.8,-3.0,-2.3,-1.6,-0.9,-0.3,0.4,1.1,1.7,2.4,3.0,3.6,4.2,4.7,5.3,5.8,6.3,6.8,7.3,7.8,8.3,8.8,9.2,9.7,10.1,10.5,10.9,11.4,11.8,12.2,12.6,13.0,13.3,13.7,14.1,14.5,14.8,15.2,15.6,15.9,16.2,16.6,16.9,17.3,17.6
25.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-52.7,-32.2,-25.9,-22.0,-19.0,-16.7,-14.7,-13.0,-11.5,-10.2,-9.0,-7.9,-6.8,-5.9,-5.0,-4.1,-3.3,-2.6,-1.9,-1.2,-0.5,0.1,0.8,1.5,2.1,2.8,3.4,3.9,4.5,5.1,5.6,6.1,6.6,7.1,7.6,8.1,8.6,9.0,9.5,9.9,10.4,10.8,11.2,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.3,14.7,15.1,15.4,15.8,16.1,16.5,16.8,17.2,17.5
25.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.3,-28.4,-23.6,-20.3,-17.7,-15.6,-13.8,-12.2,-10.8,-9.5,-8.4,-7.3,-6.3,-5.4,-4.5,-3.7,-2.9,-2.2,-1.5,-0.8,-0.1,0.5,1.2,1.9,2.5,3.1,3.7,4.3,4.8,5.4,5.9,6.5,7.0,7.5,7.9,8.4,8.9,9.3,9.8,10.2,10.6,11.1,11.5,11.9,12.3,12.7,13.1,13.5,13.8,14.2,14.6,15.0,15.3,15.7,16.0,16.4,16.7,17.1,17.4
25.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.8,-31.6,-25.5,-21.7,-18.8,-16.5,-14.5,-12.9,-11.4,-10.1,-8.8,-7.7,-6.7,-5.8,-4.9,-4.0,-3.2,-2.5,-1.7,-1.1,-0.4,0.3,1.0,1.6,2.3,2.9,3.5,4.1,4.6,5.2,5.7,6.3,6.8,7.3,7.8,8.2,8.7,9.2,9.6,10.1,10.5,10.9,11.3,11.8,12.2,12.6,13.0,13.3,13.7,14.1,14.5,14.8,15.2,15.6,15.9,16.3,16.6,17.0,17.3
25.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.3,-27.9,-23.3,-20.0,-17.5,-15.4,-13.6,-12.0,-10.6,-9.4,-8.2,-7.1,-6.2,-5.2,-4.4,-3.5,-2.8,-2.0,-1.3,-0.7,0.0,0.7,1.4,2.0,2.6,3.2,3.8,4.4,5.0,5.5,6.1,6.6,7.1,7.6,8.1,8.5,9.0,9.5,9.9,10.3,10.8,11.2,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.3,14.7,15.1,15.4,15.8,16.2,16.5,16.9,17.2
26.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-45.8,-31.0,-25.2,-21.4,-18.6,-16.3,-14.4,-12.7,-11.2,-9.9,-8.7,-7.6,-6.6,-5.6,-4.7,-3.9,-3.1,-2.3,-1.6,-0.9,-0.3,0.4,1.1,1.7,2.4,3.0,3.6,4.2,4.8,5.3,5.9,6.4,6.9,7.4,7.9,8.4,8.8,9.3,9.7,10.2,10.6,11.0,11.5,11.9,12.3,12.7,13.1,13.5,13.8,14.2,14.6,15.0,15.3,15.7,16.0,16.4,16.7,17.1
26.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.4,-27.5,-23.0,-19.8,-17.3,-15.2,-13.4,-11.8,-10.5,-9.2,-8.1,-7.0,-6.0,-5.1,-4.2,-3.4,-2.6,-1.9,-1.2,-0.5,0.1,0.8,1.5,2.1,2.8,3.4,4.0,4.5,5.1,5.6,6.2,6.7,7.2,7.7,8.2,8.7,9.1,9.6,10.0,10.5,10.9,11.3,11.7,12.1,12.5,12.9,13.3,13.7,14.1,14.5,14.8,15.2,15.6,15.9,16.3,16.6,17.0
26.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.5,-30.4,-24.8,-21.1,-18.3,-16.1,-14.2,-12.5,-11.0,-9.7,-8.5,-7.4,-6.4,-5.5,-4.6,-3.7,-3.0,-2.2,-1.5,-0.8,-0.2,0.5,1.2,1.9,2.5,3.1,3.7,4.3,4.9,5.4,6.0,6.5,7.0,7.5,8.0,8.5,9.0,9.4,9.9,10.3,10.7,11.2,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.7,15.1,15.5,15.8,16.2,16.5,16.9
26.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.4,-27.0,-22.6,-19.5,-17.0,-15.0,-13.2,-11.7,-10.3,-9.0,-7.9,-6.9,-5.9,-5.0,-4.1,-3.3,-2.5,-1.8,-1.1,-0.4,0.3,1.0,1.6,2.3,2.9,3.5,4.1,4.7,5.2,5.8,6.3,6.8,7.3,7.8,8.3,8.8,9.3,9.7,10.2,10.6,11.0,11.5,11.9,12.3,12.7,13.1,13.5,13.8,14.2,14.6,15.0,15.3,15.7,16.1,16.4,16.8
26.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-41.4,-29.7,-24.4,-20.8,-18.1,-15.8,-14.0,-12.3,-10.9,-9.6,-8.4,-7.3,-6.3,-5.3,-4.5,-3.6,-2.8,-2.1,-1.4,-0.7,0.0,0.7,1.4,2.0,2.7,3.3,3.9,4.5,5.0,5.6,6.1,6.6,7.2,7.7,8.1,8.6,9.1,9.6,10.0,10.4,10.9,11.3,11.7,12.1,12.5,12.9,13.3,13.7,14.1,14.5,14.9,15.2,15.6,15.9,16.3,16.7
27.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.5,-26.5,-22.3,-19.2,-16.8,-14.8,-13.0,-11.5,-10.1,-8.9,-7.7,-6.7,-5.7,-4.8,-4.0,-3.1,-2.4,-1.6,-1.0,-0.3,0.4,1.1,1.8,2.4,3.0,3.7,4.2,4.8,5.4,5.9,6.4,7.0,7.5,8.0,8.5,8.9,9.4,9.8,10.3,10.7,11.2,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.7,15.1,15.5,15.8,16.2,16.5
27.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.7,-29.1,-24.0,-20.5,-17.8,-15.6,-13.7,-12.1,-10.7,-9.4,-8.2,-7.1,-6.1,-5.2,-4.3,-3.5,-2.7,-1.9,-1.2,-0.5,0.1,0.8,1.5,2.2,2.8,3.4,4.0,4.6,5.2,5.7,6.3,6.8,7.3,7.8,8.3,8.8,9.2,9.7,10.1,10.6,11.0,11.4,11.9,12.3,12.7,13.1,13.5,13.9,14.2,14.6,15.0,15.4,15.7,16.1,16.4
27.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-67.3,-32.6,-26.0,-21.9,-18.9,-16.5,-14.5,-12.8,-11.3,-9.9,-8.7,-7.6,-6.5,-5.6,-4.7,-3.8,-3.0,-2.2,-1.5,-0.8,-0.2,0.5,1.2,1.9,2.6,3.2,3.8,4.4,5.0,5.5,6.1,6.6,7.1,7.6,8.1,8.6,9.1,9.5,10.0,10.4,10.9,11.3,11.7,12.1,12.5,12.9,13.3,13.7,14.1,14.5,14.9,15.2,15.6,16.0,16.3
27.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.1,-28.5,-23.6,-20.1,-17.5,-15.4,-13.5,-11.9,-10.5,-9.2,-8.0,-7.0,-6.0,-5.0,-4.2,-3.3,-2.5,-1.8,-1.1,-0.4,0.3,1.0,1.7,2.3,2.9,3.6,4.2,4.7,5.3,5.9,6.4,6.9,7.4,7.9,8.4,8.9,9.4,9.8,10.3,10.7,11.1,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.7,15.1,15.5,15.8,16.2
27.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-52.0,-31.8,-25.5,-21.5,-18.6,-16.3,-14.3,-12.6,-11.1,-9.7,-8.5,-7.4,-6.4,-5.4,-4.5,-3.7,-2.9,-2.1,-1.4,-0.7,0.0,0.7,1.4,2.1,2.7,3.3,3.9,4.5,5.1,5.7,6.2,6.7,7.2,7.8,8.2,8.7,9.2,9.7,10.1,10.6,11.0,11.4,11.9,12.3,12.7,13.1,13.5,13.9,14.2,14.6,15.0,15.4,15.7,16.1
28.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.6,-27.8,-23.1,-19.8,-17.2,-15.1,-13.3,-11.7,-10.3,-9.0,-7.9,-6.8,-5.8,-4.9,-4.0,-3.2,-2.4,-1.7,-1.0,-0.3,0.4,1.1,1.8,2.5,3.1,3.7,4.3,4.9,5.4,6.0,6.5,7.1,7.6,8.1,8.6,9.0,9.5,10.0,10.4,10.8,11.3,11.7,12.1,12.5,12.9,13.3,13.7,14.1,14.5,14.9,15.3,15.6,16.0
28.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.7,-30.9,-25.0,-21.2,-18.3,-16.0,-14.1,-12.4,-10.9,-9.6,-8.3,-7.2,-6.2,-5.3,-4.4,-3.5,-2.7,-1.9,-1.2,-0.5,0.1,0.9,1.5,2.2,2.9,3.5,4.1,4.7,5.2,5.8,6.3,6.9,7.4,7.9,8.4,8.9,9.3,9.8,10.3,10.7,11.1,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.8,15.1,15.5,15.9
28.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.2,-27.2,-22.7,-19.5,-16.9,-14.9,-13.1,-11.5,-10.1,-8.8,-7.7,-6.6,-5.6,-4.7,-3.9,-3.0,-2.2,-1.5,-0.8,-0.1,0.6,1.3,2.0,2.6,3.2,3.9,4.5,5.0,5.6,6.1,6.7,7.2,7.7,8.2,8.7,9.2,9.6,10.1,10.5,11.0,11.4,11.8,12.3,12.7,13.1,13.5,13.9,14.3,14.6,15.0,15.4,15.8
28.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-43.2,-30.1,-24.5,-20.8,-18.0,-15.7,-13.8,-12.1,-10.7,-9.4,-8.2,-7.1,-6.0,-5.1,-4.2,-3.4,-2.6,-1.8,-1.1,-0.4,0.3,1.0,1.7,2.4,3.0,3.6,4.2,4.8,5.4,5.9,6.5,7.0,7.5,8.0,8.5,9.0,9.5,9.9,10.4,10.8,11.3,11.7,12.1,12.5,12.9,13.4,13.7,14.1,14.5,14.9,15.3,15.6
28.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.0,-26.6,-22.2,-19.1,-16.6,-14.6,-12.8,-11.3,-9.9,-8.6,-7.5,-6.4,-5.5,-4.6,-3.7,-2.9,-2.1,-1.4,-0.7,0.0,0.7,1.4,2.1,2.8,3.4,4.0,4.6,5.2,5.7,6.3,6.8,7.3,7.8,8.4,8.8,9.3,9.8,10.2,10.7,11.1,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.8,15.2,15.5
29.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.5,-29.2,-23.9,-20.4,-17.6,-15.4,-13.5,-11.9,-10.5,-9.2,-8.0,-6.9,-5.9,-4.9,-4.0,-3.2,-2.4,-1.6,-0.9,-0.2,0.5,1.2,1.9,2.5,3.2,3.8,4.4,5.0,5.5,6.1,6.6,7.2,7.7,8.2,8.7,9.2,9.6,10.1,10.5,11.0,11.4,11.8,12.3,12.7,13.1,13.5,13.9,14.3,14.7,15.0,15.4
29.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-32.8,-26.0,-21.8,-18.7,-16.3,-14.3,-12.6,-11.0,-9.7,-8.4,-7.3,-6.3,-5.3,-4.4,-3.5,-2.7,-2.0,-1.2,-0.5,0.2,0.9,1.6,2.3,2.9,3.6,4.2,4.8,5.3,5.9,6.4,7.0,7.5,8.0,8.5,9.0,9.5,9.9,10.4,10.8,11.3,11.7,12.1,12.5,13.0,13.4,13.8,14.2,14.5,14.9,15.3
29.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.4,-28.4,-23.4,-20.0,-17.3,-15.1,-13.3,-11.7,-10.2,-8.9,-7.8,-6.7,-5.7,-4.7,-3.9,-3.0,-2.2,-1.5,-0.8,-0.1,0.6,1.3,2.0,2.7,3.3,3.9,4.5,5.1,5.7,6.2,6.8,7.3,7.8,8.3,8.8,9.3,9.8,10.2,10.7,11.1,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.8,15.2
29.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-53.7,-31.7,-25.3,-21.3,-18.4,-16.0,-14.0,-12.3,-10.8,-9.5,-8.2,-7.1,-6.1,-5.1,-4.2,-3.4,-2.6,-1.8,-1.1,-0.4,0.3,1.1,1.8,2.4,3.1,3.7,4.3,4.9,5.5,6.0,6.6,7.1,7.6,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.4,11.8,12.3,12.7,13.1,13.5,13.9,14.3,14.7,15.1
29.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.5,-27.7,-22.9,-19.6,-17.0,-14.8,-13.0,-11.4,-10.0,-8.7,-7.6,-6.5,-5.5,-4.6,-3.7,-2.9,-2.1,-1.3,-0.6,0.1,0.8,1.5,2.2,2.8,3.5,4.1,4.7,5.3,5.8,6.4,6.9,7.5,8.0,8.5,9.0,9.4,9.9,10.4,10.8,11.3,11.7,12.1,12.6,13.0,13.4,13.8,14.2,14.6,14.9
30.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.5,-30.6,-24.7,-20.9,-18.0,-15.7,-13.8,-12.1,-10.6,-9.2,-8.0,-6.9,-5.9,-4.9,-4.0,-3.2,-2.4,-1.6,-0.9,-0.2,0.5,1.2,1.9,2.6,3.2,3.9,4.5,5.1,5.6,6.2,6.7,7.3,7.8,8.3,8.8,9.3,9.8,10.2,10.7,11.1,11.6,12.0,12.4,12.8,13.2,13.6,14.0,14.4,14.8
30.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.9,-26.9,-22.4,-19.1,-16.6,-14.5,-12.8,-11.2,-9.8,-8.5,-7.4,-6.3,-5.3,-4.4,-3.5,-2.7,-1.9,-1.2,-0.5,0.2,1.0,1.7,2.4,3.0,3.6,4.3,4.9,5.4,6.0,6.6,7.1,7.6,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.4,11.9,12.3,12.7,13.1,13.5,13.9,14.3,14.7
30.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.4,-29.6,-24.1,-20.4,-17.6,-15.4,-13.5,-11.8,-10.3,-9.0,-7.8,-6.7,-5.7,-4.7,-3.9,-3.0,-2.2,-1.5,-0.7,0.0,0.7,1.4,2.1,2.8,3.4,4.0,4.6,5.2,5.8,6.4,6.9,7.4,7.9,8.4,8.9,9.4,9.9,10.4,10.8,11.3,11.7,12.1,12.6,13.0,13.4,13.8,14.2,14.6
30.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.4,-26.1,-21.8,-18.7,-16.3,-14.2,-12.5,-10.9,-9.5,-8.3,-7.2,-6.1,-5.1,-4.2,-3.3,-2.5,-1.8,-1.0,-0.3,0.4,1.1,1.8,2.5,3.2,3.8,4.4,5.0,5.6,6.2,6.7,7.2,7.8,8.3,8.8,9.3,9.7,10.2,10.7,11.1,11.6,12.0,12.4,12.8,13.3,13.7,14.1,14.5
30.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.4,-28.7,-23.5,-20.0,-17.2,-15.0,-13.2,-11.5,-10.1,-8.8,-7.6,-6.5,-5.5,-4.6,-3.7,-2.8,-2.0,-1.3,-0.6,0.1,0.9,1.6,2.3,2.9,3.6,4.2,4.8,5.4,6.0,6.5,7.1,7.6,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.4,11.9,12.3,12.7,13.1,13.5,13.9,14.3
31.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-62.8,-32.0,-25.4,-21.3,-18.3,-15.9,-13.9,-12.2,-10.7,-9.3,-8.1,-6.9,-5.9,-4.9,-4.0,-3.2,-2.3,-1.6,-0.9,-0.2,0.6,1.3,2.0,2.7,3.3,4.0,4.6,5.2,5.8,6.3,6.9,7.4,7.9,8.4,8.9,9.4,9.9,10.4,10.8,11.3,11.7,12.2,12.6,13.0,13.4,13.8,14.2
31.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-37.1,-27.8,-22.9,-19.5,-16.9,-14.7,-12.9,-11.3,-9.9,-8.6,-7.4,-6.3,-5.3,-4.4,-3.5,-2.7,-1.9,-1.1,-0.4,0.3,1.1,1.8,2.4,3.1,3.8,4.4,5.0,5.6,6.1,6.7,7.2,7.7,8.3,8.8,9.3,9.7,10.2,10.7,11.1,11.6,12.0,12.4,12.9,13.3,13.7,14.1
31.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-48.2,-30.8,-24.7,-20.8,-17.9,-15.6,-13.6,-11.9,-10.4,-9.1,-7.8,-6.7,-5.7,-4.7,-3.8,-3.0,-2.2,-1.4,-0.7,0.0,0.8,1.5,2.2,2.9,3.5,4.1,4.8,5.4,5.9,6.5,7.0,7.6,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.4,11.9,12.3,12.7,13.2,13.6,14.0
31.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.1,-26.9,-22.3,-19.0,-16.5,-14.4,-12.6,-11.0,-9.6,-8.3,-7.2,-6.1,-5.1,-4.2,-3.3,-2.5,-1.7,-1.0,-0.2,0.5,1.2,1.9,2.6,3.3,3.9,4.5,5.1,5.7,6.3,6.8,7.4,7.9,8.4,8.9,9.4,9.9,10.4,10.8,11.3,11.7,12.2,12.6,13.0,13.4,13.8
31.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-42.9,-29.6,-24.0,-20.3,-17.5,-15.2,-13.3,-11.6,-10.2,-8.8,-7.6,-6.5,-5.5,-4.5,-3.6,-2.8,-2.0,-1.2,-0.5,0.2,1.0,1.7,2.4,3.0,3.7,4.3,4.9,5.5,6.1,6.7,7.2,7.7,8.2,8.8,9.2,9.7,10.2,10.7,11.1,11.6,12.0,12.5,12.9,13.3,13.7
32.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.4,-26.0,-21.7,-18.6,-16.1,-14.0,-12.3,-10.7,-9.3,-8.1,-6.9,-5.9,-4.9,-4.0,-3.1,-2.3,-1.5,-0.8,-0.1,0.7,1.4,2.1,2.8,3.5,4.1,4.7,5.3,5.9,6.5,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.4,11.9,12.3,12.8,13.2,13.6
32.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.4,-28.5,-23.3,-19.8,-17.1,-14.8,-13.0,-11.3,-9.9,-8.6,-7.4,-6.3,-5.3,-4.3,-3.4,-2.6,-1.8,-1.1,-0.3,0.4,1.1,1.9,2.6,3.2,3.9,4.5,5.1,5.7,6.3,6.8,7.4,7.9,8.4,8.9,9.4,9.9,10.4,10.8,11.3,11.7,12.2,12.6,13.0,13.5
32.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-62.7,-31.8,-25.2,-21.1,-18.1,-15.7,-13.7,-12.0,-10.4,-9.1,-7.8,-6.7,-5.7,-4.7,-3.8,-2.9,-2.1,-1.3,-0.6,0.1,0.9,1.6,2.3,3.0,3.6,4.3,4.9,5.5,6.1,6.6,7.2,7.7,8.2,8.7,9.2,9.7,10.2,10.7,11.1,11.6,12.0,12.5,12.9,13.3
32.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.7,-27.5,-22.6,-19.3,-16.6,-14.5,-12.6,-11.0,-9.6,-8.3,-7.1,-6.1,-5.1,-4.1,-3.2,-2.4,-1.6,-0.9,-0.2,0.6,1.3,2.1,2.7,3.4,4.1,4.7,5.3,5.9,6.4,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.4,11.9,12.3,12.8,13.2
32.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.2,-30.5,-24.4,-20.5,-17.6,-15.3,-13.4,-11.7,-10.2,-8.8,-7.6,-6.5,-5.4,-4.5,-3.6,-2.7,-1.9,-1.1,-0.4,0.3,1.1,1.8,2.5,3.2,3.8,4.5,5.1,5.7,6.2,6.8,7.4,7.9,8.4,8.9,9.4,9.9,10.4,10.8,11.3,11.8,12.2,12.6,13.1
33.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.6,-26.5,-22.0,-18.7,-16.2,-14.1,-12.3,-10.7,-9.3,-8.1,-6.9,-5.8,-4.8,-3.9,-3.0,-2.2,-1.4,-0.7,0.0,0.8,1.5,2.2,2.9,3.6,4.2,4.9,5.5,6.0,6.6,7.2,7.7,8.2,8.7,9.2,9.7,10.2,10.7,11.2,11.6,12.1,12.5,12.9
33.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-29.2,-23.7,-20.0,-17.2,-14.9,-13.0,-11.3,-9.9,-8.6,-7.3,-6.2,-5.2,-4.3,-3.4,-2.5,-1.7,-1.0,-0.2,0.5,1.3,2.0,2.7,3.4,4.0,4.6,5.3,5.8,6.4,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.5,11.0,11.5,11.9,12.4,12.8
33.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-32.8,-25.6,-21.3,-18.2,-15.8,-13.7,-12.0,-10.4,-9.1,-7.8,-6.7,-5.6,-4.6,-3.7,-2.8,-2.0,-1.2,-0.5,0.2,1.0,1.7,2.4,3.1,3.8,4.4,5.0,5.6,6.2,6.8,7.3,7.9,8.4,8.9,9.4,9.9,10.4,10.9,11.3,11.8,12.2,12.7
33.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.3,-28.0,-22.9,-19.4,-16.7,-14.5,-12.7,-11.0,-9.6,-8.3,-7.1,-6.0,-5.0,-4.0,-3.1,-2.3,-1.5,-0.8,0.0,0.7,1.5,2.2,2.9,3.6,4.2,4.8,5.4,6.0,6.6,7.2,7.7,8.2,8.7,9.3,9.7,10.2,10.7,11.2,11.6,12.1,12.5
33.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-53.4,-31.1,-24.7,-20.7,-17.7,-15.4,-13.4,-11.7,-10.1,-8.8,-7.5,-6.4,-5.4,-4.4,-3.5,-2.6,-1.8,-1.0,-0.3,0.4,1.2,1.9,2.6,3.3,4.0,4.6,5.2,5.8,6.4,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.6,11.0,11.5,11.9,12.4
34.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.6,-26.9,-22.2,-18.9,-16.3,-14.1,-12.3,-10.7,-9.3,-8.0,-6.8,-5.8,-4.7,-3.8,-2.9,-2.1,-1.3,-0.6,0.2,0.9,1.7,2.4,3.1,3.8,4.4,5.0,5.6,6.2,6.8,7.3,7.9,8.4,8.9,9.4,9.9,10.4,10.9,11.3,11.8,12.2
34.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.2,-29.7,-23.9,-20.1,-17.2,-14.9,-13.0,-11.3,-9.8,-8.5,-7.3,-6.2,-5.1,-4.2,-3.3,-2.4,-1.6,-0.8,-0.1,0.7,1.4,2.1,2.8,3.5,4.2,4.8,5.4,6.0,6.6,7.1,7.7,8.2,8.8,9.3,9.8,10.2,10.7,11.2,11.7,12.1
34.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.5,-25.9,-21.5,-18.3,-15.8,-13.7,-12.0,-10.4,-9.0,-7.7,-6.6,-5.5,-4.5,-3.6,-2.7,-1.9,-1.1,-0.4,0.4,1.1,1.9,2.6,3.3,3.9,4.6,5.2,5.8,6.4,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.6,11.0,11.5,12.0
34.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.6,-28.4,-23.1,-19.5,-16.8,-14.5,-12.6,-11.0,-9.5,-8.2,-7.0,-5.9,-4.9,-3.9,-3.0,-2.2,-1.4,-0.6,0.1,0.9,1.6,2.3,3.0,3.7,4.4,5.0,5.6,6.2,6.8,7.3,7.9,8.4,8.9,9.4,9.9,10.4,10.9,11.4,11.8
34.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-66.9,-31.6,-24.9,-20.8,-17.8,-15.3,-13.3,-11.6,-10.1,-8.7,-7.5,-6.3,-5.3,-4.3,-3.4,-2.5,-1.7,-0.9,-0.2,0.6,1.4,2.1,2.8,3.5,4.1,4.8,5.4,6.0,6.6,7.1,7.7,8.2,8.8,9.3,9.8,10.3,10.7,11.2,11.7
35.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.4,-27.2,-22.3,-18.9,-16.3,-14.1,-12.3,-10.6,-9.2,-7.9,-6.7,-5.6,-4.6,-3.7,-2.8,-2.0,-1.2,-0.4,0.3,1.1,1.8,2.6,3.2,3.9,4.6,5.2,5.8,6.4,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.6,11.1,11.5
35.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-46.2,-30.0,-24.0,-20.1,-17.2,-14.9,-12.9,-11.2,-9.7,-8.4,-7.2,-6.1,-5.0,-4.0,-3.1,-2.3,-1.5,-0.7,0.0,0.8,1.6,2.3,3.0,3.7,4.3,5.0,5.6,6.2,6.8,7.3,7.9,8.4,8.9,9.5,10.0,10.4,10.9,11.4
35.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.9,-26.0,-21.5,-18.3,-15.8,-13.7,-11.9,-10.3,-8.9,-7.6,-6.5,-5.4,-4.4,-3.5,-2.6,-1.8,-1.0,-0.2,0.5,1.3,2.0,2.8,3.4,4.1,4.8,5.4,6.0,6.6,7.1,7.7,8.2,8.8,9.3,9.8,10.3,10.8,11.2
35.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.5,-28.6,-23.1,-19.5,-16.7,-14.5,-12.5,-10.9,-9.4,-8.1,-6.9,-5.8,-4.8,-3.8,-2.9,-2.1,-1.3,-0.5,0.3,1.0,1.8,2.5,3.2,3.9,4.5,5.2,5.8,6.4,7.0,7.5,8.1,8.6,9.1,9.6,10.1,10.6,11.1
35.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-31.9,-25.0,-20.8,-17.7,-15.3,-13.3,-11.5,-10.0,-8.6,-7.3,-6.2,-5.1,-4.1,-3.2,-2.4,-1.5,-0.8,0.0,0.8,1.5,2.3,3.0,3.7,4.3,5.0,5.6,6.2,6.8,7.3,7.9,8.4,9.0,9.5,10.0,10.5,11.0
36.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.8,-27.2,-22.3,-18.8,-16.2,-14.0,-12.2,-10.5,-9.1,-7.8,-6.6,-5.5,-4.5,-3.6,-2.7,-1.8,-1.0,-0.3,0.5,1.3,2.0,2.7,3.4,4.1,4.7,5.4,6.0,6.6,7.2,7.7,8.3,8.8,9.3,9.8,10.3,10.8
36.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.5,-30.1,-24.0,-20.1,-17.2,-14.8,-12.8,-11.1,-9.6,-8.3,-7.1,-5.9,-4.9,-3.9,-3.0,-2.1,-1.3,-0.6,0.2,1.0,1.8,2.5,3.2,3.9,4.5,5.2,5.8,6.4,7.0,7.5,8.1,8.6,9.1,9.7,10.2,10.7
36.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.1,-26.0,-21.5,-18.2,-15.7,-13.6,-11.8,-10.2,-8.8,-7.5,-6.3,-5.3,-4.3,-3.3,-2.4,-1.6,-0.8,-0.1,0.7,1.5,2.2,2.9,3.6,4.3,4.9,5.6,6.2,6.8,7.3,7.9,8.4,9.0,9.5,10.0,10.5
36.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.8,-28.5,-23.1,-19.4,-16.6,-14.3,-12.4,-10.8,-9.3,-8.0,-6.8,-5.6,-4.6,-3.7,-2.8,-1.9,-1.1,-0.3,0.4,1.2,2.0,2.7,3.4,4.1,4.7,5.4,6.0,6.6,7.2,7.7,8.3,8.8,9.3,9.8,10.3
36.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-31.9,-24.9,-20.7,-17.6,-15.2,-13.1,-11.4,-9.8,-8.4,-7.2,-6.0,-5.0,-4.0,-3.1,-2.2,-1.4,-0.6,0.2,1.0,1.7,2.5,3.2,3.9,4.5,5.2,5.8,6.4,7.0,7.5,8.1,8.6,9.2,9.7,10.2
37.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.8,-27.2,-22.2,-18.7,-16.1,-13.9,-12.0,-10.4,-8.9,-7.6,-6.5,-5.4,-4.4,-3.4,-2.5,-1.7,-0.9,-0.1,0.7,1.5,2.2,2.9,3.6,4.3,4.9,5.6,6.2,6.8,7.4,7.9,8.5,9.0,9.5,10.0
37.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-47.5,-30.0,-23.9,-19.9,-17.0,-14.7,-12.7,-11.0,-9.5,-8.1,-6.9,-5.8,-4.7,-3.7,-2.8,-2.0,-1.2,-0.4,0.4,1.2,2.0,2.7,3.4,4.1,4.7,5.4,6.0,6.6,7.2,7.7,8.3,8.8,9.4,9.9
37.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.9,-25.9,-21.3,-18.1,-15.5,-13.4,-11.6,-10.0,-8.6,-7.3,-6.2,-5.1,-4.1,-3.1,-2.3,-1.4,-0.7,0.1,0.9,1.7,2.4,3.2,3.8,4.5,5.2,5.8,6.4,7.0,7.6,8.1,8.7,9.2,9.7
37.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-40.5,-28.4,-22.9,-19.2,-16.4,-14.2,-12.3,-10.6,-9.1,-7.8,-6.6,-5.5,-4.4,-3.5,-2.6,-1.7,-0.9,-0.2,0.6,1.4,2.2,2.9,3.6,4.3,4.9,5.6,6.2,6.8,7.4,7.9,8.5,9.0,9.6
37.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-31.6,-24.7,-20.5,-17.4,-15.0,-12.9,-11.2,-9.6,-8.3,-7.0,-5.9,-4.8,-3.8,-2.9,-2.0,-1.2,-0.4,0.4,1.2,1.9,2.7,3.4,4.1,4.7,5.4,6.0,6.6,7.2,7.8,8.3,8.9,9.4
38.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-36.4,-26.9,-22.0,-18.5,-15.9,-13.7,-11.8,-10.2,-8.8,-7.5,-6.3,-5.2,-4.2,-3.2,-2.3,-1.5,-0.7,0.1,0.9,1.7,2.4,3.1,3.8,4.5,5.2,5.8,6.4,7.0,7.6,8.1,8.7,9.2
38.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-29.7,-23.6,-19.7,-16.8,-14.5,-12.5,-10.8,-9.3,-7.9,-6.7,-5.6,-4.5,-3.6,-2.6,-1.8,-1.0,-0.2,0.6,1.4,2.2,2.9,3.6,4.3,4.9,5.6,6.2,6.8,7.4,8.0,8.5,9.1
38.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-33.4,-25.6,-21.1,-17.8,-15.3,-13.2,-11.4,-9.8,-8.4,-7.1,-6.0,-4.9,-3.9,-3.0,-2.1,-1.2,-0.5,0.3,1.1,1.9,2.7,3.4,4.1,4.7,5.4,6.0,6.6,7.2,7.8,8.3,8.9
38.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-39.6,-28.0,-22.6,-19.0,-16.2,-14.0,-12.0,-10.4,-8.9,-7.6,-6.4,-5.3,-4.2,-3.3,-2.4,-1.5,-0.7,0.0,0.9,1.7,2.4,3.1,3.8,4.5,5.2,5.8,6.4,7.0,7.6,8.2,8.7
38.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-66.9,-31.1,-24.4,-20.2,-17.2,-14.8,-12.7,-11.0,-9.4,-8.1,-6.8,-5.7,-4.6,-3.6,-2.7,-1.8,-1.0,-0.2,0.6,1.4,2.2,2.9,3.6,4.3,5.0,5.6,6.2,6.8,7.4,8.0,8.6
39.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-35.6,-26.5,-21.6,-18.2,-15.6,-13.4,-11.6,-10.0,-8.5,-7.2,-6.1,-5.0,-4.0,-3.0,-2.1,-1.3,-0.5,0.3,1.1,1.9,2.7,3.4,4.1,4.7,5.4,6.0,6.6,7.2,7.8,8.4
39.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-44.1,-29.1,-23.3,-19.4,-16.5,-14.2,-12.3,-10.6,-9.1,-7.7,-6.5,-5.4,-4.3,-3.3,-2.4,-1.6,-0.8,0.0,0.8,1.6,2.4,3.1,3.8,4.5,5.2,5.8,6.4,7.0,7.6,8.2
39.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-32.7,-25.1,-20.7,-17.5,-15.0,-12.9,-11.1,-9.6,-8.2,-6.9,-5.7,-4.7,-3.7,-2.7,-1.9,-1.0,-0.2,0.6,1.4,2.2,2.9,3.6,4.3,5.0,5.6,6.2,6.9,7.4,8.0
39.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-38.2,-27.4,-22.2,-18.6,-15.9,-13.7,-11.8,-10.1,-8.7,-7.4,-6.2,-5.0,-4.0,-3.1,-2.2,-1.3,-0.5,0.3,1.1,1.9,2.7,3.4,4.1,4.8,5.4,6.0,6.7,7.3,7.8
39.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-53.1,-30.4,-23.9,-19.9,-16.9,-14.5,-12.5,-10.7,-9.2,-7.8,-6.6,-5.4,-4.4,-3.4,-2.5,-1.6,-0.8,0.0,0.8,1.6,2.4,3.1,3.9,4.5,5.2,5.8,6.5,7.1,7.7
40.0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,-34.5,-25.9,-21.2,-17.9,-15.3,-13.2,-11.3,-9.7,-8.3,-7.0,-5.8,-4.7,-3.7,-2.8,-1.9,-1.1,-0.3,0.6,1.4,2.2,2.9,3.6,4.3,5.0,5.6,6.3,6.9,7.5
````

### `app/src/main/assets/tables/rh_high.csv`

````csv
Dry Bulb,20.5,21,21.5,22,22.5,23,23.5,24,24.5,25,25.5,26,26.5,27,27.5,28,28.5,29,29.5,30
20.5,100,,,,,,,,,,,,,,,,,,,
21,96,100,,,,,,,,,,,,,,,,,,
21.5,91,96,100,,,,,,,,,,,,,,,,,
22,88,92,96,100,,,,,,,,,,,,,,,,
22.5,84,88,92,96,100,,,,,,,,,,,,,,,
23,80,84,88,92,96,100,,,,,,,,,,,,,,
23.5,77,80,84,88,92,96,100,,,,,,,,,,,,,
24,73,77,80,84,88,92,96,100,,,,,,,,,,,,
24.5,70,73,77,81,84,88,92,96,100,,,,,,,,,,,
25,67,70,71,77,81,85,88,92,96,100,,,,,,,,,,
25.5,64,67,71,74,78,81,85,88,92,96,100,,,,,,,,,
26,61,64,68,71,74,78,81,85,89,92,96,100,,,,,,,,
26.5,58,61,65,68,71,75,78,81,85,89,92,96,100,,,,,,,
27,54,59,62,65,68,71,75,78,82,85,89,92,96,100,,,,,,
27.5,53,56,59,62,65,68,72,75,78,82,85,89,93,96,100,,,,,
28,51,54,57,60,63,66,69,72,75,79,82,85,89,93,96,100,,,,
28.5,49,51,54,57,60,63,66,69,72,75,79,82,86,89,93,96,100,,,
29,46,49,52,55,57,60,63,66,69,73,76,79,82,86,89,93,96,100,,
29.5,44,47,50,52,55,58,61,64,67,70,73,76,79,82,80,89,93,96,100,
30,42,45,47,50,53,55,58,61,64,67,70,73,76,79,80,86,89,93,96,100
30.5,40,43,45,48,50,53,56,59,61,64,67,71,73,76,80,83,86,89,93,96
31,38,41,43,46,48,51,54,56,59,62,65,67,70,73,77,80,83,86,90,93
31.5,37,39,41,44,46,49,51,54,57,59,62,65,68,71,74,77,80,83,86,90
32,35,37,40,42,44,47,49,52,54,57,60,62,65,68,71,74,77,80,83,86
32.5,33,35,38,40,42,45,47,50,52,55,57,60,63,65,68,71,74,77,80,83
33,32,34,36,38,41,43,45,48,50,53,55,58,60,63,66,69,71,74,77,80
33.5,30,32,34,37,39,41,43,46,48,50,53,55,58,61,63,66,69,72,75,78
34,29,31,33,35,37,39,41,44,46,48,51,43,56,58,61,64,66,69,72,75
34.5,27,29,31,33,35,38,40,42,44,46,49,51,54,56,59,61,64,67,69,72
35,26,28,30,32,34,36,38,40,42,45,47,49,52,54,56,59,62,64,67,70
35.5,25,27,29,30,32,34,36,39,41,43,45,47,50,52,54,57,59,62,64,67
36,24,25,27,29,31,33,35,37,39,41,43,45,48,50,52,55,57,60,62,65
36.5,22,24,26,28,30,32,33,35,37,39,42,44,46,48,50,53,55,57,60,62
37,21,23,25,27,28,30,32,34,36,38,40,42,44,46,49,51,53,55,58,60
37.5,20,22,24,25,27,29,31,33,34,36,38,40,42,45,47,49,51,53,56,58
38,19,21,22,24,26,28,29,31,33,35,,,,,,,,,,
38.5,18,20,21,23,25,26,28,30,32,34,,,,,,,,,,
39,17,19,20,22,24,25,27,29,30,32,,,,,,,,,,
39.5,16,18,19,21,22,24,26,27,29,31,,,,,,,,,,
40,15,17,18,20,21,23,25,26,28,30,,,,,,,,,,
40.5,15,16,17,19,20,22,24,25,27,28,,,,,,,,,,
41,14,15,17,18,19,21,22,24,26,27,,,,,,,,,,
41.5,13,14,16,17,19,20,21,23,25,26,,,,,,,,,,
42,12,14,15,16,18,19,21,22,23,25,,,,,,,,,,
42.5,12,13,14,15,17,18,20,21,22,24,,,,,,,,,,
43,11,12,13,15,16,17,19,20,22,23,,,,,,,,,,
43.5,10,11,13,14,15,17,18,19,21,22,,,,,,,,,,
44,10,11,12,13,14,16,17,18,20,21,,,,,,,,,,
44.5,9,10,11,13,14,15,16,18,19,20,,,,,,,,,,
45,,,,,,,,,,,,,,,,,,,,
45.5,,,,,,,,,,,,,,,,,,,,
46,,,,,,,,,,,,,,,,,,,,
46.5,,,,,,,,,,,,,,,,,,,,
47,,,,,,,,,,,,,,,,,,,,
47.5,,,,,,,,,,,,,,,,,,,,
````

### `app/src/main/assets/tables/rh_table.csv`

````csv
Dry Bulb,wet bult,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
,-15,-14.8,-14.6,-14.4,-14.2,-14,-13.8,-13.6,-13.4,-13.2,-13,-12.8,-12.6,-12.4,-12.2,-12,-11.8,-11.6,-11.4,-11.2,-11,-10.8,-10.6,-10.4,-10.2,-10,-9.8,-9.6,-9.4,-9.2,-9,-8.8,-8.6,-8.4,-8.2,-8,-7.8,-7.6,-7.4,-7.2,-7,-6.8,-6.6,-6.4,-6.2,-6,-5.8,-5.6,-5.4,-5.2,-5,-4.8,-4.6,-4.4,-4.2,-4,-3.8,-3.6,-3.4,-3.2,-3,-2.8,-2.6,-2.4,-2.2,-2,-1.8,-1.6,-1.4,-1.2,-1,-0.8,-0.6,-0.4,-0.2,0,0.2,0.4,0.6,0.8,1,1.2,1.4,1.6,1.8,2,2.2,2.4,2.6,2.8,3,3.2,3.4,3.6,3.8,4,4.2,4.4,4.6,4.8,5,5.2,5.4,5.6,5.8,6,6.2,6.4,6.6,6.8,7,7.2,7.4,7.6,7.8,8,8.2,8.4,8.6,8.8,9,9.2,9.4,9.6,9.8,10,10.2,10.4,10.6,10.8,11,11.2,11.4,11.6,11.8,12,12.2,12.4,12.6,12.8,13,13.2,13.4,13.6,13.8,14,14.2,14.4,14.6,14.8,15,15.2,15.4,15.6,15.8,16,16.2,16.4,16.6,16.8,17,17.2,17.4,17.6,17.8,18,18.2,18.4,18.6,18.8,19,19.2,19.4,19.6,19.8,20
-15,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.8,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.6,83,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.4,75,84,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14.2,68,76,84,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-14,60,68,76,84,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.8,53,61,69,76,84,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.6,46,54,61,69,77,84,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.4,39,47,54,62,69,77,85,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13.2,33,40,48,55,62,70,77,85,92,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-13,27,34,41,48,56,63,70,78,85,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.8,21,28,35,42,49,56,63,71,78,85,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.6,15,22,29,36,43,50,57,64,71,78,86,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.4,9,16,23,30,37,44,51,57,64,72,79,86,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12.2,4,11,17,24,31,38,44,51,58,65,72,79,86,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-12,,5,12,18,25,32,38,45,52,59,65,72,79,86,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.8,,0,6,13,19,26,33,39,46,53,59,66,73,79,86,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.6,,,1,8,14,21,27,34,40,47,53,60,66,73,80,86,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.4,,,,3,9,15,22,28,34,41,47,54,60,67,73,80,87,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11.2,,,,,4,10,16,23,29,35,42,48,54,61,67,74,80,87,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-11,,,,,,5,11,18,24,30,36,42,49,55,61,68,74,81,87,93,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.8,,,,,,1,7,13,19,25,31,37,43,49,56,62,68,74,81,87,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.6,,,,,,,2,8,14,20,26,32,38,44,50,56,62,69,75,81,87,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.4,,,,,,,,3,9,15,21,27,33,39,45,51,57,63,69,75,81,87,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10.2,,,,,,,,,5,10,16,22,28,34,39,45,51,57,63,69,75,82,88,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-10,,,,,,,,,0,6,11,17,23,29,34,40,46,52,58,64,70,76,82,88,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.8,,,,,,,,,,1,7,13,18,24,30,35,41,47,53,58,64,70,76,82,88,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.6,,,,,,,,,,,3,8,14,19,25,31,36,42,47,53,59,65,71,76,82,88,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.4,,,,,,,,,,,,4,9,15,20,26,31,37,43,48,54,59,65,71,77,82,88,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9.2,,,,,,,,,,,,,5,11,16,21,27,32,38,43,49,54,60,66,71,77,83,88,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-9,,,,,,,,,,,,,1,6,12,17,22,28,33,39,44,49,55,61,66,72,77,83,89,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.8,,,,,,,,,,,,,,2,8,13,18,23,29,34,39,45,50,56,61,66,72,78,83,89,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.6,,,,,,,,,,,,,,,4,9,14,19,24,30,35,40,45,51,56,61,67,72,78,83,89,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.4,,,,,,,,,,,,,,,,5,10,15,20,25,30,36,41,46,51,57,62,67,73,78,84,89,94,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8.2,,,,,,,,,,,,,,,,1,6,11,16,21,26,31,36,42,47,52,57,62,68,73,78,84,89,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-8,,,,,,,,,,,,,,,,,2,7,12,17,22,27,32,37,42,47,53,58,63,68,73,79,84,89,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.8,,,,,,,,,,,,,,,,,,4,8,13,18,23,28,33,38,43,48,53,58,63,68,74,79,84,89,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.6,,,,,,,,,,,,,,,,,,,5,10,14,19,24,29,34,39,44,49,54,59,64,69,74,79,84,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.4,,,,,,,,,,,,,,,,,,,1,6,11,15,20,25,30,35,39,44,49,54,59,64,69,74,79,84,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7.2,,,,,,,,,,,,,,,,,,,,2,7,12,16,21,26,31,35,40,45,50,55,60,65,70,75,80,85,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-7,,,,,,,,,,,,,,,,,,,,,4,8,13,17,22,27,31,36,41,46,51,55,60,65,70,75,80,85,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.8,,,,,,,,,,,,,,,,,,,,,0,5,9,14,18,23,28,32,37,42,46,51,56,61,65,70,75,80,85,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.6,,,,,,,,,,,,,,,,,,,,,,1,6,10,15,19,24,29,33,38,42,47,52,56,61,66,71,75,80,85,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.4,,,,,,,,,,,,,,,,,,,,,,,3,7,11,16,20,25,29,34,38,43,48,52,57,62,66,71,76,81,85,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6.2,,,,,,,,,,,,,,,,,,,,,,,,4,8,13,17,21,26,30,35,39,44,48,53,57,62,67,71,76,81,86,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-6,,,,,,,,,,,,,,,,,,,,,,,,1,5,9,14,18,22,27,31,35,40,44,49,53,58,62,67,72,76,81,86,90,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.8,,,,,,,,,,,,,,,,,,,,,,,,,2,6,10,15,19,23,27,32,36,41,45,49,54,58,63,67,72,77,81,86,91,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.6,,,,,,,,,,,,,,,,,,,,,,,,,,3,7,11,16,20,24,28,33,37,41,46,50,54,59,63,68,72,77,81,86,91,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.4,,,,,,,,,,,,,,,,,,,,,,,,,,0,4,8,12,17,21,25,29,33,38,42,46,51,55,59,64,68,73,77,82,86,91,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5.2,,,,,,,,,,,,,,,,,,,,,,,,,,,1,5,9,13,17,22,26,30,34,38,43,47,51,55,60,64,69,73,77,82,86,91,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-5,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,6,10,14,18,23,27,31,35,39,43,47,52,56,60,65,69,73,78,82,87,91,95,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,7,11,15,19,23,27,32,36,40,44,48,52,56,61,65,69,74,78,82,87,91,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,5,8,12,16,20,24,28,32,36,40,45,49,53,57,61,65,70,74,78,82,87,91,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,6,9,13,17,21,25,29,33,37,41,45,49,53,57,62,66,70,74,78,83,87,91,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,7,11,14,18,22,26,30,34,38,42,46,50,54,58,62,66,70,74,79,83,87,91,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,4,8,12,15,19,23,27,31,35,38,42,46,50,54,58,62,66,71,75,79,83,87,91,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,5,9,12,16,20,24,28,31,35,39,43,47,51,55,59,63,67,71,75,79,83,87,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,6,10,13,17,21,25,28,32,36,40,44,47,51,55,59,63,67,71,75,79,83,87,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,4,7,11,14,18,22,25,29,33,37,40,44,48,52,56,60,64,68,71,75,80,84,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,5,8,12,15,19,23,26,30,34,37,41,45,49,52,56,60,64,68,72,76,80,84,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-3,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,6,9,13,16,20,23,27,31,34,38,42,45,49,53,57,61,64,68,72,76,80,84,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,7,10,14,17,21,24,28,31,35,39,42,46,50,53,57,61,65,69,72,76,80,84,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,8,11,15,18,22,25,29,32,36,39,43,47,50,54,58,61,65,69,73,76,80,84,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,9,12,15,19,22,26,29,33,36,40,43,47,51,54,58,62,65,69,73,77,81,84,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,6,10,13,16,20,23,27,30,34,37,41,44,48,51,55,58,62,66,69,73,77,81,85,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,7,11,14,17,21,24,27,31,34,38,41,45,48,52,55,59,63,66,70,73,77,81,85,88,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,8,12,15,18,21,25,28,31,35,38,42,45,49,52,56,59,63,66,70,74,77,81,85,89,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,6,9,12,16,19,22,26,29,32,36,39,42,46,49,53,56,60,63,67,70,74,78,81,85,89,92,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,7,10,13,17,20,23,26,30,33,36,40,43,46,50,53,57,60,64,67,71,74,78,82,85,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,8,11,14,17,21,24,27,30,34,37,40,44,47,50,54,57,61,64,67,71,75,78,82,85,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-1,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,6,9,12,15,18,21,25,28,31,34,37,41,44,47,51,54,57,61,64,68,71,75,78,82,85,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,7,10,13,16,19,22,25,28,32,35,38,41,45,48,51,55,58,61,65,68,72,75,79,82,86,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,8,11,14,17,20,23,26,29,32,36,39,42,45,48,52,55,58,62,65,68,72,75,79,82,86,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,6,9,12,15,18,21,24,27,30,33,36,39,43,46,49,52,55,59,62,65,69,72,76,79,82,86,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
-0.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,7,10,12,15,18,21,24,28,31,34,37,40,43,46,49,53,56,59,62,66,69,72,76,79,83,86,89,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,7,10,13,16,19,22,25,28,31,34,37,40,44,47,50,53,56,60,63,66,69,73,76,79,83,86,90,93,96,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,3,6,8,11,14,17,20,23,26,29,32,35,38,41,44,47,50,54,57,60,63,66,70,73,76,80,83,86,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,6,9,12,15,18,21,24,27,30,33,36,39,42,45,48,51,54,57,61,64,67,70,73,77,80,83,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,7,10,13,16,19,22,25,28,30,33,36,39,42,45,49,52,55,58,61,64,67,71,74,77,80,84,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
0.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,3,6,8,11,14,17,20,22,25,28,31,34,37,40,43,46,49,52,55,58,61,65,68,71,74,77,81,84,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,6,9,12,15,18,20,23,26,29,32,35,38,41,44,47,50,53,56,59,62,65,68,71,75,78,81,83,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,7,10,13,16,18,21,24,27,30,33,36,38,41,44,47,50,53,56,59,62,66,69,72,75,78,80,84,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,3,6,8,11,14,16,19,22,25,28,30,33,36,39,42,45,48,51,54,57,60,63,66,69,72,75,77,81,84,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,7,9,12,15,17,20,23,26,28,31,34,37,40,43,46,48,51,54,57,60,63,66,70,73,74,78,81,84,87,90,93,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
1.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,7,10,13,15,18,21,24,26,29,32,35,38,40,43,46,49,52,55,58,61,64,67,70,72,75,78,81,84,87,90,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,6,8,11,14,16,19,22,24,27,30,33,35,38,41,44,47,50,52,55,58,61,64,67,69,72,75,78,81,84,87,90,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,7,9,12,14,17,20,22,25,28,31,33,36,39,42,44,47,50,53,56,59,62,65,66,69,72,75,78,81,84,87,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,5,8,10,13,15,18,21,23,26,29,31,34,37,39,42,45,48,51,54,56,59,62,63,66,69,72,75,78,81,84,87,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,6,8,11,13,16,19,21,24,27,29,32,35,37,40,43,46,48,51,54,57,60,61,64,67,70,72,75,78,81,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
2.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,7,9,12,14,17,19,22,25,27,30,33,35,38,41,43,46,49,52,55,57,58,61,64,67,70,73,76,79,82,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,3,5,8,10,13,15,18,20,23,25,28,31,33,36,39,41,44,47,50,52,55,56,59,61,64,67,70,73,76,79,82,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,6,8,11,13,16,18,21,24,26,29,31,34,37,39,42,45,47,50,53,53,56,59,62,65,67,70,73,76,79,82,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,7,9,12,14,17,19,22,24,27,29,32,35,37,40,43,45,48,51,51,54,56,59,62,65,68,71,73,76,79,82,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,8,10,13,15,18,20,23,25,28,30,33,35,38,41,43,46,49,49,51,54,57,60,62,65,68,71,74,76,79,82,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
3.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,6,9,11,13,16,18,21,23,26,28,31,33,36,39,41,44,46,46,49,52,54,57,60,63,65,68,71,74,77,80,82,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,5,7,9,12,14,17,19,22,24,26,29,31,34,37,39,42,44,44,47,49,52,55,58,60,63,66,68,71,74,77,80,83,85,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,6,8,10,13,15,17,20,22,25,27,30,32,35,37,40,42,42,45,47,50,53,55,58,61,63,66,69,71,74,77,80,83,86,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,6,9,11,13,16,18,21,23,25,28,30,33,35,38,40,40,42,45,48,50,53,56,58,61,64,66,69,72,74,77,80,83,86,88,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,10,12,14,17,19,21,24,26,29,31,33,36,38,38,40,43,46,48,51,53,56,59,61,64,67,69,72,75,77,80,83,86,89,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
4.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,6,8,10,13,15,17,20,22,24,27,29,32,34,37,36,38,41,43,46,49,51,54,56,59,61,64,67,69,72,75,78,80,83,86,89,91,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,5,7,9,11,14,16,18,20,23,25,28,30,32,35,34,36,39,41,44,46,49,51,54,57,59,62,64,67,70,72,75,78,80,83,86,89,92,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,8,10,12,14,17,19,21,24,26,28,31,33,32,34,37,39,42,44,47,49,52,54,57,60,62,65,67,70,73,75,78,81,83,86,89,92,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,6,8,11,13,15,17,20,22,24,27,29,31,30,33,,40,42,45,47,50,,52,55,57,60,62,65,68,70,73,75,78,81,83,86,89,92,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,11,14,16,18,20,23,25,27,30,28,31,33,36,38,40,43,45,48,50,53,55,58,60,63,65,68,70,73,76,78,81,84,86,89,92,94,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
5.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,4,6,8,10,12,14,17,19,21,23,26,28,27,29,31,34,36,38,41,43,46,48,51,53,55,58,60,63,66,68,71,73,76,78,81,84,86,89,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,7,9,11,13,15,17,20,22,24,26,25,27,30,32,34,37,39,41,44,46,48,51,53,56,58,61,63,66,68,71,73,76,79,81,84,87,89,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,12,14,16,18,20,23,25,23,26,28,30,32,35,37,39,42,44,46,49,51,54,56,59,61,64,66,69,71,74,76,79,81,84,87,89,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,6,8,10,12,15,17,19,21,23,22,24,26,28,31,33,35,38,40,42,45,47,49,52,54,56,59,61,64,66,69,71,74,76,79,82,84,87,89,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,11,13,15,17,20,22,20,22,24,27,29,31,33,36,38,40,43,45,47,50,52,54,57,59,62,64,67,69,72,74,77,79,82,84,87,89,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
6.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,6,8,10,12,14,16,18,20,19,21,23,25,27,29,32,34,36,38,41,43,45,48,50,52,55,57,60,62,64,67,69,72,74,77,79,82,84,87,89,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,6,8,11,13,15,17,19,17,19,21,23,26,28,30,32,34,37,39,41,43,46,48,50,53,55,57,60,62,65,67,69,72,74,77,79,82,84,87,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,11,13,15,17,16,18,20,22,24,26,28,31,33,35,37,39,42,44,46,48,51,53,55,58,60,62,65,67,70,72,75,77,80,82,85,87,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,6,8,10,12,14,16,14,16,18,20,22,25,27,29,31,33,35,38,40,42,44,47,49,51,53,56,58,60,63,65,68,70,72,75,77,80,82,85,87,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,11,13,15,13,15,17,19,21,23,25,27,29,32,34,36,38,40,43,45,47,49,51,54,56,58,61,63,65,68,70,73,75,77,80,82,85,87,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
7.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,4,6,8,10,12,14,11,13,15,17,19,22,24,26,28,30,32,34,36,39,41,43,45,47,50,52,54,56,59,61,63,66,68,70,73,75,78,80,82,85,87,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,6,8,10,12,10,12,14,16,18,20,22,24,26,28,30,33,35,37,39,41,43,46,48,50,52,54,57,59,61,64,66,68,71,73,75,78,80,83,85,87,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,11,9,11,13,15,17,19,21,23,25,27,29,31,33,35,37,39,42,44,46,48,50,53,55,57,59,62,64,66,68,71,73,75,78,80,83,85,88,90,92,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,6,8,10,7,9,11,13,15,17,19,21,23,25,27,29,31,34,36,38,40,42,44,46,48,51,53,55,57,60,62,64,66,69,71,73,76,78,80,83,85,88,90,93,95,97,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,9,6,8,10,12,14,16,18,20,22,24,26,28,30,32,34,36,38,40,42,45,47,49,51,53,55,58,60,62,64,67,69,71,74,76,78,81,83,85,88,90,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
8.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,6,8,5,7,9,11,13,15,17,18,20,22,24,26,28,30,32,35,37,39,41,43,45,47,49,51,54,56,58,60,62,65,67,69,71,74,76,78,81,83,85,88,90,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,7,4,6,8,9,11,13,15,17,19,21,23,25,27,29,31,33,35,37,39,41,43,45,47,50,52,54,56,58,60,63,65,67,69,72,74,76,78,81,83,86,88,90,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,5,3,5,6,8,10,12,14,16,18,20,22,24,25,27,29,31,33,35,37,40,42,44,46,48,50,52,54,56,59,61,63,65,67,70,72,74,76,79,81,83,86,88,90,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,2,3,5,7,9,11,13,15,16,18,20,22,24,26,28,30,32,34,36,38,40,42,44,46,48,50,52,55,57,59,61,63,65,68,70,72,74,77,79,81,83,86,88,90,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,3,1,2,4,6,8,10,11,13,15,17,19,21,23,25,27,28,30,32,34,36,38,40,42,44,46,49,51,53,55,57,59,61,63,66,68,70,72,74,77,79,81,84,86,88,90,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
9.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,,1,3,5,7,8,10,12,14,16,18,19,21,23,25,27,29,31,33,35,37,39,41,43,45,47,49,51,53,55,57,59,61,64,66,68,70,72,75,77,79,81,84,86,88,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,,0,2,4,6,7,9,11,13,15,16,18,20,22,24,26,28,29,31,33,35,37,39,41,43,45,47,49,51,53,55,58,60,62,64,66,68,70,73,75,77,79,81,84,86,88,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,,,1,3,4,6,8,10,11,13,15,17,19,21,22,24,26,28,30,32,34,36,38,40,42,44,46,48,50,52,54,56,58,60,62,64,66,68,71,73,75,77,79,82,84,86,88,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,2,3,5,7,9,10,12,14,16,17,19,21,23,25,27,29,30,32,34,36,38,40,42,44,46,48,50,52,54,56,58,60,62,64,66,69,71,73,75,77,79,82,84,86,88,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,6,7,9,11,13,14,16,18,20,22,24,25,27,29,31,33,35,37,39,40,42,44,46,48,50,52,54,56,58,60,63,65,67,69,71,73,75,77,80,82,84,86,89,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
10.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,6,8,10,12,13,15,17,19,20,22,24,26,28,30,31,33,35,37,39,41,43,45,47,49,51,53,55,57,59,61,63,65,67,69,71,73,75,78,80,82,84,86,89,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,4,5,7,9,10,12,14,16,17,19,21,23,25,26,28,30,32,34,36,37,39,41,43,45,47,49,51,53,55,57,59,61,63,65,67,69,71,73,76,78,80,82,84,86,89,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,6,8,9,11,13,15,16,18,20,21,23,25,27,29,30,32,34,36,38,40,42,44,45,47,49,51,53,55,57,59,61,63,65,67,69,72,74,76,78,80,82,84,87,89,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,5,7,8,10,12,13,15,17,19,20,22,24,26,27,29,31,33,35,36,38,40,42,44,46,48,50,52,54,56,57,59,61,64,66,68,70,72,74,76,78,80,82,84,87,89,91,93,95,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,6,7,9,11,12,14,16,17,19,21,23,24,26,28,30,31,33,35,37,39,41,42,44,46,48,50,52,54,56,58,60,62,64,66,68,70,72,74,76,78,80,82,85,87,89,91,93,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
11.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,5,6,8,10,11,13,15,16,18,20,21,23,25,27,28,30,32,34,35,37,39,41,43,45,47,48,50,52,54,56,58,60,62,64,66,68,70,72,74,76,78,80,83,85,87,89,91,93,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,7,9,10,12,13,15,17,18,20,22,24,25,27,29,31,32,34,36,38,39,41,43,45,47,49,51,53,54,56,58,60,62,64,66,68,70,72,74,76,78,81,83,85,87,89,91,93,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,6,8,9,11,12,14,16,17,19,21,22,24,26,28,29,31,33,35,36,38,40,42,44,45,47,49,51,53,55,57,59,61,62,64,66,68,70,72,74,77,79,81,83,85,87,89,91,93,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,5,7,8,10,11,13,15,16,18,20,21,23,25,26,28,30,31,33,35,37,38,40,42,44,46,48,49,51,53,55,57,59,61,63,65,67,69,71,73,75,77,79,81,83,85,87,89,91,93,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,6,7,9,10,12,14,15,17,18,20,22,23,25,27,28,30,32,34,35,37,39,41,42,44,46,48,50,52,53,55,57,59,61,63,65,67,69,71,73,75,77,79,81,83,85,87,89,91,93,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
12.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,5,6,8,9,11,12,14,16,17,19,21,22,24,26,27,29,31,32,34,36,37,39,41,43,45,46,48,50,52,54,56,57,59,61,63,65,67,69,71,73,75,77,79,81,83,85,87,89,91,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,7,8,10,11,13,15,16,18,19,21,23,24,26,28,29,31,33,34,36,38,40,41,43,45,47,49,50,52,54,56,58,60,61,63,65,67,69,71,73,75,77,79,81,83,85,87,89,91,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,6,7,9,11,12,14,15,17,18,20,22,23,25,26,28,30,31,33,35,37,38,40,42,44,45,47,49,51,52,54,56,58,60,62,64,66,67,69,71,73,75,77,79,81,83,85,87,89,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,7,8,10,11,13,14,16,17,19,20,22,24,25,27,29,30,32,34,35,37,39,40,42,44,46,47,49,51,53,55,56,58,60,62,64,66,68,70,71,73,75,77,79,81,83,85,87,89,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,6,7,9,10,12,13,15,16,18,19,21,23,24,26,27,29,31,32,34,36,37,39,41,42,44,46,48,49,51,53,55,57,58,60,62,64,66,68,70,72,74,76,77,79,81,83,85,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
13.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,5,6,8,9,11,12,14,15,17,18,20,21,23,25,26,28,29,31,33,34,36,38,39,41,43,45,46,48,50,52,53,55,57,59,61,62,64,66,68,70,72,74,76,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,7,8,10,11,13,14,16,17,19,20,22,24,25,27,28,30,32,33,35,36,38,40,41,43,45,47,48,50,52,54,55,57,59,61,63,64,66,68,70,72,74,76,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,4,6,7,9,10,12,13,15,16,18,19,21,22,24,26,27,29,30,32,34,35,37,38,40,42,44,45,47,49,50,52,54,56,57,59,61,63,65,67,68,70,72,74,76,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,7,8,9,11,12,14,15,17,18,20,21,23,24,26,28,29,31,32,34,36,37,39,41,42,44,46,47,49,51,52,54,56,58,59,61,63,65,67,69,70,72,74,76,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,3,4,6,7,9,10,11,13,14,16,17,19,20,22,23,25,26,28,30,31,33,34,36,38,39,41,43,44,46,48,49,51,53,54,56,58,60,62,63,65,67,69,71,72,74,76,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,,
14.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,5,6,8,9,11,12,13,15,16,18,19,21,22,24,25,27,28,30,32,33,35,36,38,40,41,43,45,46,48,50,51,53,55,56,58,60,62,64,65,67,69,71,73,75,76,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,,
15,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,3,4,5,7,8,10,11,13,14,15,17,18,20,21,23,24,26,27,29,30,32,34,35,37,38,40,42,43,45,47,48,50,52,53,55,57,58,60,62,64,66,67,69,71,73,75,77,78,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,,
15.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,5,6,7,9,10,12,13,14,16,17,19,20,22,23,25,26,28,29,31,32,34,36,37,39,40,42,44,45,47,48,50,52,54,55,57,59,60,62,64,66,68,69,71,73,75,77,79,80,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,,
15.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,7,8,9,11,12,14,15,16,18,19,21,22,24,25,27,28,30,31,33,34,36,37,39,41,42,44,45,47,49,50,52,54,55,57,59,61,62,64,66,68,69,71,73,75,77,79,81,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,,
15.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,4,6,7,9,10,11,13,14,15,17,18,20,21,23,24,26,27,29,30,32,33,35,36,38,39,41,43,44,46,47,49,51,52,54,56,57,59,61,63,64,66,68,70,71,73,75,77,79,81,82,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,,
15.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,6,8,9,10,12,13,15,16,17,19,20,22,23,25,26,28,29,31,32,34,35,37,38,40,41,43,45,46,48,49,51,53,54,56,58,59,61,63,65,66,68,70,72,73,75,77,79,81,83,84,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,,
16,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,4,6,7,8,10,11,12,14,15,16,18,19,21,22,24,25,27,28,29,31,32,34,35,37,39,40,42,43,45,46,48,50,51,53,55,56,58,60,61,63,65,66,68,70,72,74,75,77,79,81,83,85,86,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,,
16.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,5,6,7,9,10,11,13,14,16,17,18,20,21,23,24,25,27,28,30,31,33,34,36,37,39,40,42,44,45,47,48,50,52,53,55,56,58,60,62,63,65,67,68,70,72,74,75,77,79,81,83,85,87,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,,
16.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,3,4,5,7,8,9,11,12,13,15,16,17,19,20,22,23,24,26,27,29,30,32,33,35,36,38,39,41,42,44,45,47,49,50,52,53,55,57,58,60,62,63,65,67,69,70,72,74,76,77,79,81,83,85,87,88,90,92,94,96,98,100,,,,,,,,,,,,,,,,,,
16.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,5,6,7,9,10,11,12,14,15,17,18,19,21,22,23,25,26,28,29,31,32,34,35,37,38,40,41,43,44,46,47,49,50,52,54,55,57,59,60,62,64,65,67,69,70,72,74,76,78,79,81,83,85,87,89,90,92,94,96,98,100,,,,,,,,,,,,,,,,,
16.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,3,4,5,6,8,9,10,12,13,14,16,17,18,20,21,23,24,25,27,28,30,31,33,34,35,37,38,40,41,43,45,46,48,49,51,52,54,56,57,59,60,62,64,66,67,69,71,72,74,76,78,79,81,83,85,87,89,90,92,94,96,98,100,,,,,,,,,,,,,,,,
17,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,6,7,8,10,11,12,13,15,16,17,19,20,22,23,24,26,27,29,30,31,33,34,36,37,39,40,42,43,45,46,48,49,51,53,54,56,57,59,61,62,64,66,67,69,71,73,74,76,78,80,81,83,85,87,89,91,92,94,96,98,100,,,,,,,,,,,,,,,
17.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,3,4,5,6,8,9,10,11,13,14,15,17,18,19,21,22,23,25,26,28,29,30,32,33,35,36,38,39,41,42,44,45,47,48,50,51,53,54,56,58,59,61,63,64,66,68,69,71,73,74,76,78,80,81,83,85,87,89,91,92,94,96,98,100,,,,,,,,,,,,,,
17.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,6,7,8,9,11,12,13,14,16,17,18,20,21,22,24,25,27,28,29,31,32,34,35,37,38,39,41,42,44,45,47,48,50,52,53,55,56,58,60,61,63,64,66,68,69,71,73,75,76,78,80,82,83,85,87,89,91,92,94,96,98,100,,,,,,,,,,,,,
17.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,4,5,6,7,9,10,11,12,14,15,16,18,19,20,22,23,24,26,27,28,30,31,33,34,35,37,38,40,41,43,44,46,47,49,50,52,53,55,57,58,60,61,63,65,66,68,70,71,73,75,76,78,80,82,83,85,87,89,91,92,94,96,98,100,,,,,,,,,,,,
17.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,7,8,9,10,12,13,14,15,17,18,19,21,22,23,25,26,27,29,30,32,33,34,36,37,39,40,42,43,45,46,48,49,51,52,54,55,57,58,60,62,63,65,66,68,70,71,73,75,77,78,80,82,84,85,87,89,91,93,94,96,98,100,,,,,,,,,,,
18,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,5,6,7,8,10,11,12,13,15,16,17,18,20,21,22,24,25,26,28,29,31,32,33,35,36,38,39,40,42,43,45,46,48,49,51,52,54,55,57,59,60,62,63,65,67,68,70,72,73,75,77,78,80,82,84,85,87,89,91,93,94,96,98,100,,,,,,,,,,
18.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,4,5,6,8,9,10,11,13,14,15,16,18,19,20,22,23,24,25,27,28,30,31,32,34,35,36,38,39,41,42,44,45,47,48,50,51,53,54,56,57,59,60,62,64,65,67,68,70,72,73,75,77,78,80,82,84,85,87,89,91,93,94,96,98,100,,,,,,,,,
18.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,5,6,7,8,9,11,12,13,14,16,17,18,19,21,22,23,25,26,27,29,30,31,33,34,35,37,38,40,41,42,44,45,47,48,50,51,53,54,56,57,59,61,62,64,65,67,69,70,72,74,75,77,79,80,82,84,86,87,89,91,93,94,96,98,100,,,,,,,,
18.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,4,5,6,7,9,10,11,12,14,15,16,17,19,20,21,22,24,25,26,28,29,30,32,33,34,36,37,39,40,41,43,44,46,47,49,50,52,53,55,56,58,59,61,62,64,66,67,69,70,72,74,75,77,79,80,82,84,86,87,89,91,93,94,96,98,100,,,,,,,
18.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,6,7,8,9,10,12,13,14,15,16,18,19,20,21,23,24,25,27,28,29,31,32,33,35,36,37,39,40,42,43,45,46,47,49,50,52,53,55,56,58,59,61,63,64,66,67,69,71,72,74,75,77,79,80,82,84,86,87,89,91,93,95,96,98,100,,,,,,
19,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,2,3,4,5,6,7,8,10,11,12,13,14,16,17,18,19,21,22,23,24,26,27,28,30,31,32,34,35,36,38,39,41,42,43,45,46,48,49,51,52,54,55,57,58,60,61,63,64,66,67,69,71,72,74,76,77,79,81,82,84,86,87,89,91,93,95,96,98,100,,,,,
19.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,7,8,9,10,11,12,14,15,16,17,19,20,21,22,24,25,26,27,29,30,31,33,34,35,37,38,39,41,42,44,45,47,48,49,51,52,54,55,57,58,60,61,63,64,66,68,69,71,72,74,76,77,79,81,82,84,86,88,89,91,93,95,96,98,100,,,,
19.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,3,4,5,6,7,8,9,11,12,13,14,15,17,18,19,20,21,23,24,25,27,28,29,30,32,33,34,36,37,38,40,41,43,44,45,47,48,50,51,53,54,56,57,59,60,62,63,65,66,68,69,71,73,74,76,77,79,81,82,84,86,88,89,91,93,95,96,98,100,,,
19.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,8,9,10,11,12,13,15,16,17,18,19,21,22,23,24,26,27,28,29,31,32,33,35,36,37,39,40,41,43,44,46,47,48,50,51,53,54,56,57,59,60,62,63,65,66,68,70,71,73,74,76,78,79,81,83,84,86,88,89,91,93,95,96,98,100,,
19.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,3,4,5,6,7,8,9,10,12,13,14,15,16,17,19,20,21,22,24,25,26,27,29,30,31,32,34,35,36,38,39,40,42,43,45,46,47,49,50,52,53,55,56,57,59,60,62,63,65,67,68,70,71,73,74,76,78,79,81,83,84,86,88,89,91,93,95,96,98,100,
20,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,9,10,11,12,13,14,15,17,18,19,20,21,23,24,25,26,28,29,30,31,33,34,35,37,38,39,41,42,43,45,46,48,49,50,52,53,55,56,58,59,61,62,64,65,67,68,70,71,73,75,76,78,79,81,83,84,86,88,89,91,93,95,96,98,100
20.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,4,5,6,7,8,9,10,11,12,14,15,16,17,18,19,21,22,23,24,26,27,28,29,31,32,33,34,36,37,38,40,41,42,44,45,46,48,49,51,52,54,55,56,58,59,61,62,64,65,67,68,70,72,73,75,76,78,80,81,83,84,86,88,90,91,93,95,96,98
20.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,10,11,12,13,14,15,16,18,19,20,21,22,23,25,26,27,28,30,31,32,33,35,36,37,39,40,41,43,44,45,47,48,50,51,52,54,55,57,58,60,61,63,64,66,67,69,70,72,73,75,76,78,80,81,83,85,86,88,90,91,93,95,96
20.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,5,6,7,8,9,10,11,12,13,14,16,17,18,19,20,21,23,24,25,26,28,29,30,31,33,34,35,36,38,39,40,42,43,44,46,47,48,50,51,53,54,55,57,58,60,61,63,64,66,67,69,70,72,73,75,77,78,80,81,83,85,86,88,90,91,93,95
20.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,9,10,12,13,14,15,16,17,18,20,21,22,23,24,25,27,28,29,30,32,33,34,35,37,38,39,41,42,43,45,46,47,49,50,51,53,54,56,57,58,60,61,63,64,66,67,69,70,72,73,75,77,78,80,81,83,85,86,88,90,91,93
21,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,18,19,20,21,22,23,25,26,27,28,29,31,32,33,34,36,37,38,40,41,42,43,45,46,48,49,50,52,53,54,56,57,59,60,62,63,65,66,68,69,71,72,74,75,77,78,80,82,83,85,86,88,90,91
21.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,9,10,11,12,14,15,16,17,18,19,20,21,23,24,25,26,27,29,30,31,32,33,35,36,37,39,40,41,42,44,45,46,48,49,50,52,53,55,56,57,59,60,62,63,65,66,68,69,71,72,74,75,77,78,80,82,83,85,86,88,90
21.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,9,10,11,12,13,14,15,16,17,18,20,21,22,23,24,25,27,28,29,30,31,33,34,35,36,38,39,40,41,43,44,45,47,48,49,51,52,53,55,56,58,59,60,62,63,65,66,68,69,71,72,74,75,77,79,80,82,83,85,87,88
21.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,17,18,19,20,21,22,23,25,26,27,28,29,30,32,33,34,35,37,38,39,40,42,43,44,46,47,48,50,51,52,54,55,56,58,59,61,62,64,65,66,68,69,71,72,74,76,77,79,80,82,83,85,87
21.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,11,12,13,14,15,16,17,18,19,20,21,23,24,25,26,27,28,30,31,32,33,34,36,37,38,39,41,42,43,45,46,47,48,50,51,53,54,55,57,58,59,61,62,64,65,67,68,70,71,73,74,76,77,79,80,82,83,85
22,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,19,20,21,22,23,24,25,26,28,29,30,31,32,34,35,36,37,38,40,41,42,44,45,46,47,49,50,51,53,54,55,57,58,60,61,62,64,65,67,68,70,71,73,74,76,77,79,80,82,84
22.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,10,11,12,13,15,16,17,18,19,20,21,22,23,24,26,27,28,29,30,31,33,34,35,36,38,39,40,41,43,44,45,46,48,49,50,52,53,54,56,57,58,60,61,63,64,66,67,68,70,71,73,74,76,77,79,80,82
22.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,23,24,25,26,27,28,29,31,32,33,34,35,37,38,39,40,42,43,44,45,47,48,49,51,52,53,55,56,57,59,60,61,63,64,66,67,69,70,71,73,74,76,77,79,81
22.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,18,19,20,21,22,23,24,25,26,27,29,30,31,32,33,34,36,37,38,39,41,42,43,44,46,47,48,49,51,52,53,55,56,57,59,60,62,63,64,66,67,69,70,72,73,75,76,78,79
22.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,26,27,28,29,30,31,32,34,35,36,37,38,40,41,42,43,45,46,47,48,50,51,52,54,55,56,58,59,60,62,63,65,66,67,69,70,72,73,75,76,78
23,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,22,23,24,25,26,27,28,29,30,32,33,34,35,36,37,39,40,41,42,44,45,46,47,49,50,51,53,54,55,56,58,59,61,62,63,65,66,68,69,70,72,73,75,76
23.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,6,7,7,8,9,10,11,12,13,15,16,17,18,19,20,21,22,23,24,25,26,27,28,30,31,32,33,34,35,37,38,39,40,41,43,44,45,46,48,49,50,51,53,54,55,57,58,59,61,62,63,65,66,68,69,71,72,73,75
23.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,27,28,29,30,31,32,33,35,36,37,38,39,40,42,43,44,45,47,48,49,50,52,53,54,56,57,58,60,61,62,64,65,66,68,69,71,72,74
23.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,5,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,22,23,24,25,26,27,28,29,30,31,33,34,35,36,37,38,39,41,42,43,44,46,47,48,49,51,52,53,54,56,57,58,60,61,62,64,65,67,68,69,71,72
23.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,31,32,33,34,35,36,37,39,40,41,42,43,45,46,47,48,50,51,52,53,55,56,57,59,60,61,63,64,65,67,68,70,71
24,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,28,29,30,31,32,33,34,35,37,38,39,40,41,42,44,45,46,47,49,50,51,52,54,55,56,57,59,60,61,63,64,65,67,68,70
24.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,10,11,12,13,13,14,15,16,17,18,19,21,22,23,24,25,26,27,28,29,30,31,32,33,35,36,37,38,39,40,41,43,44,45,46,48,49,50,51,52,54,55,56,58,59,60,62,63,64,66,67,68
24.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,3,4,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,33,34,35,36,37,38,39,41,42,43,44,45,47,48,49,50,51,53,54,55,57,58,59,60,62,63,64,66,67
24.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,9,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,29,30,31,32,33,34,35,36,37,39,40,41,42,43,44,46,47,48,49,50,52,53,54,55,57,58,59,61,62,63,65,66
24.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,37,38,39,40,41,42,43,45,46,47,48,49,51,52,53,54,56,57,58,59,61,62,63,65
25,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,5,6,7,8,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,35,36,37,38,39,40,41,42,44,45,46,47,48,50,51,52,53,55,56,57,58,60,61,62,64
25.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,9,10,11,12,13,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,31,32,33,34,35,36,37,38,39,40,42,43,44,45,46,47,49,50,51,52,53,55,56,57,59,60,61,62
25.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,5,6,7,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,40,41,42,43,44,45,46,48,49,50,51,52,54,55,56,57,59,60,61
25.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,9,10,11,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,38,39,40,41,42,43,44,46,47,48,49,50,51,53,54,55,56,58,59,60
25.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,5,6,7,7,8,9,10,11,12,13,14,15,16,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,34,35,36,37,38,39,40,41,42,43,45,46,47,48,49,50,52,53,54,55,57,58,59
26,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,9,10,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,43,44,45,46,47,48,49,51,52,53,54,55,57,58
26.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,5,6,6,7,8,9,10,11,12,13,14,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,41,42,43,44,45,46,47,49,50,51,52,53,54,56,57
26.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,9,9,10,11,12,13,14,15,16,17,18,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,38,39,40,41,42,43,44,45,46,48,49,50,51,52,53,55,56
26.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,5,6,6,7,8,9,10,11,12,12,13,14,15,16,16,17,18,19,20,21,23,24,25,26,26,27,28,29,30,32,33,34,35,36,37,38,39,40,41,42,43,44,45,47,48,49,50,51,52,54,55
26.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,9,9,10,11,12,13,14,15,16,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,45,46,47,48,49,50,51,53,54
27,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,2,2,3,4,5,6,6,7,8,9,10,11,11,12,13,14,15,16,17,18,19,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,42,43,44,45,46,47,48,49,50,52,53
27.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,8,9,10,11,12,13,14,14,15,16,17,18,19,20,21,22,23,24,24,25,26,27,28,29,30,31,32,33,34,35,36,37,39,40,41,42,43,44,45,46,47,48,50,51,52
27.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,5,6,6,7,8,9,10,10,11,12,13,14,15,16,17,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,49,50,51
27.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,8,8,9,10,11,12,13,13,14,15,16,17,18,19,20,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,47,48,49,50
27.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,5,6,6,7,8,9,10,10,11,12,13,14,15,15,16,17,18,19,20,21,22,23,24,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,44,45,46,47,48,49
28,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,3,4,4,5,6,7,7,8,9,10,11,12,12,13,14,15,16,17,18,18,19,20,21,22,23,24,25,26,27,28,29,29,30,31,32,33,34,35,36,37,38,40,41,42,43,44,45,46,47,48
28.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,5,5,6,7,8,9,9,10,11,12,13,14,14,15,16,17,18,19,20,21,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47
28.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,4,5,6,7,7,8,9,10,11,11,12,13,14,15,16,16,17,18,19,20,21,22,23,24,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46
28.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,5,5,6,7,8,9,9,10,11,12,13,13,14,15,16,17,18,19,19,20,21,22,23,24,25,26,27,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45
28.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,4,5,6,7,7,8,9,10,11,11,12,13,14,15,15,16,17,18,19,20,21,21,22,23,24,25,26,27,28,29,30,31,32,33,33,34,35,36,37,38,39,40,41,43,44,45
29,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,5,5,6,7,8,9,9,10,11,12,13,13,14,15,16,17,17,18,19,20,21,22,23,24,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44
29.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,4,4,5,6,7,7,8,9,10,10,11,12,13,14,14,15,16,17,18,19,19,20,21,22,23,24,25,26,27,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43
29.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,4,5,5,6,7,8,8,9,10,11,12,12,13,14,15,16,16,17,18,19,20,21,21,22,23,24,25,26,27,28,29,30,30,31,32,33,34,35,36,37,38,39,40,41,42
29.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,5,6,7,7,8,9,10,10,11,12,13,14,14,15,16,17,18,18,18,19,20,22,23,24,24,25,26,27,28,29,30,31,32,33,34,34,35,36,37,38,39,40,41
29.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,4,4,5,6,7,8,8,9,10,11,11,12,13,14,15,15,16,17,18,19,20,20,21,22,23,24,25,26,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41
30,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,5,6,7,7,8,9,10,10,11,12,13,13,14,15,16,17,17,18,19,20,21,22,22,23,24,25,26,27,28,28,29,30,31,32,33,34,35,36,37,38,39,40
30.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,4,4,5,6,7,8,8,9,10,11,11,12,13,14,14,15,16,17,18,19,19,20,21,22,23,24,24,25,26,27,28,29,30,31,31,32,33,34,35,36,37,38,39
30.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,5,6,7,7,8,9,9,10,11,12,12,13,14,15,16,16,17,18,19,20,20,21,22,23,24,25,26,26,27,28,29,30,31,32,33,34,34,35,36,37,38
30.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,4,5,5,6,7,8,8,9,10,11,11,12,13,14,14,15,16,17,17,18,19,20,21,22,22,23,24,25,26,27,28,28,29,30,31,32,33,34,35,36,37,38
30.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,5,6,7,7,8,9,9,10,11,12,12,13,14,15,15,16,17,18,19,19,20,21,22,23,24,24,25,26,27,28,29,30,30,31,32,33,34,35,36,37
31,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,4,5,5,6,7,8,8,9,10,10,11,12,13,13,14,15,16,17,17,18,19,20,20,21,22,23,24,25,25,26,27,28,29,30,31,32,32,33,34,35,36
31.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,4,4,5,6,6,7,8,9,9,10,11,12,12,13,14,15,15,16,17,18,18,19,20,21,22,22,23,24,25,26,27,27,28,29,30,31,32,33,34,35,35
31.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,5,5,6,7,8,8,9,10,10,11,12,13,13,14,15,16,16,17,18,19,19,20,21,22,23,24,24,25,26,27,28,29,29,30,31,32,33,34,35
31.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,4,4,5,6,6,7,8,9,9,10,11,11,12,13,14,15,15,16,17,17,18,19,20,21,21,22,23,24,25,25,26,27,28,29,30,31,31,32,33,34
31.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,3,4,5,5,6,7,8,8,9,10,10,11,12,12,13,14,15,15,16,17,18,18,19,20,21,22,22,23,24,25,26,27,27,28,29,30,31,32,33,33
32,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,4,4,5,6,6,7,8,9,9,10,11,11,12,13,14,14,15,16,16,17,18,19,20,20,21,22,23,24,24,25,26,27,28,28,29,30,31,32,33
32.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,3,4,5,5,6,7,7,8,9,10,10,11,12,12,13,14,15,15,16,17,18,18,19,20,21,21,22,23,24,25,25,26,27,28,29,30,30,31,32
32.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,4,5,6,6,7,8,8,9,10,11,11,12,13,13,14,15,16,16,17,18,19,19,20,21,22,22,23,24,25,26,26,27,28,29,30,31,31
32.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,4,5,5,6,7,7,8,9,9,10,11,12,12,13,14,14,15,16,17,17,18,19,20,20,21,22,23,24,24,25,26,27,28,28,29,30,31
32.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,5,5,6,6,7,8,8,9,10,10,11,12,13,13,14,15,15,16,17,18,18,19,20,21,21,22,23,24,25,25,26,27,28,29,29,30
33,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,4,4,5,5,6,7,7,8,9,9,10,11,12,12,13,14,14,15,16,16,17,18,19,19,20,21,22,22,23,24,25,26,26,27,28,29,30
33.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,3,3,4,5,5,6,6,7,8,8,9,10,10,11,12,12,13,14,15,15,16,17,17,18,19,19,20,21,22,23,23,24,25,26,27,27,28,29
33.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,4,4,5,5,6,7,7,8,9,9,10,10,11,12,13,13,14,15,16,16,17,18,18,19,20,21,21,22,23,24,25,25,26,27,28,29
33.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,5,5,6,6,7,8,8,9,10,10,11,12,12,13,14,14,15,16,17,17,18,19,19,20,21,22,22,23,24,25,26,26,27,28
33.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,6,6,7,7,8,9,9,10,11,11,12,13,13,14,15,15,16,17,18,18,19,20,20,21,22,23,23,24,25,26,27,27
34,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,3,4,5,5,6,6,7,8,8,9,10,10,11,12,12,13,14,14,15,16,16,17,18,19,19,20,21,21,22,23,24,25,25,26,27
34.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,6,6,7,7,8,9,9,10,11,11,12,13,13,14,15,15,16,17,17,18,19,20,20,21,22,22,23,24,25,26,26
34.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,3,4,5,5,6,6,7,8,8,9,10,10,11,12,12,13,14,14,15,16,16,17,18,18,19,20,21,21,22,23,23,24,25,26
34.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,4,5,6,6,7,7,8,9,9,10,11,11,12,13,13,14,15,15,16,17,17,18,19,19,20,21,22,22,23,24,24,25
34.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,5,5,6,6,7,8,8,9,10,10,11,11,12,13,13,14,15,15,16,17,18,18,19,20,20,21,22,23,23,24,25
35,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,4,5,6,6,7,7,8,9,9,10,10,11,12,12,13,14,14,15,16,16,17,18,18,19,20,21,21,22,23,23,24
35.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,5,6,6,7,8,8,9,10,10,11,11,12,13,13,14,15,15,16,17,17,18,19,19,20,21,22,22,23,24
35.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,3,4,4,5,6,6,7,7,8,9,9,10,10,11,12,12,13,14,14,15,16,16,17,18,18,19,20,20,21,22,23,23
35.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,5,6,6,7,8,8,9,9,10,11,11,12,13,13,14,15,15,16,17,17,18,19,19,20,21,21,22,23
35.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,3,4,4,5,6,6,7,7,8,9,9,10,10,11,12,12,13,14,14,15,15,16,17,17,18,19,20,20,21,22,22
36,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,5,6,6,7,8,8,9,9,10,11,11,12,13,13,14,14,15,16,16,17,18,18,19,20,20,21,22
36.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,6,6,7,7,8,9,9,10,10,11,12,12,13,13,14,15,15,16,17,17,18,19,19,20,21,21
36.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,4,5,5,6,6,7,8,8,9,9,10,11,11,12,12,13,14,14,15,16,16,17,18,18,19,20,20,21
36.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,5,5,6,6,7,7,8,9,9,10,10,11,11,12,13,13,14,15,15,16,17,17,18,18,19,20,20
36.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,2,2,3,3,4,4,5,5,6,6,7,8,8,9,9,10,11,11,12,12,13,14,14,15,15,16,17,17,18,19,19,20
37,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,5,5,6,6,7,7,8,8,9,10,10,11,11,12,13,13,14,14,15,16,16,17,18,18,19,20
37.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,6,7,8,8,9,9,10,11,11,12,12,13,14,14,15,15,16,17,17,18,19,19
37.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,5,6,6,7,7,8,8,9,10,10,11,11,12,13,13,14,14,15,16,16,17,18,18,19
37.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,7,7,8,8,9,9,10,10,11,12,12,13,13,14,15,15,16,16,17,18,18
37.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,3,3,4,4,5,5,6,6,7,7,8,8,9,10,10,11,11,12,12,13,14,14,15,16,16,17,17,18
38,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,7,7,8,8,9,9,10,10,11,12,12,13,13,14,15,15,16,16,17,18
38.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,10,10,11,11,12,12,13,14,14,15,15,16,17,17
38.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,7,7,8,8,9,9,10,10,11,12,12,13,13,14,14,15,16,16,17
38.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,10,10,11,11,12,12,13,14,14,15,15,16,16
38.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,0,1,1,2,2,3,3,4,4,5,5,6,7,7,8,8,9,9,10,10,11,11,12,13,13,14,14,15,16,16
39,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,11,11,12,12,13,13,14,15,15,16
39.2,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,13,13,14,14,15,15
39.4,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,7,7,8,8,9,9,9,10,11,11,12,12,13,13,14,14,15
39.6,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,14,14,15
39.8,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,11,11,12,12,13,13,14,14
40,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,,0,1,1,2,2,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13,14
````

### `app/src/main/assets/tables/vp_table.csv`

````csv
Temp_C,0.0,0.1,0.2,0.3,0.4,0.5,0.6,0.7,0.8,0.9
-60,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01
-59,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01
-58,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01,0.01
-57,0.02,0.02,0.02,0.02,0.02,0.02,0.01,0.01,0.01,0.01
-56,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02
-55,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02
-54,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02,0.02
-53,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.02,0.02,0.02
-52,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.03
-51,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.03,0.03
-50,0.04,0.04,0.04,0.04,0.04,0.04,0.04,0.04,0.04,0.04
-49,0.04,0.04,0.04,0.04,0.04,0.04,0.04,0.04,0.04,0.04
-48,0.05,0.05,0.05,0.05,0.05,0.05,0.05,0.05,0.05,0.05
-47,0.06,0.06,0.06,0.05,0.05,0.05,0.05,0.05,0.05,0.05
-46,0.06,0.06,0.06,0.06,0.06,0.06,0.06,0.06,0.06,0.06
-45,0.07,0.07,0.07,0.07,0.07,0.07,0.07,0.07,0.07,0.06
-44,0.08,0.08,0.08,0.08,0.08,0.08,0.08,0.07,0.07,0.07
-43,0.09,0.09,0.09,0.09,0.09,0.09,0.08,0.08,0.08,0.08
-42,0.10,0.10,0.10,0.10,0.10,0.10,0.10,0.09,0.09,0.09
-41,0.11,0.11,0.11,0.11,0.11,0.11,0.11,0.11,0.10,0.10
-40,0.13,0.13,0.13,0.12,0.12,0.12,0.12,0.12,0.12,0.12
-39,0.14,0.14,0.14,0.14,0.14,0.14,0.13,0.13,0.13,0.13
-38,0.16,0.16,0.16,0.16,0.15,0.15,0.15,0.15,0.15,0.15
-37,0.18,0.18,0.18,0.17,0.17,0.17,0.17,0.17,0.16,0.16
-36,0.20,0.20,0.20,0.19,0.19,0.19,0.19,0.19,0.18,0.18
-35,0.22,0.22,0.22,0.22,0.21,0.21,0.21,0.21,0.20,0.20
-34,0.25,0.25,0.24,0.24,0.24,0.24,0.23,0.23,0.23,0.23
-33,0.28,0.27,0.27,0.27,0.27,0.26,0.26,0.26,0.25,0.25
-32,0.31,0.30,0.30,0.30,0.30,0.29,0.29,0.29,0.28,0.28
-31,0.34,0.34,0.33,0.33,0.33,0.32,0.32,0.32,0.31,0.31
-30,0.38,0.38,0.37,0.37,0.36,0.36,0.36,0.35,0.35,0.35
-29,0.42,0.42,0.41,0.41,0.40,0.40,0.40,0.39,0.39,0.38
-28,0.47,0.46,0.46,0.45,0.45,0.44,0.44,0.43,0.43,0.43
-27,0.52,0.51,0.51,0.50,0.50,0.49,0.49,0.48,0.48,0.47
-26,0.57,0.57,0.56,0.55,0.55,0.54,0.54,0.53,0.53,0.52
-25,0.63,0.63,0.62,0.61,0.61,0.60,0.60,0.59,0.58,0.58
-24,0.70,0.69,0.68,0.68,0.67,0.66,0.66,0.65,0.65,0.64
-23,0.77,0.76,0.76,0.75,0.74,0.73,0.73,0.72,0.71,0.71
-22,0.85,0.84,0.83,0.83,0.82,0.81,0.80,0.79,0.79,0.78
-21,0.94,0.93,0.92,0.91,0.90,0.89,0.88,0.88,0.87,0.86
-20,1.03,1.02,1.01,1.00,0.99,0.98,0.97,0.96,0.96,0.95
-19,1.13,1.12,1.11,1.10,1.09,1.08,1.07,1.06,1.05,1.04
-18,1.25,1.24,1.23,1.21,1.20,1.19,1.18,1.17,1.16,1.15
-17,1.37,1.36,1.35,1.33,1.32,1.31,1.30,1.28,1.27,1.26
-16,1.51,1.49,1.48,1.46,1.45,1.44,1.42,1.41,1.40,1.38
-15,1.65,1.64,1.62,1.61,1.59,1.58,1.56,1.55,1.53,1.52
-14,1.81,1.79,1.78,1.76,1.75,1.73,1.71,1.70,1.68,1.67
-13,1.98,1.97,1.95,1.93,1.91,1.89,1.88,1.86,1.84,1.83
-12,2.17,2.15,2.13,2.11,2.09,2.08,2.06,2.04,2.02,2.00
-11,2.38,2.35,2.33,2.31,2.29,2.27,2.25,2.23,2.21,2.19
-10,2.60,2.57,2.55,2.53,2.51,2.48,2.46,2.44,2.42,2.40
-9,2.84,2.81,2.79,2.76,2.74,2.71,2.69,2.67,2.64,2.62
-8,3.10,3.07,3.04,3.02,2.99,2.97,2.94,2.91,2.89,2.86
-7,3.38,3.35,3.32,3.29,3.26,3.24,3.21,3.18,3.15,3.12
-6,3.69,3.65,3.62,3.59,3.56,3.53,3.50,3.47,3.44,3.41
-5,4.01,3.98,3.95,3.91,3.88,3.85,3.81,3.78,3.75,3.72
-4,4.37,4.33,4.30,4.26,4.23,4.19,4.15,4.12,4.08,4.05
-3,4.76,4.72,4.68,4.64,4.60,4.56,4.52,4.49,4.45,4.41
-2,5.17,5.13,5.09,5.05,5.00,4.96,4.92,4.88,4.84,4.80
-1,5.62,5.58,5.53,5.49,5.44,5.39,5.35,5.31,5.26,5.22
-0,6.11,6.06,6.01,5.96,5.91,5.86,5.81,5.76,5.72,5.67
0,6.11,6.15,6.20,6.24,6.29,6.33,6.38,6.43,6.47,6.52
1,6.57,6.61,6.66,6.71,6.76,6.81,6.86,6.90,6.95,7.00
2,7.05,7.11,7.16,7.21,7.26,7.31,7.36,7.42,7.47,7.52
3,7.58,7.63,7.68,7.74,7.79,7.85,7.90,7.96,8.02,8.07
4,8.13,8.19,8.24,8.30,8.36,8.42,8.48,8.54,8.60,8.66
5,8.72,8.78,8.84,8.90,8.97,9.03,9.09,9.15,9.22,9.28
6,9.35,9.41,9.48,9.54,9.61,9.67,9.74,9.81,9.88,9.94
7,10.01,10.08,10.15,10.22,10.29,10.36,10.43,10.51,10.58,10.65
8,10.72,10.79,10.87,10.94,11.02,11.09,11.17,11.24,11.32,11.40
9,11.47,11.55,11.63,11.71,11.79,11.87,11.95,12.03,12.11,12.20
10,12.27,12.35,12.44,12.52,12.61,12.69,12.77,12.86,12.95,13.03
11,13.12,13.21,13.29,13.38,13.47,13.56,13.65,13.74,13.83,13.93
12,14.02,14.11,14.20,14.30,14.39,14.49,14.58,14.68,14.77,14.87
13,14.97,15.07,15.17,15.27,15.37,15.47,15.57,15.67,15.77,15.87
14,15.98,16.08,16.19,16.29,16.40,16.50,16.61,16.72,16.83,16.93
15,17.04,17.15,17.26,17.38,17.49,17.60,17.71,17.83,17.94,18.06
16,18.17,18.29,18.41,18.52,18.64,18.76,18.88,19.00,19.12,19.25
17,19.37,19.49,19.61,19.74,19.86,19.99,20.12,20.24,20.37,20.50
18,20.63,20.76,20.89,21.02,21.15,21.29,21.42,21.56,21.69,21.83
19,21.96,22.10,22.24,22.38,22.52,22.66,22.80,22.94,23.09,23.23
20,23.37,23.52,23.66,23.81,23.96,24.11,24.26,24.41,24.56,24.71
21,24.86,25.01,25.17,25.32,25.48,25.63,25.79,25.95,26.11,26.27
22,26.43,26.59,26.75,26.92,27.08,27.25,27.41,27.58,27.75,27.92
23,28.09,28.26,28.43,28.60,28.77,28.95,29.12,29.30,29.47,29.65
24,29.83,30.01,30.19,30.37,30.55,30.74,30.92,31.11,31.29,31.48
25,31.67,31.86,32.05,32.24,32.43,32.63,32.82,33.02,33.21,33.41
26,33.61,33.81,34.01,34.21,34.41,34.61,34.82,35.03,35.23,35.44
27,35.65,35.86,36.07,36.28,36.49,36.71,36.92,37.14,37.36,37.58
28,37.80,38.02,38.24,38.46,38.69,38.91,39.14,39.37,39.59,39.82
29,40.05,40.29,40.52,40.75,40.99,41.23,41.47,41.71,41.95,42.19
30,42.43,42.67,42.92,43.17,43.41,43.66,43.91,44.17,44.42,44.67
31,44.93,45.18,45.44,45.70,45.96,46.22,46.49,46.75,47.02,47.28
32,47.55,47.82,48.09,48.36,48.64,48.91,49.19,49.47,49.75,50.03
33,50.31,50.59,50.87,51.16,51.45,51.74,52.03,52.32,52.61,52.90
34,53.20,53.50,53.80,54.10,54.40,54.70,55.00,55.31,55.62,55.93
35,56.24,56.55,56.86,57.18,57.49,57.81,58.13,58.45,58.77,59.10
36,59.42,59.75,60.08,60.41,60.74,61.07,61.41,61.74,62.08,62.42
37,62.76,63.11,63.45,63.80,64.14,64.49,64.84,65.20,65.55,65.91
38,66.26,66.62,66.99,67.35,67.71,68.08,68.45,68.81,69.19,69.56
39,69.93,70.31,70.69,71.07,71.45,71.83,72.22,72.61,72.99,73.39
40,73.78,74.17,74.57,74.97,75.37,75.77,76.17,76.57,76.98,77.39
41,77.80,78.21,78.63,79.05,79.47,79.89,80.31,80.73,81.16,81.59
42,82.01,82.45,82.88,83.32,83.75,84.19,84.64,85.08,85.53,85.97
43,86.42,86.87,87.33,87.79,88.24,88.70,89.17,89.63,90.09,90.56
44,91.03,91.51,91.98,92.46,92.94,93.42,93.90,94.39,94.87,95.36
45,95.85,96.35,96.85,97.34,97.84,98.35,98.85,99.36,99.87,100.38
46,100.89,101.41,101.93,102.45,102.97,103.50,104.03,104.56,105.09,105.62
47,106.16,106.70,107.24,107.78,108.33,108.88,109.43,109.98,110.54,111.10
48,111.66,112.22,112.79,113.36,113.93,114.50,115.07,115.65,116.23,116.81
49,117.40,117.99,118.58,119.17,119.77,120.37,120.97,121.57,122.18,122.79
50,123.40,124.01,124.63,125.25,125.87,126.49,127.12,127.75,128.38,129.01
````

