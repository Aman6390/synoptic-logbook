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

    @Test
    fun testAllSevenCsvTablesExhaustiveParityAndMonotonicity() {
        val tablesDir = File("src/main/assets/tables")

        fun parse2DReference(fileName: String, skipLines: Int): Triple<List<Double>, List<Double>, Map<Pair<Int, Int>, Double>> {
            val lines = File(tablesDir, fileName).readLines()
            val header = lines[skipLines].split(",").drop(1).map { it.trim().toDouble() }
            val rows = mutableListOf<Double>()
            val cells = HashMap<Pair<Int, Int>, Double>()
            for (r in (skipLines + 1) until lines.size) {
                val parts = lines[r].split(",")
                val db = parts[0].trim().toDoubleOrNull() ?: continue
                rows.add(db)
                val dbT = Math.round(db * 10.0).toInt()
                for (c in 1 until parts.size) {
                    val wb = header.getOrNull(c - 1) ?: continue
                    val v = parts[c].trim().toDoubleOrNull() ?: continue
                    val wbT = Math.round(wb * 10.0).toInt()
                    cells[dbT to wbT] = v
                }
            }
            return Triple(rows, header, cells)
        }

        // 1. VP table exhaustive parity (-60.0..50.9) & monotonicity
        val vpLines = File(tablesDir, "vp_table.csv").readLines()
        val vpRef = HashMap<Int, Double>()
        for (r in 1 until vpLines.size) {
            val parts = vpLines[r].split(",")
            val rawKey = parts[0].trim()
            val isNeg = rawKey.startsWith("-")
            val base = rawKey.toInt()
            for (c in 0..9) {
                val v = parts[c + 1].trim().toDouble()
                val tenths = if (isNeg) base * 10 - c else base * 10 + c
                vpRef[tenths] = v
                val got = MeteorologicalCalculator800.getVpExact(tenths / 10.0)
                if (tenths < -600) {
                    assertEquals(null, got)
                } else {
                    assertNotNull("VP missing for ${tenths / 10.0}", got)
                    assertEquals("VP mismatch at ${tenths / 10.0}", v, got!!, 0.0001)
                }
            }
        }
        for (t in -599..509) {
            assertTrue("VP non-monotonic at ${t / 10.0}", vpRef[t]!! >= vpRef[t - 1]!!)
        }

        // 2 & 3. Standard tables (dew_point_table.csv & rh_table.csv) exhaustive parity & monotonicity
        val (stdRows, stdCols, dpStdRef) = parse2DReference("dew_point_table.csv", skipLines = 1)
        val (_, _, rhStdRef) = parse2DReference("rh_table.csv", skipLines = 1)
        for (db in stdRows) {
            val dbT = Math.round(db * 10.0).toInt()
            for (wb in stdCols) {
                if (wb > db) continue
                val wbT = Math.round(wb * 10.0).toInt()
                val expDp = dpStdRef[dbT to wbT]
                val expRh = rhStdRef[dbT to wbT]
                val res = MeteorologicalCalculator800.calculatePsychrometrics(db, wb)
                if (expDp != null && expRh != null) {
                    assertEquals("Std DP mismatch at DB=$db WB=$wb", expDp, res.dewPoint!!, 0.0001)
                    assertEquals("Std RH mismatch at DB=$db WB=$wb", expRh, res.rh!!, 0.0001)
                    if (expDp < -60.0 || expDp > 50.9) {
                        assertEquals("Expected null VP at DB=$db WB=$wb DP=$expDp", null, res.vp)
                    } else {
                        val expVp = vpRef[Math.round(expDp * 10.0).toInt()]
                        assertEquals("Std VP mismatch at DB=$db WB=$wb", expVp!!, res.vp!!, 0.0001)
                    }
                } else {
                    assertEquals("Temperature out of range!", res.error)
                }
            }
        }
        // Standard DP & RH horizontal monotonicity (increasing WB for fixed DB, split at ice/water bulb 0.0°C regime)
        for (db in stdRows) {
            val dbT = Math.round(db * 10.0).toInt()
            var prevIceDp: Double? = null
            var prevWatDp: Double? = null
            var prevIceRh: Double? = null
            var prevWatRh: Double? = null
            for (wb in stdCols) {
                val wbT = Math.round(wb * 10.0).toInt()
                val dp = dpStdRef[dbT to wbT]
                if (dp != null) {
                    if (wbT < 0) {
                        if (prevIceDp != null) assertTrue("Std DP ice non-monotonic DB=$db WB=$wb", dp >= prevIceDp)
                        prevIceDp = dp
                    } else {
                        if (prevWatDp != null) assertTrue("Std DP water non-monotonic DB=$db WB=$wb", dp >= prevWatDp)
                        prevWatDp = dp
                    }
                }
                val rh = rhStdRef[dbT to wbT]
                if (rh != null) {
                    if (wbT < 0) {
                        if (prevIceRh != null) assertTrue("Std RH ice non-monotonic DB=$db WB=$wb", rh >= prevIceRh)
                        prevIceRh = rh
                    } else {
                        if (prevWatRh != null) assertTrue("Std RH water non-monotonic DB=$db WB=$wb", rh >= prevWatRh)
                        prevWatRh = rh
                    }
                }
            }
        }

        // 4 & 5. High tables (dew_point_high.csv & rh_high.csv) exhaustive parity & RH monotonicity
        val (hiRows, hiCols, dpHiRef) = parse2DReference("dew_point_high.csv", skipLines = 0)
        val (_, _, rhHiRef) = parse2DReference("rh_high.csv", skipLines = 0)
        for (db in hiRows) {
            val dbT = Math.round(db * 10.0).toInt()
            for (wb in hiCols) {
                if (wb <= 20.2 || wb > db) continue
                val wbT = Math.round(wb * 10.0).toInt()
                val expDp = dpHiRef[dbT to wbT]
                val expRh = rhHiRef[dbT to wbT]
                val res = MeteorologicalCalculator800.calculatePsychrometrics(db, wb)
                if (expDp != null && expRh != null) {
                    assertEquals("High DP mismatch at DB=$db WB=$wb", expDp, res.dewPoint!!, 0.0001)
                    assertEquals("High RH mismatch at DB=$db WB=$wb", expRh, res.rh!!, 0.0001)
                    val expVp = vpRef[Math.round(expDp * 10.0).toInt()]
                    assertEquals("High VP mismatch at DB=$db WB=$wb", expVp!!, res.vp!!, 0.0001)
                } else {
                    assertEquals("Temperature out of range!", res.error)
                }
            }
        }
        val knownUpstreamRhHighAnomalies = setOf(295 to 275, 340 to 260)
        for (db in hiRows) {
            val dbT = Math.round(db * 10.0).toInt()
            var prevRh: Double? = null
            for (wb in hiCols) {
                val wbT = Math.round(wb * 10.0).toInt()
                val rh = rhHiRef[dbT to wbT]
                if (rh != null) {
                    assertTrue("RH out of [0,100] at DB=$db WB=$wb: $rh", rh in 0.0..100.0)
                    if (dbT == wbT) assertEquals("Saturation RH must be 100 at DB=WB=$db", 100.0, rh, 0.0001)
                    if (prevRh != null && (dbT to wbT) !in knownUpstreamRhHighAnomalies) {
                        assertTrue("High RH non-monotonic DB=$db WB=$wb", rh >= prevRh)
                    }
                    if ((dbT to wbT) !in knownUpstreamRhHighAnomalies) {
                        prevRh = rh
                    }
                }
            }
        }

        // 6 & 7. Bar reduction & Correction tables exhaustive parity & monotonicity
        val corrLines = File(tablesDir, "correction_table.csv").readLines()
        val corrCols = corrLines[0].split(",").drop(1).map { it.trim().toInt() }
        val corrRef = HashMap<Pair<Int, Int>, Double>()
        for (r in 1 until corrLines.size) {
            val parts = corrLines[r].split(",")
            val diffT = Math.round(parts[0].trim().toDouble() * 10.0).toInt()
            var prevCorr: Double? = null
            for (c in 1 until parts.size) {
                val colVal = corrCols[c - 1]
                val v = parts[c].trim().toDouble()
                corrRef[diffT to colVal] = v
                if (prevCorr != null) assertTrue("Correction non-monotonic at diffT=$diffT col=$colVal", v >= prevCorr)
                prevCorr = v
            }
        }
        for (colVal in corrCols) {
            var prevCorr: Double? = null
            for (diffT in 1..20) {
                val v = corrRef[diffT to colVal]!!
                if (prevCorr != null) assertTrue("Correction non-monotonic vertically at diffT=$diffT col=$colVal", v > prevCorr)
                prevCorr = v
            }
        }

        val barLines = File(tablesDir, "bar_reduction_table.csv").readLines()
        val barSlps = barLines[0].split(",").drop(1).map { it.trim().toInt() }
        for (r in 1 until barLines.size) {
            val parts = barLines[r].split(",")
            val bounds = parts[0].trim().split(" - ")
            val lower = bounds[0].trim().toDouble()
            val upper = bounds[1].trim().toDouble()
            val midDb = (lower + upper) / 2.0
            val vals = parts.drop(1).map { it.trim().toDouble() }

            // Monotonicity across SLP columns
            for (i in 1 until vals.size) {
                assertTrue("Bar reduction non-monotonic at row ${parts[0]}", vals[i] > vals[i - 1])
            }

            // Exact even SLP parity for all 26 columns (including 866)
            for (i in barSlps.indices) {
                val slp = barSlps[i].toDouble()
                val got = MeteorologicalCalculator800.calculateMslp(midDb, slp)
                assertNotNull("MSLP null at DB=$midDb SLP=$slp", got)
                assertEquals("MSLP parity mismatch at DB=$midDb SLP=$slp", vals[i], got!!, 0.0001)
            }

            // Interpolated SLP parity across all 0.1..1.9 offsets for representative and edge columns
            for (i in 0 until barSlps.lastIndex) {
                val baseSlp = barSlps[i]
                val baseMslp = vals[i]
                val nextMslp = vals[i + 1]
                val mslpDiff = Math.round(nextMslp - baseMslp).toInt()
                for (diffT in 1..19) {
                    val slp = baseSlp + diffT / 10.0
                    val expectedCorr = corrRef[diffT to mslpDiff]
                        ?: (Math.round((mslpDiff * (diffT / 10.0) / 2.0) * 10.0) / 10.0)
                    val got = MeteorologicalCalculator800.calculateMslp(midDb, slp)
                    assertNotNull("Interpolated MSLP null at DB=$midDb SLP=$slp", got)
                    assertEquals("Interpolated MSLP mismatch at DB=$midDb SLP=$slp", baseMslp + expectedCorr, got!!, 0.0001)
                }
            }
        }
    }
}
