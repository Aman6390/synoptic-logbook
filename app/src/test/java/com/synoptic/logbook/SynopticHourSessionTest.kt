package com.synoptic.logbook

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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

    @Test
    fun testCrossHourPersistTargetIdNeverReusesPreviousHourId() = runBlocking {
        val store = linkedMapOf<Long, WeatherObservationEntity>()
        var nextId = 1L
        val fakeDao = object : ObservationDao {
            override suspend fun upsert(observation: WeatherObservationEntity): Long {
                return if (observation.id == 0L) {
                    val id = nextId++
                    store[id] = observation.copy(id = id)
                    id
                } else {
                    store[observation.id] = observation
                    -1L
                }
            }

            override suspend fun findByDateAndHour(dateUtc: String, hour: String): WeatherObservationEntity? =
                store.values.firstOrNull { it.dateUtc == dateUtc && it.synopticHourUtc == hour }

            override suspend fun deleteById(id: Long) {
                store.remove(id)
            }

            override fun observeAll(): Flow<List<WeatherObservationEntity>> =
                MutableStateFlow(store.values.toList())
        }

        // Save 0300 UTC observation for 14122026
        val targetId0300 = resolvePersistTargetId(fakeDao.findByDateAndHour("14122026", "0300"))
        val id0300 = resolveSavedObservationId(
            fakeDao.upsert(
                WeatherObservationEntity(
                    id = targetId0300,
                    dateUtc = "14122026",
                    synopticHourUtc = "0300",
                    dryBulbC = "24.0"
                )
            ),
            targetId0300
        )

        // Switching to 0600 UTC on the same dateUtc must resolve targetId = 0L (new row, not id0300)
        val existing0600 = fakeDao.findByDateAndHour("14122026", "0600")
        assertNull(existing0600)
        val targetId0600 = resolvePersistTargetId(existing0600)
        assertEquals(0L, targetId0600)

        val id0600 = resolveSavedObservationId(
            fakeDao.upsert(
                WeatherObservationEntity(
                    id = targetId0600,
                    dateUtc = "14122026",
                    synopticHourUtc = "0600",
                    dryBulbC = "28.0"
                )
            ),
            targetId0600
        )

        assertNotEquals(id0300, id0600)
        assertEquals("24.0", fakeDao.findByDateAndHour("14122026", "0300")?.dryBulbC)
        assertEquals("28.0", fakeDao.findByDateAndHour("14122026", "0600")?.dryBulbC)
    }

    @Test
    fun testManualOverridePreservedAcrossAsyncSnapshotFlow() = runBlocking {
        val dryBulb = mutableStateOf("")
        val wetBulb = mutableStateOf("")
        val dewPoint = mutableStateOf("")
        val loadedPsychroInputs = mutableStateOf<Pair<String, String>?>(null)

        // Simulate synchronous loadRecord() writing inputs + manual override dewPoint before async emission
        Snapshot.withMutableSnapshot {
            loadedPsychroInputs.value = "25.0" to "22.0"
            dryBulb.value = "25.0"
            wetBulb.value = "22.0"
            dewPoint.value = "21.3" // manual override instead of table 20.7
        }

        val emissions = mutableListOf<Triple<String, String, Pair<String, String>?>>()
        val collector = launch {
            snapshotFlow { Triple(dryBulb.value, wetBulb.value, loadedPsychroInputs.value) }
                .take(2)
                .toList(emissions)
        }

        // Wait until first emission arrives asynchronously (analogous to loadRecord completing before collectLatest runs)
        while (emissions.isEmpty()) {
            kotlinx.coroutines.yield()
        }
        val first = emissions[0]
        assertEquals(true, shouldSkipLoadedAutoCalc(first.first, first.second, first.third))
        assertEquals("21.3", dewPoint.value)

        // Subsequent user edit invalidates baseline and allows recalculation
        Snapshot.withMutableSnapshot {
            dryBulb.value = "25.5"
        }
        collector.join()
        val second = emissions[1]
        assertEquals(false, shouldSkipLoadedAutoCalc(second.first, second.second, second.third))
    }
}
