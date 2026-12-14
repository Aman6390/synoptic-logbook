package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class MediumFixesTest {

    // M1: Startup auto-load guard & viewIndex resolution across auto-save / index shifts
    @Test
    fun testM1StartupGuardAndViewIndexResolutionAcrossIndexShift() {
        assertTrue(canStartupAutoLoad(hasAnyData = false, viewIndex = null, editingId = null))
        assertFalse(canStartupAutoLoad(hasAnyData = true, viewIndex = null, editingId = null))
        assertFalse(canStartupAutoLoad(hasAnyData = false, viewIndex = 0, editingId = null))
        assertFalse(canStartupAutoLoad(hasAnyData = false, viewIndex = null, editingId = 10L))

        val r10 = WeatherObservationEntity(id = 10L, dateUtc = "14122026", synopticHourUtc = "1200")
        val r9 = WeatherObservationEntity(id = 9L, dateUtc = "14122026", synopticHourUtc = "0900")
        val r8 = WeatherObservationEntity(id = 8L, dateUtc = "14122026", synopticHourUtc = "0600")
        val beforeSave = listOf(r10, r9, r8)

        // Auto-save sets editingId while viewIndex is still null -> resolves to index 0 before stepping older
        val currentIdx = resolveCurrentRecordIndex(beforeSave, viewIndex = null, editingId = 10L)
        assertEquals(0, currentIdx)
        val targetBeforeSave = beforeSave[(currentIdx ?: -1) + 1]
        assertEquals(9L, targetBeforeSave.id)

        // New observation inserted at index 0 while persisting -> target record id=9 shifts from 1 to 2
        val r11 = WeatherObservationEntity(id = 11L, dateUtc = "14122026", synopticHourUtc = "1500")
        val afterSave = listOf(r11, r10, r9, r8)
        assertEquals(2, resolveIndexById(afterSave, targetBeforeSave.id))
        assertNull(resolveIndexById(afterSave, 999L))
        assertNull(resolveIndexById(afterSave, null))
    }

    // M3: @Upsert ID preservation & exported Room v5 schema
    @Test
    fun testM3UpsertSavedIdResolutionAndRoomSchemaExported() {
        assertEquals(42L, resolveSavedObservationId(upsertedId = 42L, targetId = 0L))
        assertEquals(15L, resolveSavedObservationId(upsertedId = -1L, targetId = 15L))

        val schemaV5 = File("schemas/com.synoptic.logbook.AppDatabase/5.json")
        assertTrue("Expected exported v5 Room schema at ${schemaV5.absolutePath}", schemaV5.exists())
        val schemaText = schemaV5.readText()
        assertTrue(schemaText.contains("\"version\": 5"))
        assertTrue(schemaText.contains("index_observations_dateUtc_synopticHourUtc"))
    }

    // M4: UTC epoch millis <-> ddMMyyyy conversion with zero timezone off-by-one (00:00–05:30 IST)
    @Test
    fun testM4UtcDateRoundTripAcrossTimezonesIncludingIstEarlyMorning() {
        val originalTz = TimeZone.getDefault()
        try {
            // Test 00:00–05:30 IST (UTC+05:30): 2026-12-15 02:30 IST == 2026-12-14 21:00 UTC
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val istCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
                clear()
                set(2026, Calendar.DECEMBER, 15, 2, 30, 0)
            }
            val obsDateUtc = todayUtc(istCal.timeInMillis)
            assertEquals("14122026", obsDateUtc)

            val pickerMillis = ddMMyyyyToUtcMillis(obsDateUtc)
            assertEquals("14122026", todayUtc(pickerMillis))

            // Leap day & year boundary roundtrip under IST
            assertEquals("29022024", todayUtc(ddMMyyyyToUtcMillis("29022024")))
            assertEquals("01012027", todayUtc(ddMMyyyyToUtcMillis("01012027")))

            // Negative offset timezone (UTC-08:00): UTC midnight must not shift back a day
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            assertEquals("14122026", todayUtc(ddMMyyyyToUtcMillis("14122026")))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    // M5: Unsigned integer filtering (Wind kt) vs signed integer filtering (Custom INTEGER box)
    @Test
    fun testM5UnsignedAndSignedIntegerInputValidation() {
        // Unsigned (IntegerField / Wind kt)
        assertTrue(isValidUnsignedIntegerInput(""))
        assertTrue(isValidUnsignedIntegerInput("0"))
        assertTrue(isValidUnsignedIntegerInput("24"))
        assertFalse(isValidUnsignedIntegerInput("-"))
        assertFalse(isValidUnsignedIntegerInput("-5"))
        assertFalse(isValidUnsignedIntegerInput("12-3--"))
        assertFalse(isValidUnsignedIntegerInput("12.5"))
        assertFalse(isValidUnsignedIntegerInput("12kt"))

        // Signed (CustomFieldType.INTEGER)
        assertTrue(isValidSignedIntegerInput(""))
        assertTrue(isValidSignedIntegerInput("-"))
        assertTrue(isValidSignedIntegerInput("-12"))
        assertTrue(isValidSignedIntegerInput("0"))
        assertTrue(isValidSignedIntegerInput("123"))
        assertFalse(isValidSignedIntegerInput("12-3--"))
        assertFalse(isValidSignedIntegerInput("--5"))
        assertFalse(isValidSignedIntegerInput("1-2"))
        assertFalse(isValidSignedIntegerInput("12.3"))
        assertFalse(isValidSignedIntegerInput("abc"))
    }

    // M7: ValidationLimits negative rain, intermediate-hour guard, and inverted bounds normalization
    @Test
    fun testM7ValidationLimitsEdgeCases() {
        val limits = ValidationLimits.DEFAULT

        // Negative rain flagged; 0.0 and rainMax allowed; > rainMax flagged; disabled ignores
        assertTrue(isRainOutOfBounds(-2.0, limits))
        assertTrue(isRainOutOfBounds(-0.1, limits))
        assertFalse(isRainOutOfBounds(0.0, limits))
        assertFalse(isRainOutOfBounds(300.0, limits))
        assertTrue(isRainOutOfBounds(300.1, limits))
        assertFalse(isRainOutOfBounds(-2.0, limits.copy(enabled = false)))

        // Intermediate hours (not 0300/1200) never trigger Max < DB or Max <= Min
        assertFalse(isMaxLessThanDbForHour(max = 20.0, db = 25.0, isMainSynoptic = false))
        assertFalse(isMaxLessOrEqualToMinForHour(max = 18.0, min = 20.0, isMainSynoptic = false))
        assertFalse(isMaxLessOrEqualToMinForHour(max = 20.0, min = 20.0, isMainSynoptic = false))

        // Main synoptic hours enforce Max >= DB and Max > Min
        assertTrue(isMaxLessThanDbForHour(max = 20.0, db = 25.0, isMainSynoptic = true))
        assertFalse(isMaxLessThanDbForHour(max = 25.0, db = 25.0, isMainSynoptic = true))
        assertTrue(isMaxLessOrEqualToMinForHour(max = 18.0, min = 20.0, isMainSynoptic = true))
        assertTrue(isMaxLessOrEqualToMinForHour(max = 20.0, min = 20.0, isMainSynoptic = true))
        assertFalse(isMaxLessOrEqualToMinForHour(max = 21.0, min = 20.0, isMainSynoptic = true))

        // Inverted bounds normalized on save
        val normalized = normalizeValidationLimits(
            enabled = true,
            dbA = 50.0, dbB = -15.0,
            wbA = 35.0, wbB = -10.0,
            slpA = 900.0, slpB = 780.0,
            rainMax = -5.0
        )
        assertEquals(-15.0, normalized.dbMin, 0.0001)
        assertEquals(50.0, normalized.dbMax, 0.0001)
        assertEquals(-10.0, normalized.wbMin, 0.0001)
        assertEquals(35.0, normalized.wbMax, 0.0001)
        assertEquals(780.0, normalized.slpMin, 0.0001)
        assertEquals(900.0, normalized.slpMax, 0.0001)
        assertEquals(0.0, normalized.rainMax, 0.0001)
    }
}
