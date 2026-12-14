# Task Pack 01 — CRITICAL Bugs & Safety-Critical Fixes (`com.synoptic.logbook`)

> **Execution Order:** Run this pack **first**. Commit and verify `./gradlew testDebugUnitTest` passes before moving to Pack 02.
> **Strict Guardrail:** Zero visual/UI regression. Do not change colors, typography, spacing, animations, or any of the 13 non-negotiable features.

---

## C1. Silent Room Record Overwrite Across Synoptic Hours & `switchToSlot()` Suspension Bleed
- **Files:** `ObservationViewModel.kt` (`switchToSlot`, `selectHour`, `setManualDate`, `persistCurrentSheet`)
- **Problem:**
  1. `persistCurrentSheet` computes `targetId = existing?.id ?: editingId.value.takeIf { editingDate.value == targetDate } ?: 0L` — ignoring `synopticHourUtc`.
  2. `selectHour()` / `setManualDate()` mutate `manualHour`/`manualDate` *before* `switchToSlot()` flushes, and `switchToSlot()` mutates `activeSlotDate`/`activeSlotHour` *before* suspending on `dao.findByDateAndHour(...)`. If `flushSave()` or auto-save fires during suspension, it overwrites the previous hour's record with `INSERT OR REPLACE`.
- **Required Fix:**
  1. Inside `persistCurrentSheet` (under `saveMutex`), resolve `targetId` strictly from `existing?.id ?: 0L` (since `(dateUtc, synopticHourUtc)` is a composite `UNIQUE` index).
  2. Guard `switchToSlot()` with `saveMutex.withLock` (extracting an internal `persistLocked(targetDate, targetHour)` helper so `switchToSlot` doesn't deadlock on `saveMutex`).
  3. Flush the old slot (`oldDate = selectedDate`, `oldHour = selectedHour`) **before** mutating `manualHour`, `manualDate`, `activeSlotDate`, or `activeSlotHour`.
  4. Query `dao.findByDateAndHour(targetDate, targetHour)`, then atomically update `manualHour`, `manualDate`, `activeSlotDate`, `activeSlotHour`, and either `loadRecord(...)` or `clearFieldsOnly()`.
  5. Update `selectHour(hour: String?)` and `setManualDate(dateUtc: String?)` to pass `newManualHour` / `newManualDate` into `switchToSlot(...)` instead of mutating them beforehand.

---

## C2. `isLoadingRecord` Synchronous Boolean Defeated by Asynchronous `snapshotFlow`
- **Files:** `ObservationViewModel.kt` (`isLoadingRecord`, `init` collectors, `loadRecord`, `clearFieldsOnly`)
- **Problem:** `loadRecord()` sets `isLoadingRecord = true`, writes all 26 `MutableState`s, and sets `isLoadingRecord = false` synchronously. `snapshotFlow` emits asynchronously *after* the snapshot commits, when `isLoadingRecord` is already `false`—causing the psychrometric and barometric collectors to immediately overwrite manually edited `dewPoint`, `rh`, `vapourPressure`, and `mslp` values and trigger an unwanted auto-save.
- **Required Fix:**
  1. Replace `isLoadingRecord` with snapshot-tracked baseline pairs:
     ```kotlin
     private val loadedPsychroInputs = mutableStateOf<Pair<String, String>?>(null)
     private val loadedBaroInputs = mutableStateOf<Pair<String, String>?>(null)
     ```
  2. In `loadRecord(e, ...)`, set:
     ```kotlin
     loadedPsychroInputs.value = e.dryBulbC to e.wetBulbC
     loadedBaroInputs.value = e.dryBulbC to e.slp
     ```
  3. In `clearFieldsOnly()`, set both to `"" to ""`.
  4. In the psychrometric `snapshotFlow` collector, observe `Triple(dryBulb.value, wetBulb.value, loadedPsychroInputs.value)`. If `loaded != null && dbStr == loaded.first && wbStr == loaded.second`, return without recalculating; otherwise clear `loadedPsychroInputs.value = null` and compute.
  5. Do the exact same for the barometric `snapshotFlow` collector with `loadedBaroInputs`.

---

## C3. `roundToNearestPointTwo(-0.1)` Produces IEEE `-0.0` (`"-0.0"` Key Miss)
- **Files:** `MeteorologicalCalculator800.kt` (`roundToNearestPointTwo`)
- **Problem:** `roundToNearestPointTwo(-0.1)` builds `"-0.0".toDouble()`, which is IEEE `-0.0`. `String.format(Locale.US, "%.1f", -0.0)` returns `"-0.0"`, which misses `"0.0"` in `dpTable`/`rhTable`, breaking any observation with `-0.1°C` Dry Bulb or Wet Bulb.
- **Required Fix:**
  Replace `roundToNearestPointTwo` with integer-tenths math and normalize `-0.0` to `0.0`:
  ```kotlin
  fun roundToNearestPointTwo(value: Double): Double {
      val tenths = (value * 10.0).roundToInt()
      val evenTenths = if (tenths % 2 != 0) {
          if (tenths > 0) tenths - 1 else tenths + 1
      } else {
          tenths
      }
      return if (evenTenths == 0) 0.0 else evenTenths / 10.0
  }
  ```

---

## C4. `calculateMslp` Fails at `SLP = 866.0` & `mslpDiff = 16/17` + CSV Typos in `dew_point_high.csv`
- **Files:** `MeteorologicalCalculator800.kt` (`calculateMslp`), `app/src/main/assets/tables/dew_point_high.csv`
- **Problem:**
  1. `calculateMslp` fetches `nextMslp = row.values[nextCol] ?: return null` *before* checking `if (pressureDiff == 0.0) return baseMslp`, so `SLP = 866.0` returns `null`.
  2. Cold rows (`-21.9°C` to `-18.0°C`) at high SLP (`854–866 hPa`) have `nextMslp - baseMslp` equal to `16` or `17`, which are missing from `correction_table.csv` (`18..23`), returning `null`.
  3. `dew_point_high.csv` has clear typos:
     - Row `29.5`, col `27.0`: `16.2` (should be `26.2`)
     - Row `32.0`, col `22.5`: `16.3` (should be `18.3`)
     - Row `32.5`, cols `23.5, 24.0, 24.5`: `19.2, 19.8, 20.6` (non-monotonic vs row `33.0`: `19.6, 20.4, 21.2`)
     - Row `44.5`: completely empty row
- **Required Fix:**
  1. In `calculateMslp`, check `if (pressureDiff == 0.0) return baseMslp` *before* looking up `nextCol`.
  2. Add a linear interpolation fallback when `corrections[pressureDiffKey]?.get(diffCol)` is `null`:
     ```kotlin
     val correction = corrections[pressureDiffKey]?.get(diffCol)
         ?: ((mslpDiff * pressureDiff / 2.0) * 10.0).roundToInt() / 10.0
     ```
  3. Fix the typos in `dew_point_high.csv` (`29.5/27.0 -> 26.2`, `32.0/22.5 -> 18.3`, verify/fix `32.5` cols `23.5–24.5`, remove empty `44.5` row).

---

## C5. Hardcoded Release Signing Credentials in Gradle & Repo
- **Files:** `app/build.gradle.kts`, `.gitignore`, `.github/workflows/release.yml`
- **Problem:** `storePassword = "synoptic123"` and `keyPassword = "synoptic123"` are hardcoded in `app/build.gradle.kts` and `*.jks` is not in `.gitignore`.
- **Required Fix:**
  1. Add `*.jks` and `*.keystore` to `.gitignore`.
  2. Update `app/build.gradle.kts` to read `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` from `System.getenv(...)` (with a safe fallback to `local.properties` for local builds).
  3. Update `.github/workflows/release.yml` to decode `secrets.KEYSTORE_BASE64` into `app/synoptic_release.jks` when present and pass signing env vars to `./gradlew assembleRelease`.

---

## Verification & Tests to Add
1. Add unit tests in `MeteorologicalCalculator800Test.kt` for:
   - `roundToNearestPointTwo(-0.1) == 0.0` and `calculatePsychrometrics(-0.1, -0.1)` / `(2.0, -0.1)` non-null.
   - `calculateMslp(10.8, 866.0)` non-null and `calculateMslp(-20.5, 864.5)` non-null (`mslpDiff = 16`).
   - Monotonicity check across all rows/cols of `dew_point_high.csv`.
2. Run `./gradlew testDebugUnitTest` and confirm 100% pass.