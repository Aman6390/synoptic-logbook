# Task Pack 02 — HIGH Priority Bugs, Races & Leaks (`com.synoptic.logbook`)

> **Prerequisite:** Pack 01 (`01_CRITICAL_FIXES.md`) is completed and committed.
> **Strict Guardrail:** Zero visual/UI regression. Preserve all 13 non-negotiable features.

---

## H1. `MeteorologicalCalculator800.isLoaded` Startup Race & JMM Visibility
- **Files:** `MeteorologicalCalculator800.kt`, `ObservationViewModel.kt`
- **Problem:** `isLoaded` is a non-`@Volatile`, non-reactive `Boolean`. If a user types `dryBulb`/`wetBulb`/`slp` before `Dispatchers.IO` finishes `loadTables()`, calculation is silently skipped and never re-runs when loading finishes.
- **Required Fix:**
  1. In `MeteorologicalCalculator800`, add:
     ```kotlin
     private val _isLoadedFlow = MutableStateFlow(false)
     val isLoadedFlow: StateFlow<Boolean> = _isLoadedFlow
     @Volatile var isLoaded: Boolean = false
         private set
     suspend fun awaitLoaded() {
         if (!isLoaded) _isLoadedFlow.first { it }
     }
     ```
     Set `isLoaded = true` and `_isLoadedFlow.value = true` at the end of `loadTablesFromStreams`.
  2. In `ObservationViewModel.init`, replace `if (MeteorologicalCalculator800.isLoaded)` with `MeteorologicalCalculator800.awaitLoaded()` in both the psychrometric and barometric `collectLatest` blocks.

---

## H2. 30-Second Clock Ticker & `onResume()` Hijack Manual Date Back to Today
- **Files:** `ObservationViewModel.kt`, `MainActivity.kt` (`SynopticHourCapsule`)
- **Problem:** The 30s ticker and `onResume()` only check `manualHour.value == null` (`isAuto`), ignoring `manualDate.value != null`. Selecting a past date without changing the hour causes the app to yank the user back to today within 30 seconds.
- **Required Fix:**
  1. In `ObservationViewModel`, gate both the 30s ticker and `onResume()` on `manualHour.value == null && manualDate.value == null && viewIndex.value == null`.
  2. In `MainActivity.kt`, pass `isAuto = vm.isAuto && vm.isAutoDate` to `SynopticHourCapsule` so the capsule accurately shows `MANUAL` whenever either date or hour is manually overridden.

---

## H3. Screen Lock Bypass via Mini Notepad, `SideNotepadPanel` & Navigation Drawer
- **Files:** `MainActivity.kt` (`ModalNavigationDrawer`, `LogbookScreen` top bar, `SideNotepadPanel`, `CustomBoxItem`)
- **Problem:** When `vm.isScreenLocked.value == true`, the Mini Notepad button, Menu button, Drawer swipe gesture, and all controls inside `SideNotepadPanel` remain interactive—allowing accidental edits/deletes while locked.
- **Required Fix:**
  1. Set `gesturesEnabled = !vm.isScreenLocked.value` on `ModalNavigationDrawer`.
  2. Disable the Menu `IconButton` and Mini Notepad `IconButton` when `vm.isScreenLocked.value` is `true` (and if `SideNotepadPanel` is open when locking, close it in `onLock`).
  3. Inside `SideNotepadPanel` and `CustomBoxItem`, read `val isLocked = LocalIsScreenLocked.current` and enforce `readOnly = isLocked` on text fields and `enabled = !isLocked` on `+ Add Box`, delete box, quick tags, `+ UTC Stamp`, and `Clear text`.

---

## H4. `FocusRequester.requestFocus()` Crash Risk & Keyboard Obscuring `OptionMatrixSheet`
- **Files:** `MainActivity.kt` (`advance` in `LogbookScreen`)
- **Problem:** Calling `requesters[nextKey]?.requestFocus()` on a hidden/animating `AnimatedVisibility` field throws `IllegalStateException`. Advancing into a picker field focuses the read-only input instead of dismissing the IME, leaving the keyboard covering `OptionMatrixSheet`.
- **Required Fix:**
  Update `advance(from: FKey)`:
  ```kotlin
  fun advance(from: FKey) {
      val nextKey = resolveNextFocusTarget(from, visibleChain, cursorOverrides)
      if (nextKey == null) {
          focusManager.clearFocus()
          return
      }
      when (nextKey) {
          FKey.WIND_DIR -> { focusManager.clearFocus(); showWindPicker.value = true }
          FKey.GROUND -> { focusManager.clearFocus(); showGroundPicker.value = true }
          FKey.LOW_OKTA -> { focusManager.clearFocus(); showLowOktaPicker.value = true }
          FKey.MED_OKTA -> { focusManager.clearFocus(); showMedOktaPicker.value = true }
          FKey.HIGH_OKTA -> { focusManager.clearFocus(); showHighOktaPicker.value = true }
          FKey.TOTAL_CLOUD -> { focusManager.clearFocus(); showTotalOktaPicker.value = true }
          else -> runCatching { requesters[nextKey]?.requestFocus() }
      }
  }
  ```

---

## H5. `deleteCurrentRecord()` Races with Debounced Auto-Save ("Zombie Record")
- **Files:** `ObservationViewModel.kt` (`deleteCurrentRecord`)
- **Problem:** `deleteCurrentRecord()` calls `dao.deleteById(id)` without acquiring `saveMutex`, allowing an in-flight 500 ms auto-save to resurrect the deleted record.
- **Required Fix:**
  Wrap the entire delete + `clearSheet()` flow inside `saveMutex.withLock { ... }`.

---

## H6. `UpdateManager.downloadApk` Connection Leak, Missing HTTP 200 Check, Corrupt Partial APK & IO-Thread Compose State Write
- **Files:** `UpdateManager.kt` (`downloadApk`), `ObservationViewModel.kt` (`startDownloadAndUpdate`)
- **Problem:**
  1. `finalConnection` opened on HTTP redirect is never disconnected in `finally`.
  2. `finalConnection.responseCode` is not checked for `HTTP_OK` (200), and `Location` header is not null-checked.
  3. Partial/failed downloads overwrite `apkFile` directly.
  4. `onProgress` mutates Compose `downloadProgress.value` from `Dispatchers.IO` every 8 KB.
- **Required Fix:**
  1. Track `var activeConn: HttpURLConnection? = null` and disconnect it in `finally`. Handle up to 5 redirects cleanly with null-checked `Location` header.
  2. Return `null` if `activeConn.responseCode != HttpURLConnection.HTTP_OK`.
  3. Stream to `File(updatesDir, "$fileName.tmp")`, verify `totalBytes <= 0 || totalRead == totalBytes`, then atomically `renameTo(apkFile)` (delete `.tmp` on error).
  4. Throttle progress updates (e.g. >= 2% delta or 100%) and dispatch `onProgress` via `withContext(Dispatchers.Main.immediate)`.

---

## H7. `exportCsv` Main-Thread I/O, Broken CSV Escaping & Missing Error Handling
- **Files:** `ObservationViewModel.kt` (`exportCsv`)
- **Problem:** `exportCsv` writes to disk on `Dispatchers.Main`, does not escape quotes in `windDirectionCode`/`groundCondition`, and leaves `lowCloudType`, `mediumCloudType`, `highCloudType` unquoted (commas shift all columns).
- **Required Fix:**
  1. Add `private fun csvEscape(s: String): String = "\"${s.replace("\"", "\"\"")}\""` and apply it to `windDirectionCode`, `lowCloudType`, `mediumCloudType`, `highCloudType`, `groundCondition`, `remarks`, and `customFieldsJson`.
  2. Build the CSV string and write `file.writeText(...)` inside `withContext(Dispatchers.IO)`.
  3. Launch the share chooser back on `Dispatchers.Main` inside a `try/catch` block.

---

## H8. 7 Unclosed `InputStream`/`BufferedReader` Leaks in `MeteorologicalCalculator800`
- **Files:** `MeteorologicalCalculator800.kt` (`loadStandard2DTable`, `loadHigh2DTable`, `loadVpTable`, `loadBarReductionTable`, `loadCorrectionTable`)
- **Problem:** `BufferedReader(InputStreamReader(stream))` is never closed.
- **Required Fix:** Wrap every loader in `stream.bufferedReader().use { reader -> ... }`.

---

## H9. `DecimalField` Blocks Manual 2-Decimal Editing of `Vapour` & Stale Calculated Values
- **Files:** `MainActivity.kt` (`DecimalField`, `LogbookScreen`), `ObservationViewModel.kt` (`init` collectors)
- **Problem:**
  1. `Vapour` is formatted to 2 decimals (`"%.2f"`), but `DecimalField` restricts input to 1 decimal (`^-?\d*(\.\d?)?$`).
  2. When the user edits `dryBulb`/`wetBulb`/`slp` to empty, `wb > db`, or out of range, stale calculated values remain in `dewPoint`/`rh`/`vapourPressure`/`mslp`.
- **Required Fix:**
  1. Add `maxDecimals: Int = 1` to `DecimalField` and pass `maxDecimals = 2` for `Vapour`.
  2. In both `snapshotFlow` collectors (only after verifying the inputs changed from the loaded baseline), clear `dewPoint`/`rh`/`vapourPressure` (or `mslp`) when the inputs become blank, invalid (`wb > db`), or out of table range.

---

## Verification
- Run `./gradlew testDebugUnitTest` and verify all existing + new tests pass.