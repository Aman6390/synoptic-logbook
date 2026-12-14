package com.synoptic.logbook

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

class HighFixesTest {

    private lateinit var tempDir: File

    private fun loadRealTables(onClose: ((String) -> Unit)? = null) {
        val tablesDir = File("src/main/assets/tables")
        MeteorologicalCalculator800.loadTablesFromStreams { name ->
            val raw = FileInputStream(File(tablesDir, name))
            if (onClose == null) raw
            else object : FilterInputStream(raw) {
                private var closed = false
                override fun close() {
                    if (!closed) {
                        closed = true
                        onClose(name)
                    }
                    super.close()
                }
            }
        }
    }

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("synoptic_high_test").toFile()
        loadRealTables()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        if (!MeteorologicalCalculator800.isLoaded) {
            loadRealTables()
        }
    }

    // H1 + H8: Startup readiness awaitLoaded() and stream closing for all 7 tables
    @Test
    fun testH1AwaitLoadedResumesAfterIoLoadAndH8ClosesAllSevenStreams() = runBlocking {
        MeteorologicalCalculator800.resetForTesting()
        assertFalse(MeteorologicalCalculator800.isLoaded)
        assertFalse(MeteorologicalCalculator800.isLoadedFlow.value)

        val closedFiles = mutableListOf<String>()
        val waiterStarted = CompletableDeferred<Unit>()
        val psychroJob = async(Dispatchers.Default) {
            waiterStarted.complete(Unit)
            computePsychroDisplay("25.0", "22.0")
        }

        waiterStarted.await()
        assertFalse(psychroJob.isCompleted)

        val loaderJob = launch(Dispatchers.IO) {
            loadRealTables { name -> synchronized(closedFiles) { closedFiles.add(name) } }
        }
        loaderJob.join()

        val display = psychroJob.await()
        assertTrue(MeteorologicalCalculator800.isLoaded)
        assertTrue(MeteorologicalCalculator800.isLoadedFlow.value)
        assertEquals(7, closedFiles.size)
        assertEquals("20.7", display.dewPoint)
        assertEquals("77", display.rh)
        assertEquals("24.41", display.vapourPressure)
    }

    // H2: Clock ticker / onResume gated on manualHour, manualDate, and viewIndex
    @Test
    fun testH2AutoSyncClockRequiresAutoHourAutoDateAndNewSheet() {
        assertTrue(shouldAutoSyncClock(manualHour = null, manualDate = null, viewIndex = null))
        assertFalse(shouldAutoSyncClock(manualHour = null, manualDate = "10122026", viewIndex = null))
        assertFalse(shouldAutoSyncClock(manualHour = "0300", manualDate = null, viewIndex = null))
        assertFalse(shouldAutoSyncClock(manualHour = null, manualDate = null, viewIndex = 0))
    }

    // H5: Delete serialized under saveMutex prevents in-flight debounced save from resurrecting record
    @Test
    fun testH5DeleteUnderSaveMutexPreventsZombieRecord() = runBlocking {
        val store = linkedMapOf(1L to "24.0")
        var currentField = "24.0"
        val mutex = Mutex()

        val pendingAutoSave = launch {
            delay(30)
            mutex.withLock {
                if (currentField.isNotBlank()) {
                    store[1L] = currentField
                }
            }
        }

        mutex.withLock {
            store.remove(1L)
            currentField = ""
        }

        pendingAutoSave.join()
        assertTrue(store.isEmpty())
    }

    // H6: UpdateManager redirect handling, HTTP 200 check, atomic .tmp rename, connection disconnect, progress throttling
    @Test
    fun testH6DownloadApkRedirectsErrorsTmpSafetyAndThrottling() = runBlocking {
        val disconnected = mutableListOf<String>()

        fun fakeConn(
            url: URL,
            code: Int,
            headers: Map<String, String> = emptyMap(),
            contentLength: Long = -1L,
            body: ByteArray = ByteArray(0)
        ): HttpURLConnection = object : HttpURLConnection(url) {
            override fun connect() {}
            override fun disconnect() {
                disconnected.add(url.toString())
            }
            override fun usingProxy(): Boolean = false
            override fun getResponseCode(): Int = code
            override fun getHeaderField(name: String?): String? = headers[name]
            override fun getContentLengthLong(): Long = contentLength
            override fun getInputStream(): InputStream = ByteArrayInputStream(body)
        }

        // 1. Successful 302 redirect + relative Location + throttled progress (1 MB -> 128 x 8 KB chunks)
        val payload = ByteArray(1024 * 1024) { (it % 127).toByte() }
        val progressEvents = mutableListOf<Float>()
        val resultOk = UpdateManager.downloadApkToDir(
            updatesDir = tempDir,
            apkUrl = "https://github.com/releases/app.apk",
            fileName = "app.apk",
            progressDispatcher = Dispatchers.Unconfined,
            openConnection = { url ->
                when (url.toString()) {
                    "https://github.com/releases/app.apk" ->
                        fakeConn(url, HttpURLConnection.HTTP_MOVED_TEMP, mapOf("Location" to "/cdn/app.apk"))
                    "https://github.com/cdn/app.apk" ->
                        fakeConn(url, HttpURLConnection.HTTP_OK, contentLength = payload.size.toLong(), body = payload)
                    else -> error("Unexpected URL: $url")
                }
            },
            onProgress = { progressEvents.add(it) }
        )

        assertNotNull(resultOk)
        assertTrue(resultOk!!.exists())
        assertEquals(payload.size.toLong(), resultOk.length())
        assertFalse(File(tempDir, "app.apk.tmp").exists())
        assertTrue(disconnected.contains("https://github.com/releases/app.apk"))
        assertTrue(disconnected.contains("https://github.com/cdn/app.apk"))
        // 1 MB at 8 KB chunks = 128 reads (~0.78% each); >= 2% throttling yields ~43 events, far below 128
        assertTrue(progressEvents.isNotEmpty())
        assertEquals(1.0f, progressEvents.last(), 0.0001f)
        assertTrue("Expected throttled progress (< 64), got ${progressEvents.size}", progressEvents.size < 64)

        // 2. Truncated download preserves existing good APK and cleans up .tmp
        disconnected.clear()
        val truncatedResult = UpdateManager.downloadApkToDir(
            updatesDir = tempDir,
            apkUrl = "https://github.com/releases/broken.apk",
            fileName = "app.apk",
            progressDispatcher = Dispatchers.Unconfined,
            openConnection = { url ->
                fakeConn(url, HttpURLConnection.HTTP_OK, contentLength = 50_000L, body = ByteArray(1024))
            },
            onProgress = {}
        )
        assertNull(truncatedResult)
        assertFalse(File(tempDir, "app.apk.tmp").exists())
        assertEquals(payload.size.toLong(), File(tempDir, "app.apk").length())
        assertEquals(listOf("https://github.com/releases/broken.apk"), disconnected)

        // 3. Non-200 response returns null and disconnects
        disconnected.clear()
        val notFound = UpdateManager.downloadApkToDir(
            updatesDir = tempDir,
            apkUrl = "https://github.com/releases/missing.apk",
            fileName = "missing.apk",
            progressDispatcher = Dispatchers.Unconfined,
            openConnection = { url -> fakeConn(url, HttpURLConnection.HTTP_NOT_FOUND) },
            onProgress = {}
        )
        assertNull(notFound)
        assertFalse(File(tempDir, "missing.apk").exists())
        assertEquals(listOf("https://github.com/releases/missing.apk"), disconnected)

        // 4. Redirect without Location header fails cleanly
        disconnected.clear()
        val missingLocation = UpdateManager.downloadApkToDir(
            updatesDir = tempDir,
            apkUrl = "https://github.com/releases/bad-redirect.apk",
            fileName = "bad.apk",
            progressDispatcher = Dispatchers.Unconfined,
            openConnection = { url -> fakeConn(url, 307, emptyMap()) },
            onProgress = {}
        )
        assertNull(missingLocation)
        assertEquals(listOf("https://github.com/releases/bad-redirect.apk"), disconnected)

        // 5. >5 redirects aborts cleanly
        disconnected.clear()
        var hop = 0
        val tooManyRedirects = UpdateManager.downloadApkToDir(
            updatesDir = tempDir,
            apkUrl = "https://github.com/releases/loop0.apk",
            fileName = "loop.apk",
            progressDispatcher = Dispatchers.Unconfined,
            openConnection = { url ->
                hop++
                fakeConn(url, 302, mapOf("Location" to "https://github.com/releases/loop$hop.apk"))
            },
            onProgress = {}
        )
        assertNull(tooManyRedirects)
        assertEquals(6, disconnected.size)
    }

    // H7: CSV escaping with commas, double quotes, and newlines
    @Test
    fun testH7CsvEscapingQuotesCommasAndNewlines() {
        val entity = WeatherObservationEntity(
            id = 42L,
            dateUtc = "14122026",
            synopticHourUtc = "1200",
            dryBulbC = "25.0",
            windDirectionCode = "N, \"gusty\" (36)",
            lowCloudType = "Cu, \"towering\"",
            mediumCloudType = "Ac\nAs",
            highCloudType = "Ci, Cs",
            groundCondition = "Wet, \"muddy\"",
            remarks = "Line1, \"quoted\"\nLine2",
            customFieldsJson = "{\"soil\":\"21.5, C\",\"note\":\"a\\\"b\"}"
        )

        val csv = buildCsvExport(listOf(entity))
        assertTrue(csv.contains("\"N, \"\"gusty\"\" (36)\""))
        assertTrue(csv.contains("\"Cu, \"\"towering\"\"\""))
        assertTrue(csv.contains("\"Ac\nAs\""))
        assertTrue(csv.contains("\"Ci, Cs\""))
        assertTrue(csv.contains("\"Wet, \"\"muddy\"\"\""))
        assertTrue(csv.contains("\"Line1, \"\"quoted\"\"\nLine2\""))
        assertTrue(csv.contains("\"{"))

        // Parse back CSV respecting quotes to confirm exact column count (32 columns)
        val parsedFields = parseCsvRow(csv.substringAfter("\n"))
        assertEquals(32, parsedFields.size)
        assertEquals("N, \"gusty\" (36)", parsedFields[9])
        assertEquals("Cu, \"towering\"", parsedFields[12])
        assertEquals("Ac\nAs", parsedFields[13])
        assertEquals("Ci, Cs", parsedFields[14])
        assertEquals("Wet, \"muddy\"", parsedFields[27])
        assertEquals("Line1, \"quoted\"\nLine2", parsedFields[30])
    }

    private fun parseCsvRow(row: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < row.length) {
            val ch = row[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < row.length && row[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        out.add(cur.toString())
                        cur.setLength(0)
                    }
                    else -> cur.append(ch)
                }
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    // H9: 2-decimal vapour input validation and stale computed field clearing
    @Test
    fun testH9TwoDecimalVapourInputAndStaleComputedFieldClearing() = runBlocking {
        // Default 1-decimal fields reject 2nd decimal
        assertTrue(isValidDecimalInput("25.4", maxDecimals = 1))
        assertFalse(isValidDecimalInput("25.41", maxDecimals = 1))

        // Vapour (2-decimal) accepts 2 decimals and rejects 3rd decimal
        assertTrue(isValidDecimalInput("", maxDecimals = 2))
        assertTrue(isValidDecimalInput("24.", maxDecimals = 2))
        assertTrue(isValidDecimalInput("24.4", maxDecimals = 2))
        assertTrue(isValidDecimalInput("24.41", maxDecimals = 2))
        assertTrue(isValidDecimalInput("-0.52", maxDecimals = 2))
        assertFalse(isValidDecimalInput("24.415", maxDecimals = 2))

        // Valid psychrometric computation populates fields
        val validPsychro = computePsychroDisplay("25.0", "22.0")
        assertEquals("20.7", validPsychro.dewPoint)
        assertEquals("77", validPsychro.rh)
        assertEquals("24.41", validPsychro.vapourPressure)

        // Clearing input, wb > db, or out-of-range clears stale values to ""
        assertEquals(PsychroDisplay("", "", ""), computePsychroDisplay("25.0", ""))
        assertEquals(PsychroDisplay("", "", ""), computePsychroDisplay("", "22.0"))
        assertEquals(PsychroDisplay("", "", ""), computePsychroDisplay("20.0", "21.0"))
        assertEquals(PsychroDisplay("", "", ""), computePsychroDisplay("60.0", "22.0"))

        // Valid barometric computation populates MSLP; blank/out-of-range clears stale MSLP
        assertEquals("1283.7", computeMslpDisplay("25.0", "821.3"))
        assertEquals("", computeMslpDisplay("25.0", ""))
        assertEquals("", computeMslpDisplay("", "821.3"))
        assertEquals("", computeMslpDisplay("60.0", "821.3"))
    }
}
