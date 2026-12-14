package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.util.Locale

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

    @Test
    fun testNegativeZeroPointOnePsychrometrics() {
        val rounded = MeteorologicalCalculator800.roundToNearestPointTwo(-0.1)
        assertEquals(0.0, rounded, 0.0)
        assertEquals("0.0", String.format(Locale.US, "%.1f", rounded))
        assertEquals(-0.2, MeteorologicalCalculator800.roundToNearestPointTwo(-0.3), 0.0)
        assertEquals(-14.6, MeteorologicalCalculator800.roundToNearestPointTwo(-14.7), 0.0)

        val resSaturated = MeteorologicalCalculator800.calculatePsychrometrics(-0.1, -0.1)
        assertNotNull(resSaturated.dewPoint)
        assertNotNull(resSaturated.rh)
        assertNotNull(resSaturated.vp)
        assertEquals(0.0, resSaturated.dewPoint ?: -99.0, 0.01)
        assertEquals(100.0, resSaturated.rh ?: 0.0, 0.01)

        val resDepressed = MeteorologicalCalculator800.calculatePsychrometrics(2.0, -0.1)
        assertNotNull(resDepressed.dewPoint)
        assertNotNull(resDepressed.rh)
        assertNotNull(resDepressed.vp)
    }

    @Test
    fun testMslpUpperBoundaryAndColdInterpolationFallback() {
        // Exact upper column SLP = 866.0 (no next column 868)
        val mslp866 = MeteorologicalCalculator800.calculateMslp(10.8, 866.0)
        assertNotNull(mslp866)
        assertEquals(1741.0, mslp866 ?: 0.0, 0.01)

        // Cold row (-20.9 to -20.0) with mslpDiff = 16 (1723 - 1707), missing from correction_table.csv
        val mslpDiff16 = MeteorologicalCalculator800.calculateMslp(-20.5, 864.5)
        assertNotNull(mslpDiff16)
        assertEquals(1711.0, mslpDiff16 ?: 0.0, 0.01)

        // Coldest row (-21.9 to -21.0) with mslpDiff = 17 (1723 - 1706)
        val mslpDiff17 = MeteorologicalCalculator800.calculateMslp(-21.5, 864.5)
        assertNotNull(mslpDiff17)
        assertEquals(1710.3, mslpDiff17 ?: 0.0, 0.01)
    }

    @Test
    fun testDewPointHighCsvMonotonicityAndTypoFixes() {
        val file = File("src/main/assets/tables/dew_point_high.csv")
        val lines = file.readLines()
        val headers = lines.first().split(",").drop(1).map { it.trim().toDouble() }
        val rows = lines.drop(1).map { line ->
            val parts = line.split(",")
            val db = parts[0].trim().toDouble()
            val cells = parts.drop(1).map { it.trim().toDoubleOrNull() }
            db to cells
        }

        // Row 44.5 empty row removed
        assertTrue(rows.none { it.first == 44.5 })
        assertTrue(rows.all { (_, cells) -> cells.any { it != null } })

        // Fixed typo cells verified via lookup
        assertEquals(26.2, MeteorologicalCalculator800.calculatePsychrometrics(29.5, 27.0).dewPoint ?: 0.0, 0.01)
        assertEquals(18.3, MeteorologicalCalculator800.calculatePsychrometrics(32.0, 22.5).dewPoint ?: 0.0, 0.01)
        assertEquals(19.9, MeteorologicalCalculator800.calculatePsychrometrics(32.5, 23.5).dewPoint ?: 0.0, 0.01)
        assertEquals(20.7, MeteorologicalCalculator800.calculatePsychrometrics(32.5, 24.0).dewPoint ?: 0.0, 0.01)
        assertEquals(21.5, MeteorologicalCalculator800.calculatePsychrometrics(32.5, 24.5).dewPoint ?: 0.0, 0.01)

        // Vertical monotonicity: for fixed WB, DP must be non-increasing as DB increases
        for (colIdx in headers.indices) {
            var prevDp: Double? = null
            for ((db, cells) in rows) {
                val dp = cells.getOrNull(colIdx) ?: continue
                if (prevDp != null) {
                    assertTrue(
                        "Non-monotonic column WB=${headers[colIdx]} at DB=$db: $dp > $prevDp",
                        dp <= prevDp
                    )
                }
                prevDp = dp
            }
        }

        // Horizontal monotonicity: for fixed DB, DP must strictly increase as WB increases
        for ((db, cells) in rows) {
            var prevDp: Double? = null
            for ((colIdx, dp) in cells.withIndex()) {
                if (dp == null) continue
                if (prevDp != null) {
                    assertTrue(
                        "Non-monotonic row DB=$db at WB=${headers[colIdx]}: $dp <= $prevDp",
                        dp > prevDp
                    )
                }
                prevDp = dp
            }
        }
    }
}
