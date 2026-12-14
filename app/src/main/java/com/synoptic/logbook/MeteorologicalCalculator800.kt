package com.synoptic.logbook

import android.content.Context
import java.io.InputStream
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Port of the 800 mb IMD Meteorological Engine from Aman6390/Dew-Point-Calculator-800mb.
 * Performs exact psychrometric table lookups and barometric reduction for MSLP.
 */
object MeteorologicalCalculator800 {

    private class Grid2D(
        val rowMin10: Int,
        val rowMax10: Int,
        val colMin10: Int,
        val colMax10: Int,
        val step10: Int,
        val rows: Int,
        val cols: Int,
        val data: DoubleArray
    ) {
        fun get(dbTenths: Int, wbTenths: Int): Double {
            if (rows == 0 || cols == 0) return Double.NaN
            if (dbTenths < rowMin10 || dbTenths > rowMax10 || wbTenths < colMin10 || wbTenths > colMax10) {
                return Double.NaN
            }
            val rOff = dbTenths - rowMin10
            val cOff = wbTenths - colMin10
            if (rOff % step10 != 0 || cOff % step10 != 0) return Double.NaN
            return data[(rOff / step10) * cols + (cOff / step10)]
        }

        companion object {
            val EMPTY = Grid2D(0, -1, 0, -1, 1, 0, 0, DoubleArray(0))
        }
    }

    private class TablesSnapshot(
        val dpStd: Grid2D,
        val rhStd: Grid2D,
        val dpHigh: Grid2D,
        val rhHigh: Grid2D,
        val vpByTenths: DoubleArray,
        val barLowers: DoubleArray,
        val barUppers: DoubleArray,
        val barSlpMin: Int,
        val barCols: Int,
        val barGrid: DoubleArray,
        val corrGrid: DoubleArray
    )

    private const val VP_OFFSET = 600
    private const val VP_SIZE = 1110 // -60.0..50.9 in tenths (-600..509)
    private const val CORR_ROWS = 20  // 0.1..2.0
    private const val CORR_COLS = 6   // 18..23
    private const val CORR_COL_MIN = 18

    @Volatile
    private var snapshot: TablesSnapshot? = null

    private val _isLoadedFlow = MutableStateFlow(false)
    val isLoadedFlow: StateFlow<Boolean> = _isLoadedFlow

    @Volatile
    var isLoaded: Boolean = false
        private set

    suspend fun awaitLoaded() {
        if (!isLoaded) _isLoadedFlow.first { it }
    }

    @Synchronized
    internal fun resetForTesting() {
        snapshot = null
        isLoaded = false
        _isLoadedFlow.value = false
    }

    data class PsychroResult(
        val dewPoint: Double?,
        val rh: Double?,
        val vp: Double?,
        val error: String? = null
    )

    /**
     * Initializes and parses tables from Android assets.
     */
    @Synchronized
    fun loadTables(context: Context) {
        if (isLoaded) return
        loadTablesFromStreams { fileName ->
            context.assets.open("tables/$fileName")
        }
    }

    /**
     * Generic loader allowing unit test execution from arbitrary input streams.
     */
    @Synchronized
    fun loadTablesFromStreams(openStream: (String) -> InputStream) {
        isLoaded = false
        _isLoadedFlow.value = false
        snapshot = null

        val dpStd = load2DGrid(openStream("dew_point_table.csv"), skipLines = 1, step10 = 2, initialRows = 280)
        val rhStd = load2DGrid(openStream("rh_table.csv"), skipLines = 1, step10 = 2, initialRows = 280)
        val dpHigh = load2DGrid(openStream("dew_point_high.csv"), skipLines = 0, step10 = 5, initialRows = 52)
        val rhHigh = load2DGrid(openStream("rh_high.csv"), skipLines = 0, step10 = 5, initialRows = 60)
        val vpByTenths = loadVpTable(openStream("vp_table.csv"))
        val barData = loadBarReductionTable(openStream("bar_reduction_table.csv"))
        val corrGrid = loadCorrectionTable(openStream("correction_table.csv"))

        snapshot = TablesSnapshot(
            dpStd = dpStd,
            rhStd = rhStd,
            dpHigh = dpHigh,
            rhHigh = rhHigh,
            vpByTenths = vpByTenths,
            barLowers = barData.lowers,
            barUppers = barData.uppers,
            barSlpMin = barData.slpMin,
            barCols = barData.cols,
            barGrid = barData.grid,
            corrGrid = corrGrid
        )
        isLoaded = true
        _isLoadedFlow.value = true
    }

    private fun parseTrimmedDoubleOrNull(s: String, start: Int, end: Int): Double? {
        var l = start
        var r = end
        while (l < r && s[l] <= ' ') l++
        while (r > l && s[r - 1] <= ' ') r--
        if (l >= r) return null
        return s.substring(l, r).toDoubleOrNull()
    }

    private fun load2DGrid(
        stream: InputStream,
        skipLines: Int,
        step10: Int,
        initialRows: Int
    ): Grid2D {
        stream.bufferedReader().use { reader ->
            repeat(skipLines) {
                if (reader.readLine() == null) return Grid2D.EMPTY
            }
            val headerLine = reader.readLine() ?: return Grid2D.EMPTY

            val rawColTenths = ArrayList<Int>(192)
            val rawColPos = ArrayList<Int>(192)
            var colMin10 = Int.MAX_VALUE
            var colMax10 = Int.MIN_VALUE
            var maxCsvCol = 0

            var hCol = 0
            var hPos = 0
            val hLen = headerLine.length
            while (true) {
                val comma = headerLine.indexOf(',', hPos)
                val end = if (comma < 0) hLen else comma
                if (hCol >= 1) {
                    val v = parseTrimmedDoubleOrNull(headerLine, hPos, end)
                    if (v != null) {
                        val t = (v * 10.0).roundToInt()
                        rawColTenths.add(t)
                        rawColPos.add(hCol)
                        if (t < colMin10) colMin10 = t
                        if (t > colMax10) colMax10 = t
                        if (hCol > maxCsvCol) maxCsvCol = hCol
                    }
                }
                if (comma < 0) break
                hCol++
                hPos = comma + 1
            }

            if (rawColTenths.isEmpty()) return Grid2D.EMPTY

            val cols = (colMax10 - colMin10) / step10 + 1
            val colMap = IntArray(maxCsvCol + 1) { -1 }
            for (i in 0 until rawColTenths.size) {
                val offset = rawColTenths[i] - colMin10
                if (offset % step10 == 0) {
                    colMap[rawColPos[i]] = offset / step10
                }
            }

            var data = DoubleArray(initialRows * cols) { Double.NaN }
            var rowMin10 = Int.MAX_VALUE
            var rowMax10 = Int.MIN_VALUE

            while (true) {
                val line = reader.readLine() ?: break
                val firstComma = line.indexOf(',')
                if (firstComma <= 0) continue

                val dbVal = parseTrimmedDoubleOrNull(line, 0, firstComma) ?: continue
                val dbTenths = (dbVal * 10.0).roundToInt()
                if (rowMin10 == Int.MAX_VALUE) {
                    rowMin10 = dbTenths
                }
                val rOff = dbTenths - rowMin10
                if (rOff < 0 || rOff % step10 != 0) continue
                val rIdx = rOff / step10
                if (dbTenths > rowMax10) rowMax10 = dbTenths

                val needed = (rIdx + 1) * cols
                if (needed > data.size) {
                    val newCap = maxOf(needed, data.size * 2)
                    val grown = data.copyOf(newCap)
                    grown.fill(Double.NaN, data.size, newCap)
                    data = grown
                }

                val rowOffset = rIdx * cols
                var col = 1
                var pos = firstComma + 1
                val len = line.length
                while (true) {
                    val comma = line.indexOf(',', pos)
                    val end = if (comma < 0) len else comma
                    if (col < colMap.size) {
                        val gridCol = colMap[col]
                        if (gridCol >= 0 && end > pos) {
                            val v = parseTrimmedDoubleOrNull(line, pos, end)
                            if (v != null) {
                                data[rowOffset + gridCol] = v
                            }
                        }
                    }
                    if (comma < 0) break
                    col++
                    pos = comma + 1
                }
            }

            if (rowMin10 == Int.MAX_VALUE) return Grid2D.EMPTY
            val actualRows = (rowMax10 - rowMin10) / step10 + 1
            val finalData = if (data.size == actualRows * cols) data else data.copyOf(actualRows * cols)
            return Grid2D(
                rowMin10 = rowMin10,
                rowMax10 = rowMax10,
                colMin10 = colMin10,
                colMax10 = colMax10,
                step10 = step10,
                rows = actualRows,
                cols = cols,
                data = finalData
            )
        }
    }

    private fun loadVpTable(stream: InputStream): DoubleArray {
        val vp = DoubleArray(VP_SIZE) { Double.NaN }
        stream.bufferedReader().use { reader ->
            val header = reader.readLine() ?: return vp
            val colTenthsOffset = IntArray(16) { -1 }
            var hCol = 0
            var hPos = 0
            val hLen = header.length
            while (true) {
                val comma = header.indexOf(',', hPos)
                val end = if (comma < 0) hLen else comma
                if (hCol in 1 until colTenthsOffset.size) {
                    val v = parseTrimmedDoubleOrNull(header, hPos, end)
                    if (v != null) {
                        colTenthsOffset[hCol] = (v * 10.0).roundToInt()
                    } else {
                        colTenthsOffset[hCol] = hCol - 1
                    }
                }
                if (comma < 0) break
                hCol++
                hPos = comma + 1
            }

            while (true) {
                val line = reader.readLine() ?: break
                val firstComma = line.indexOf(',')
                if (firstComma <= 0) continue

                var l = 0
                var r = firstComma
                while (l < r && line[l] <= ' ') l++
                while (r > l && line[r - 1] <= ' ') r--
                if (l >= r) continue

                val isNeg = line[l] == '-'
                val keyStr = line.substring(l, r)
                val baseInt = keyStr.toIntOrNull() ?: keyStr.toDoubleOrNull()?.toInt() ?: continue

                var col = 1
                var pos = firstComma + 1
                val len = line.length
                while (true) {
                    val comma = line.indexOf(',', pos)
                    val end = if (comma < 0) len else comma
                    if (col < colTenthsOffset.size) {
                        val off = colTenthsOffset[col]
                        if (off in 0..9 && end > pos) {
                            val v = parseTrimmedDoubleOrNull(line, pos, end)
                            if (v != null) {
                                val tenths = if (isNeg) baseInt * 10 - off else baseInt * 10 + off
                                val idx = tenths + VP_OFFSET
                                if (idx in vp.indices) {
                                    vp[idx] = v
                                }
                            }
                        }
                    }
                    if (comma < 0) break
                    col++
                    pos = comma + 1
                }
            }
        }
        return vp
    }

    private class BarReductionData(
        val lowers: DoubleArray,
        val uppers: DoubleArray,
        val slpMin: Int,
        val cols: Int,
        val grid: DoubleArray
    )

    private fun loadBarReductionTable(stream: InputStream): BarReductionData {
        stream.bufferedReader().use { reader ->
            val header = reader.readLine() ?: return BarReductionData(DoubleArray(0), DoubleArray(0), 816, 0, DoubleArray(0))
            val rawSlp = ArrayList<Int>(32)
            val rawPos = ArrayList<Int>(32)
            var slpMin = Int.MAX_VALUE
            var slpMax = Int.MIN_VALUE
            var maxCsvCol = 0

            var hCol = 0
            var hPos = 0
            val hLen = header.length
            while (true) {
                val comma = header.indexOf(',', hPos)
                val end = if (comma < 0) hLen else comma
                if (hCol >= 1) {
                    val slp = parseTrimmedDoubleOrNull(header, hPos, end)?.roundToInt()
                    if (slp != null) {
                        rawSlp.add(slp)
                        rawPos.add(hCol)
                        if (slp < slpMin) slpMin = slp
                        if (slp > slpMax) slpMax = slp
                        if (hCol > maxCsvCol) maxCsvCol = hCol
                    }
                }
                if (comma < 0) break
                hCol++
                hPos = comma + 1
            }

            if (rawSlp.isEmpty()) return BarReductionData(DoubleArray(0), DoubleArray(0), 816, 0, DoubleArray(0))

            val cols = (slpMax - slpMin) / 2 + 1
            val colMap = IntArray(maxCsvCol + 1) { -1 }
            for (i in 0 until rawSlp.size) {
                val off = rawSlp[i] - slpMin
                if (off % 2 == 0) colMap[rawPos[i]] = off / 2
            }

            var lowers = DoubleArray(64)
            var uppers = DoubleArray(64)
            var grid = DoubleArray(64 * cols) { Double.NaN }
            var rowCount = 0

            while (true) {
                val line = reader.readLine() ?: break
                val firstComma = line.indexOf(',')
                if (firstComma <= 0) continue

                val dashIdx = line.indexOf(" - ")
                if (dashIdx < 0 || dashIdx >= firstComma) continue
                val lower = parseTrimmedDoubleOrNull(line, 0, dashIdx) ?: continue
                val upper = parseTrimmedDoubleOrNull(line, dashIdx + 3, firstComma) ?: continue

                if (rowCount >= lowers.size) {
                    val newRows = lowers.size * 2
                    lowers = lowers.copyOf(newRows)
                    uppers = uppers.copyOf(newRows)
                    val oldGridSize = grid.size
                    grid = grid.copyOf(newRows * cols)
                    grid.fill(Double.NaN, oldGridSize, grid.size)
                }

                lowers[rowCount] = lower
                uppers[rowCount] = upper
                val rowOffset = rowCount * cols

                var col = 1
                var pos = firstComma + 1
                val len = line.length
                while (true) {
                    val comma = line.indexOf(',', pos)
                    val end = if (comma < 0) len else comma
                    if (col < colMap.size) {
                        val gridCol = colMap[col]
                        if (gridCol >= 0 && end > pos) {
                            val v = parseTrimmedDoubleOrNull(line, pos, end)
                            if (v != null) {
                                grid[rowOffset + gridCol] = v
                            }
                        }
                    }
                    if (comma < 0) break
                    col++
                    pos = comma + 1
                }
                rowCount++
            }

            return BarReductionData(
                lowers = lowers.copyOf(rowCount),
                uppers = uppers.copyOf(rowCount),
                slpMin = slpMin,
                cols = cols,
                grid = grid.copyOf(rowCount * cols)
            )
        }
    }

    private fun loadCorrectionTable(stream: InputStream): DoubleArray {
        val corr = DoubleArray(CORR_ROWS * CORR_COLS) { Double.NaN }
        stream.bufferedReader().use { reader ->
            val header = reader.readLine() ?: return corr
            val colMap = IntArray(16) { -1 }
            var hCol = 0
            var hPos = 0
            val hLen = header.length
            while (true) {
                val comma = header.indexOf(',', hPos)
                val end = if (comma < 0) hLen else comma
                if (hCol in 1 until colMap.size) {
                    val diffCol = parseTrimmedDoubleOrNull(header, hPos, end)?.roundToInt()
                    if (diffCol != null && diffCol in CORR_COL_MIN until CORR_COL_MIN + CORR_COLS) {
                        colMap[hCol] = diffCol - CORR_COL_MIN
                    }
                }
                if (comma < 0) break
                hCol++
                hPos = comma + 1
            }

            while (true) {
                val line = reader.readLine() ?: break
                val firstComma = line.indexOf(',')
                if (firstComma <= 0) continue

                val slpKey = parseTrimmedDoubleOrNull(line, 0, firstComma) ?: continue
                val diffTenths = (slpKey * 10.0).roundToInt()
                val rIdx = diffTenths - 1
                if (rIdx !in 0 until CORR_ROWS) continue
                val rowOffset = rIdx * CORR_COLS

                var col = 1
                var pos = firstComma + 1
                val len = line.length
                while (true) {
                    val comma = line.indexOf(',', pos)
                    val end = if (comma < 0) len else comma
                    if (col < colMap.size) {
                        val gridCol = colMap[col]
                        if (gridCol >= 0 && end > pos) {
                            val v = parseTrimmedDoubleOrNull(line, pos, end)
                            if (v != null) {
                                corr[rowOffset + gridCol] = v
                            }
                        }
                    }
                    if (comma < 0) break
                    col++
                    pos = comma + 1
                }
            }
        }
        return corr
    }

    /**
     * Rounds to the nearest 0.5 without banker's rounding.
     */
    fun roundToNearestHalf(value: Double): Double {
        return floor(value * 2.0 + 0.5) / 2.0
    }

    private fun roundToNearestHalfTenths(value: Double): Int {
        return floor(value * 2.0 + 0.5).roundToInt() * 5
    }

    /**
     * Floors odd decimals to the nearest even 0.2 increment (e.g. 17.9 -> 17.8, 15.7 -> 15.6, -14.7 -> -14.6).
     */
    fun roundToNearestPointTwo(value: Double): Double {
        val tenths = roundToNearestPointTwoTenths(value)
        return if (tenths == 0) 0.0 else tenths / 10.0
    }

    private fun roundToNearestPointTwoTenths(value: Double): Int {
        val tenths = (value * 10.0).roundToInt()
        return if (tenths % 2 != 0) {
            if (tenths > 0) tenths - 1 else tenths + 1
        } else {
            tenths
        }
    }

    /**
     * Preprocesses temperatures according to the 800 mb psychrometric rules.
     */
    fun preprocessTemperatures(actualDb: Double, actualWb: Double): Triple<Double, Double, String> {
        return if (actualWb <= 20.2) {
            var lookupWb = roundToNearestPointTwo(actualWb)
            val lookupDb = roundToNearestPointTwo(actualDb)
            if (lookupWb == 20.2) {
                lookupWb = 20.0
            }
            Triple(lookupDb, lookupWb, "standard")
        } else {
            val lookupWb = roundToNearestHalf(actualWb)
            val lookupDb = roundToNearestHalf(actualDb)
            Triple(lookupDb, lookupWb, "high")
        }
    }

    /**
     * Calculates Dew Point, Relative Humidity %, and Vapour Pressure.
     */
    fun calculatePsychrometrics(actualDb: Double, actualWb: Double): PsychroResult {
        if (actualWb > actualDb) {
            return PsychroResult(null, null, null, "Wet bulb more than dry bulb!")
        }

        val snap = snapshot ?: return PsychroResult(null, null, null, "Temperature out of range!")

        val dp: Double
        val rh: Double
        if (actualWb <= 20.2) {
            var wbTenths = roundToNearestPointTwoTenths(actualWb)
            val dbTenths = roundToNearestPointTwoTenths(actualDb)
            if (wbTenths == 202) wbTenths = 200
            dp = snap.dpStd.get(dbTenths, wbTenths)
            rh = snap.rhStd.get(dbTenths, wbTenths)
        } else {
            val wbTenths = roundToNearestHalfTenths(actualWb)
            val dbTenths = roundToNearestHalfTenths(actualDb)
            dp = snap.dpHigh.get(dbTenths, wbTenths)
            rh = snap.rhHigh.get(dbTenths, wbTenths)
        }

        if (dp.isNaN() || rh.isNaN()) {
            return PsychroResult(null, null, null, "Temperature out of range!")
        }

        val vp = getVpExact(dp)
        return PsychroResult(dp, rh, vp, null)
    }

    /**
     * Vapor Pressure calculation strictly using flat tenths array lookup.
     */
    fun getVpExact(dewPoint: Double): Double? {
        if (dewPoint < -60.0 || dewPoint > 50.9) return null
        val snap = snapshot ?: return null
        val idx = (dewPoint * 10.0).roundToInt() + VP_OFFSET
        if (idx !in snap.vpByTenths.indices) return null
        val v = snap.vpByTenths[idx]
        return if (v.isNaN()) null else v
    }

    /**
     * MSLP calculation strictly matching IMD 800mb bar reduction & correction tables.
     */
    fun calculateMslp(originalDb: Double, originalSlp: Double): Double? {
        val snap = snapshot ?: return null
        val lowers = snap.barLowers
        val uppers = snap.barUppers
        var rowIdx = -1
        for (i in lowers.indices) {
            if (originalDb >= lowers[i] && originalDb <= uppers[i]) {
                rowIdx = i
                break
            }
        }
        if (rowIdx < 0) return null

        val nearestEvenSlp = floor(originalSlp / 2.0) * 2.0
        val evenInt = nearestEvenSlp.toInt()
        val off = evenInt - snap.barSlpMin
        if (off < 0 || off % 2 != 0) return null
        val colIdx = off / 2
        if (colIdx >= snap.barCols) return null

        val rowBase = rowIdx * snap.barCols
        val baseMslp = snap.barGrid[rowBase + colIdx]
        if (baseMslp.isNaN()) return null

        val diffTenths = ((originalSlp - nearestEvenSlp) * 10.0).roundToInt()
        if (diffTenths == 0) {
            return baseMslp
        }

        val nextColIdx = colIdx + 1
        if (nextColIdx >= snap.barCols) return null
        val nextMslp = snap.barGrid[rowBase + nextColIdx]
        if (nextMslp.isNaN()) return null

        val mslpDiff = (nextMslp - baseMslp).roundToInt()
        val corrIdx = (diffTenths - 1) * CORR_COLS + (mslpDiff - CORR_COL_MIN)
        val tableCorr = if (diffTenths in 1..CORR_ROWS && mslpDiff in CORR_COL_MIN until CORR_COL_MIN + CORR_COLS) {
            snap.corrGrid[corrIdx]
        } else {
            Double.NaN
        }
        val correction = if (!tableCorr.isNaN()) {
            tableCorr
        } else {
            val pressureDiff = diffTenths / 10.0
            ((mslpDiff * pressureDiff / 2.0) * 10.0).roundToInt() / 10.0
        }
        return baseMslp + correction
    }
}
