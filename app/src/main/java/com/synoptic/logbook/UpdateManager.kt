package com.synoptic.logbook

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class UpdateInfo(
    val version: String,
    val releaseTitle: String,
    val changelog: String,
    val apkUrl: String,
    val apkFileName: String
)

object UpdateManager {

    private const val GITHUB_REPO_OWNER = "Aman6390"
    private const val GITHUB_REPO_NAME = "synoptic-logbook"
    private const val GITHUB_API_URL =
        "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
    const val APP_DOWNLOAD_URL =
        "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest/download/synoptic-logbook-latest.apk"

    fun buildShareText(): String =
        "Download Synoptic Pad:\n$APP_DOWNLOAD_URL"

    /** Shares the constant latest-release APK download link via the Android share sheet. */
    fun shareApp(context: Context) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Synoptic Pad")
            putExtra(Intent.EXTRA_TEXT, buildShareText())
        }
        val chooser = Intent.createChooser(shareIntent, "Share Synoptic Pad").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Checks the GitHub Releases API for the latest release.
     * Returns [UpdateInfo] if a newer version is available, or null if up to date / on error.
     */
    suspend fun checkLatestRelease(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "SynopticPad-App")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)

            val tagName = json.optString("tag_name", "").trim()
            val releaseTitle = json.optString("name", tagName)
            val changelog = json.optString("body", "Bug fixes and improvements.")

            if (!isNewerVersion(remoteTag = tagName, currentVersion = currentVersion)) {
                return@withContext null
            }

            // Find the APK file among release assets
            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apkUrl: String? = null
            var apkName: String? = null

            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    apkName = name
                    break
                }
            }

            if (apkUrl.isNullOrBlank() || apkName.isNullOrBlank()) {
                return@withContext null
            }

            UpdateInfo(
                version = tagName,
                releaseTitle = releaseTitle,
                changelog = changelog,
                apkUrl = apkUrl,
                apkFileName = apkName
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Compares remote semantic version against current local version.
     * Handles formats like "v1.2.0", "1.2", "v1.0".
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        if (remoteTag.isBlank() || currentVersion.isBlank()) return false
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersion.trim().removePrefix("v").removePrefix("V")

        val remoteParts = cleanRemote.split(".").mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }
        val currentParts = cleanCurrent.split(".").mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    /**
     * Downloads the APK file to the app's cache directory, calling [onProgress] (0.0 to 1.0)
     * on the main thread. Returns the downloaded [File] upon completion.
     */
    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        fileName: String,
        onProgress: (Float) -> Unit
    ): File? {
        val updatesDir = File(context.cacheDir, "updates")
        return downloadApkToDir(
            updatesDir = updatesDir,
            apkUrl = apkUrl,
            fileName = fileName,
            progressDispatcher = Dispatchers.Main.immediate,
            onProgress = onProgress
        )
    }

    internal suspend fun downloadApkToDir(
        updatesDir: File,
        apkUrl: String,
        fileName: String,
        progressDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
        openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        var activeConn: HttpURLConnection? = null
        val tmpFile = File(updatesDir, "$fileName.tmp")
        try {
            if (!updatesDir.exists()) updatesDir.mkdirs()

            val apkFile = File(updatesDir, fileName)
            var currentUrl = URL(apkUrl)
            var redirects = 0

            // GitHub releases redirect from github.com to github-production-release-asset-*.s3.amazonaws.com
            while (true) {
                val conn = openConnection(currentUrl).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "SynopticPad-App")
                }
                activeConn = conn
                val responseCode = conn.responseCode
                if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                    responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                    responseCode == 307 ||
                    responseCode == 308
                ) {
                    if (redirects >= 5) return@withContext null
                    val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                        ?: return@withContext null
                    currentUrl = URL(currentUrl, location)
                    conn.disconnect()
                    redirects++
                } else {
                    break
                }
            }

            val finalConnection = activeConn ?: return@withContext null
            if (finalConnection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val totalBytes = finalConnection.contentLengthLong
            var totalRead = 0L
            var lastReportedProgress = -1f
            finalConnection.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var bytesRead: Int

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        if (totalBytes > 0) {
                            val progress = (totalRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            if (lastReportedProgress < 0f ||
                                progress - lastReportedProgress >= 0.02f ||
                                (progress >= 1f && lastReportedProgress < 1f)
                            ) {
                                lastReportedProgress = progress
                                withContext(progressDispatcher) {
                                    onProgress(progress)
                                }
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (totalBytes > 0 && totalRead != totalBytes) {
                tmpFile.delete()
                return@withContext null
            }

            if (!tmpFile.renameTo(apkFile)) {
                if (apkFile.exists()) apkFile.delete()
                if (!tmpFile.renameTo(apkFile)) {
                    tmpFile.delete()
                    return@withContext null
                }
            }
            apkFile
        } catch (e: Exception) {
            tmpFile.delete()
            e.printStackTrace()
            null
        } finally {
            activeConn?.disconnect()
        }
    }

    /**
     * Prompts the Android OS package installer to install the downloaded APK.
     */
    fun installApk(context: Context, apkFile: File) {
        if (!apkFile.exists()) return

        // On Android 8.0+ check if unknown sources permission is granted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permissionIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
