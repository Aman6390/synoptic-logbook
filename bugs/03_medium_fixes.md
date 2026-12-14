# Task Pack 03 — MEDIUM Priority Fixes (`com.synoptic.logbook`)

> **Prerequisite:** Packs 01 & 02 are completed and committed.
> **Strict Guardrail:** Zero visual/UI regression. Preserve all 13 non-negotiable features.

---

## M1. Startup Load & Auto-Save `viewIndex = null` Desync + `<`/`>` Index Shift
- **Files:** `ObservationViewModel.kt` (`init` startup load, `goOlder`, `goNewer`, `persistCurrentSheet`)
- **Problem:**
  1. Startup `init` loads an existing record without setting `viewIndex.value` (and without checking if the user already typed/navigated).
  2. `goOlder()` / `goNewer()` read `records.value.getOrNull(...)` *before* `persistCurrentSheet()` suspends; if persisting inserts a new row at index 0, all indices shift by `+1`.
- **Required Fix:**
  1. In startup `init`, guard `loadRecord` with `if (!hasAnyData() && viewIndex.value == null && editingId.value == null)` and sync `viewIndex.value` when `records` contains `existing.id`.
  2. In `goOlder()` / `goNewer()`, capture the target record's `id` (or re-resolve `viewIndex` by matching `id` in `records.value`) *after* `persistCurrentSheet()` finishes. If `editingId.value != null && viewIndex.value == null`, resolve the current record's index in `records.value` before stepping older.

---

## M2. `ScreenLockPillButton` TalkBack Accessibility Trap & Stale Lambda Capture
- **Files:** `MainActivity.kt` (`ScreenLockPillButton`)
- **Problem:** TalkBack users cannot perform a 2-second raw pointer hold, and `semantics.onClick` only fires `onShortTapWhileLocked()`, permanently locking them out. Also `pointerInput(isLocked)` captures `onLock`, `onUnlock`, `onShortTapWhileLocked` without `rememberUpdatedState`.
- **Required Fix:**
  1. Wrap `onLock`, `onUnlock`, and `onShortTapWhileLocked` in `rememberUpdatedState(...)`.
  2. Add `onLongClick(label = "Unlock screen") { if (isLocked) { currentOnUnlock(); true } else false }` inside `Modifier.semantics`.

---

## M3. Remove `fallbackToDestructiveMigration()` & Switch to `@Upsert`
- **Files:** `AppDatabase.kt`, `ObservationDao.kt`, `app/build.gradle.kts`
- **Problem:** `.fallbackToDestructiveMigration()` can silently wipe all station observations on a future schema bump, and `OnConflictStrategy.REPLACE` does `DELETE + INSERT` (churning auto-generated PKs).
- **Required Fix:**
  1. Remove `.fallbackToDestructiveMigration()` from `AppDatabase.getInstance`.
  2. Set `exportSchema = true` on `@Database` and configure `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` in `app/build.gradle.kts`.
  3. Change `ObservationDao.insert` to `@Upsert` (Room 2.6.0) or keep `insert` + `@Update` when `targetId != 0L` so existing PKs are never deleted/recreated.

---

## M4. `HourPickerDialog` `DatePickerDialog` Local Timezone & Light Theme Flash
- **Files:** `MainActivity.kt` (`HourPickerDialog`)
- **Problem:** `android.app.DatePickerDialog` ignores `SOFT_DARK` / `GLASS_HUD` (blinding white flash at night) and highlights "Today" in local timezone instead of UTC.
- **Required Fix:**
  Replace `android.app.DatePickerDialog` with Material 3 `DatePickerDialog` + `rememberDatePickerState(initialSelectedDateMillis = ...)` (UTC epoch millis), which natively inherits the active `MaterialTheme` (`LIGHT`, `SOFT_DARK`, `GLASS_HUD`).

---

## M5. `IntegerField` & Custom `INTEGER` Boxes Allow Malformed Multi-Minus Strings & Wrong Keyboard
- **Files:** `MainActivity.kt` (`IntegerField`, `SideNotepadPanel` custom field filter)
- **Problem:** `raw.filter { it.isDigit() || it == '-' }` accepts `"12-3--"` and `IntegerField` uses `KeyboardType.Text` instead of `KeyboardType.Number`.
- **Required Fix:**
  1. In `IntegerField` (used for `Wind kt`, always non-negative), use `KeyboardType.Number` and accept only `raw.all { it.isDigit() }`.
  2. In `SideNotepadPanel` for `CustomFieldType.INTEGER`, validate with precompiled `Regex("^-?\\d*$")`.

---

## M6. `adjustPan` Conflicts with `imePadding()`, and `SideNotepadPanel` Omits `imePadding()`
- **Files:** `AndroidManifest.xml`, `MainActivity.kt` (`SideNotepadPanel`)
- **Problem:** `android:windowSoftInputMode="adjustPan"` prevents clean IME inset dispatch to Compose `imePadding()`, and `SideNotepadPanel`'s scrollable `Column` has no `.imePadding()`, so the keyboard covers the bottom `remarks` field.
- **Required Fix:**
  1. Change `AndroidManifest.xml` `MainActivity` to `android:windowSoftInputMode="adjustResize"`.
  2. Add `.imePadding()` to the scrollable `Column` inside `SideNotepadPanel`.

---

## M7. `ValidationLimits` Edge Cases
- **Files:** `ObservationViewModel.kt` (`rainError`, `isMaxLessThanDb`, `isMaxLessOrEqualToMin`), `MainActivity.kt` (`ValidationLimitsDialog`)
- **Problem:** `rainError` allows negative rain (`-2.0 mm`); `ValidationLimitsDialog` allows saving `min >= max`; `dryBulbError` checks `isMaxLessThanDb` even at intermediate synoptic hours.
- **Required Fix:**
  1. In `rainError`, return `lim.enabled && (v < 0.0 || v > lim.rainMax)`.
  2. Gate `isMaxLessThanDb` and `isMaxLessOrEqualToMin` on `if (!isMainSynoptic) return false`.
  3. In `ValidationLimitsDialog` save handler, normalize `minOf(a, b)` / `maxOf(a, b)` for `db`, `wb`, and `slp` ranges so inverted bounds can never be saved.

---

## Verification
- Run `./gradlew testDebugUnitTest` and verify all tests pass.