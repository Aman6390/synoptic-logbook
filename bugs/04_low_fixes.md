# Task Pack 04 — LOW Priority Polish & Hardening (`com.synoptic.logbook`)

> **Prerequisite:** Packs 01–03 are completed and committed.
> **Strict Guardrail:** Zero visual/UI regression. Preserve all 13 non-negotiable features.

---

## L1. OTA Android 8+ Unknown Sources Dead-End & Hidden Download Error Message
- **Files:** `ObservationViewModel.kt`, `MainActivity.kt` (Update `AlertDialog`)
- **Problem:**
  1. `startDownloadAndUpdate` dismisses `showUpdateDialog` before `UpdateManager.installApk` checks `canRequestPackageInstalls()`. After granting permission in Android Settings and returning to the app, installation never resumes.
  2. If `downloadApk` fails from the launch Update Dialog, `updateStatusMessage` is set but never displayed in the Update Dialog (only in `SettingsDialog`).
- **Required Fix:**
  1. Store `private var pendingInstallApk: File? = null` in `ObservationViewModel`. If `!context.packageManager.canRequestPackageInstalls()`, save `pendingInstallApk = apkFile` and open `ACTION_MANAGE_UNKNOWN_APP_SOURCES`.
  2. In `onResume()` (passing `context` or using `getApplication<Application>()`), if `pendingInstallApk != null && canRequestPackageInstalls()`, clear `pendingInstallApk` and call `UpdateManager.installApk(...)`.
  3. Display `vm.updateStatusMessage.value` in red/error color inside the Update `AlertDialog` when non-null.

---

## L2. Redundant `flushSave()` Writes Outside `saveMutex`
- **Files:** `ObservationViewModel.kt` (`flushSave`, `persistCurrentSheet`)
- **Problem:** `flushSave()` checks `currentSignature != lastSavedSignature` outside `saveMutex`, allowing a duplicate identical `dao.insert` if a debounced auto-save is already mid-flight.
- **Required Fix:**
  Move the `if (currentSignature(targetDate, targetHour) == lastSavedSignature) return` check *inside* `saveMutex.withLock` in `persistCurrentSheet` / `persistLocked`.

---

## L3. Obsolete `android.enableJetifier=true` & Implicit Torch Callback Looper
- **Files:** `gradle.properties`, `MainActivity.kt` (`registerTorchCallback`)
- **Problem:** `android.enableJetifier=true` slows Gradle builds unnecessarily (zero legacy Support Library deps). `registerTorchCallback(callback, null)` relies implicitly on the calling thread's Looper.
- **Required Fix:**
  1. Remove `android.enableJetifier=true` from `gradle.properties`.
  2. Pass `Handler(Looper.getMainLooper())` to `cameraManager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))`.

---

## Verification
- Run `./gradlew testDebugUnitTest` and confirm clean build and green tests.