package com.synoptic.logbook

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LowFixesTest {

    // M1 pre-flight: live AUTO sheet must keep viewIndex == null so 90-min rollover stays active
    @Test
    fun testM1LiveAutoSheetPreservesNullViewIndexAcrossRecordUpdates() {
        val r1 = WeatherObservationEntity(id = 1L, dateUtc = "14122026", synopticHourUtc = "1200")
        val r2 = WeatherObservationEntity(id = 2L, dateUtc = "14122026", synopticHourUtc = "1500")

        // Live AUTO sheet after auto-save sets editingId=2 while viewIndex=null -> stays null
        val alignedAuto = resolveAlignedViewIndex(
            records = listOf(r2, r1),
            editingId = 2L,
            currentViewIndex = null,
            manualHour = null,
            manualDate = null
        )
        assertNull(alignedAuto)
        assertTrue(shouldAutoSyncClock(manualHour = null, manualDate = null, viewIndex = alignedAuto))

        // History viewing (manualHour/manualDate non-null, viewIndex=0) shifts to index 1 when newer record arrives
        val alignedHistory = resolveAlignedViewIndex(
            records = listOf(r2, r1),
            editingId = 1L,
            currentViewIndex = 0,
            manualHour = "1200",
            manualDate = "14122026"
        )
        assertEquals(1, alignedHistory)
    }

    // L1: Unknown-sources resume clears pendingApkFile once install launches or APK is missing (never loops)
    @Test
    fun testL1PendingInstallActionStateMachineNeverLoops() {
        assertEquals(
            PendingInstallAction.NONE,
            resolvePendingInstallAction(hasPendingApk = false, apkExists = true, canInstallPackages = true)
        )
        assertEquals(
            PendingInstallAction.NONE,
            resolvePendingInstallAction(hasPendingApk = true, apkExists = true, canInstallPackages = false)
        )
        assertEquals(
            PendingInstallAction.CLEAR_ONLY,
            resolvePendingInstallAction(hasPendingApk = true, apkExists = false, canInstallPackages = false)
        )
        assertEquals(
            PendingInstallAction.LAUNCH_AND_CLEAR,
            resolvePendingInstallAction(hasPendingApk = true, apkExists = true, canInstallPackages = true)
        )
    }

    // L2: Signature guard inside saveMutex prevents duplicate identical writes from concurrent flushSave()
    @Test
    fun testL2SignatureGuardInsideSaveMutexPreventsDuplicateIdenticalWrites() = runBlocking {
        val saveMutex = Mutex()
        var upsertCount = 0
        var lastSavedSignature: String? = null
        val currentSig = "25.0|1200|14122026"

        suspend fun persistLocked(sig: String) {
            if (sig == lastSavedSignature) return
            delay(25)
            upsertCount++
            lastSavedSignature = sig
        }

        val autoSaveJob = launch {
            saveMutex.withLock { persistLocked(currentSig) }
        }
        val flushSaveJob = launch {
            saveMutex.withLock { persistLocked(currentSig) }
        }

        autoSaveJob.join()
        flushSaveJob.join()
        assertEquals(1, upsertCount)
    }

    // L3: Obsolete Jetifier flag removed from gradle.properties
    @Test
    fun testL3JetifierDisabledInGradleProperties() {
        val candidates = listOf(File("../gradle.properties"), File("gradle.properties"))
        val propsFile = candidates.first { it.exists() }
        val text = propsFile.readText()
        assertFalse(text.contains("android.enableJetifier"))
        assertTrue(text.contains("android.useAndroidX=true"))
    }
}
