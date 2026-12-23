package com.synoptic.logbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareAppTest {
    @Test
    fun shareTextIncludesConstantLatestApkUrl() {
        val expectedUrl =
            "https://github.com/Aman6390/synoptic-logbook/releases/latest/download/synoptic-logbook-latest.apk"
        assertEquals(expectedUrl, UpdateManager.APP_DOWNLOAD_URL)
        val shareText = UpdateManager.buildShareText()
        assertTrue(shareText.contains(expectedUrl))
    }
}
