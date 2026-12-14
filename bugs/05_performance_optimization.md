# Task Pack 05 — Maximum Speed & Runtime Performance Optimization (`com.synoptic.logbook`)

> **Prerequisite:** Packs 01–04 are completed and committed.
> **NON-NEGOTIABLE MANDATE:** **0% visual regression and 0% functional regression.** Every color, border, corner radius, font size/weight/tracking, padding, spring animation, calculation result, validation rule, lock gesture, and persistence format MUST remain 100% identical.

---

## P1. Flat Primitive `DoubleArray` Grids + Streaming CSV Parser in `MeteorologicalCalculator800`
- **Files:** `MeteorologicalCalculator800.kt`
- **Goal:** Cut cold-start CSV loading from ~150–400 ms (~15 MB transient heap) to ~15–25 ms (~420 KB static arrays), and achieve 0-allocation / <100 ns lookups.
- **Implementation:**
  1. Replace the 5 nested `MutableMap<String, MutableMap<String, Double>>`, `barRows`, and `corrections` maps with an immutable `TablesSnapshot` holding flat `DoubleArray`s (`Double.NaN` for empty cells):
     - `dpStd`, `rhStd`: indexed by `(dbTenths - rowMin10) / 2` and `(wbTenths - colMin10) / 2`
     - `dpHigh`, `rhHigh`: indexed by `(dbTenths - rowMin10) / 5` and `(wbTenths - colMin10) / 5`
     - `vpByTenths`: `DoubleArray(1110)` indexed by `(dpTenths + 600)` for `-60.0..50.9`
     - `barLowers`, `barUppers`, `barGrid`: flat `DoubleArray` for `816..866` (step 2)
     - `corrGrid`: flat `DoubleArray(20 * 6)` for `0.1..2.0` × `18..23`
  2. Stream each CSV line-by-line via `stream.bufferedReader().use { reader -> ... }` using manual `indexOf(',')` scanning instead of `readLines()` + `.split(",")` + `String.format`.
  3. Publish the completed `TablesSnapshot` atomically via `@Volatile private var snapshot: TablesSnapshot? = null` and `_isLoadedFlow.value = true`.
  4. Verify all existing + new `MeteorologicalCalculator800Test` vectors match to exact `0.0001` precision.

---

## P2. Eliminate Full-Screen Compose Recompositions & Per-Keystroke Allocations in `LogbookScreen`
- **Files:** `MainActivity.kt`, `ObservationViewModel.kt`
- **Goal:** Typing in one field should recompose only that field (and any dependent error/diff box), not all 26 fields + 5 section cards + top/sub-header.
- **Implementation:**
  1. Hoist all `Regex(...)` instances to file-level `private val` constants (`REGEX_DECIMAL_1`, `REGEX_DECIMAL_2`, `REGEX_DECIMAL_ANY`, `REGEX_INT_SIGNED`).
  2. In `ObservationViewModel`, back derived getters (`isMainSynoptic`, `pressureChange`, `hasAttachedNotes`, `dryBulbError`, `wetBulbError`, `maxTempError`, `minTempError`, `maxTempSetError`, `minTempSetError`, `slpError`, `pastSlpError`, `rainError`) with `derivedStateOf { ... }` so they only invalidate readers when their output actually changes.
  3. Split `LogbookScreen` into focused, skippable leaf/section composables (`TopBarRow`, `SubHeaderRow`, `SurfaceObservationCard`, `PressureCard`, `MaxMinCard`, `RainGroundCard`, `EvapWaterCard`) so reading `saveStatus.value` or `records.collectAsState()` never recomposes the 26 input fields.
  4. Memoize `focusLinks` with `remember(visibleChain, cursorOverrides)` instead of allocating `Pair` + lambda on every recomposition.
  5. Compute `cellFieldColors()` once per theme inside `LogbookScreen` and provide it via `LocalCellFieldColors = staticCompositionLocalOf<TextFieldColors> { ... }`.
  6. In `HistoryScreen`, hoist `isGlassDark`, `isSoftDark`, and card `BorderStroke` outside `LazyColumn.items`, and `remember(rec)` the formatted summary string.

---

## P3. Zero-Allocation `hasAnyData()` & `currentSignature()`
- **Files:** `ObservationViewModel.kt`
- **Goal:** Eliminate allocating a 26-element `List` + `joinToString` + `entries.sortedBy` on every keystroke inside `snapshotFlow`.
- **Implementation:**
  1. Store `private val allSheetFields: Array<MutableState<String>>` once as a property on `ObservationViewModel`.
  2. Iterate `allSheetFields` with an index loop in `hasAnyData()` and build `currentSignature()` using a pre-sized `StringBuilder(192)`.

---

## P4. Enable Safe Release R8 Shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`)
- **Files:** `app/build.gradle.kts`, `app/proguard-rules.pro`
- **Goal:** Shrink release APK by ~40–55% and speed up ART class loading/JIT on cold start without breaking Room, JSON, or persisted enum `valueOf()`.
- **Implementation:**
  1. In `app/build.gradle.kts` (`buildTypes.release`):
     ```kotlin
     isMinifyEnabled = true
     isShrinkResources = true
     ```
  2. Add to `app/proguard-rules.pro`:
     ```proguard
     # Persisted SharedPreferences enums (resolved via valueOf / values)
     -keep enum com.synoptic.logbook.FKey { *; }
     -keep enum com.synoptic.logbook.AppThemeMode { *; }
     -keep enum com.synoptic.logbook.CustomFieldType { *; }
     -keep enum com.synoptic.logbook.OktaThumbDock { *; }
     -keep enum com.synoptic.logbook.EditableOptionCategory { *; }

     # Room Database, Entity & ViewModel
     -keep class com.synoptic.logbook.AppDatabase { *; }
     -keep class com.synoptic.logbook.AppDatabase_Impl { *; }
     -keep class com.synoptic.logbook.WeatherObservationEntity { *; }
     -keep class com.synoptic.logbook.ObservationViewModel { public <init>(android.app.Application); }
     ```

---

## Verification
1. Run `./gradlew testDebugUnitTest` — 100% pass.
2. Run `./gradlew assembleRelease` — verify R8 completes cleanly with zero missing-class warnings.
3. Smoke-test on device: cold start, rapid typing, 800 mb auto-calc, theme switching, Screen Lock, Mini Notepad, History, CSV export, and OTA check.