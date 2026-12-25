package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val releasePageUrl: String
) {
    val sizeMbLabel: String
        get() = if (apkSizeBytes > 0L) {
            String.format("%.1f MB", apkSizeBytes / (1024.0 * 1024.0))
        } else ""
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object NoReleasesYet : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object AppUpdateManager {
    const val GITHUB_OWNER = "kathandev25-lab"
    const val GITHUB_REPO = "King-s-classes"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private fun isTrustedGitHubUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase().orEmpty()
        return host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.')
            .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    }

    fun isRemoteNewer(remoteVersion: String, currentVersion: String = BuildConfig.VERSION_NAME): Boolean {
        val remoteParts = parseVersionParts(remoteVersion)
        val currentParts = parseVersionParts(currentVersion)
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "KingsClasses/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext UpdateCheckResult.NoReleasesYet
                }
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("GitHub returned HTTP ${response.code}.")
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext UpdateCheckResult.NoReleasesYet
                }

                val json = JSONObject(body)
                if (json.optBoolean("draft", false)) {
                    return@withContext UpdateCheckResult.NoReleasesYet
                }

                val tagName = json.optString("tag_name").trim()
                val displayVersion = tagName.removePrefix("v").removePrefix("V").ifBlank { tagName }
                if (!isRemoteNewer(tagName, BuildConfig.VERSION_NAME)) {
                    return@withContext UpdateCheckResult.UpToDate
                }

                val htmlUrl = json.optString("html_url").ifBlank { RELEASES_PAGE_URL }
                val rawNotes = json.optString("body").trim()
                val cleanNotes = rawNotes
                    .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
                    .trim()
                    .take(450)

                val assets = json.optJSONArray("assets")
                var chosenUrl = ""
                var chosenName = "kings-classes-v$displayVersion.apk"
                var chosenSize = 0L

                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (name.endsWith(".apk", ignoreCase = true) && isTrustedGitHubUrl(url)) {
                            val isReleaseMatch = name.contains("release", ignoreCase = true) ||
                                name.contains("kings", ignoreCase = true)
                            if (chosenUrl.isBlank() || isReleaseMatch) {
                                chosenUrl = url
                                chosenName = name
                                chosenSize = asset.optLong("size", 0L)
                                if (isReleaseMatch) break
                            }
                        }
                    }
                }

                UpdateCheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        tagName = tagName,
                        versionName = displayVersion,
                        releaseNotes = cleanNotes,
                        apkDownloadUrl = chosenUrl,
                        apkFileName = chosenName.replace(Regex("[^a-zA-Z0-9._-]"), "_"),
                        apkSizeBytes = chosenSize,
                        releasePageUrl = if (isTrustedGitHubUrl(htmlUrl)) htmlUrl else RELEASES_PAGE_URL
                    )
                )
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.localizedMessage ?: "Couldn't check for updates right now.")
        }
    }

    suspend fun downloadApk(
        context: Context,
        updateInfo: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(isTrustedGitHubUrl(updateInfo.apkDownloadUrl)) {
                "Invalid APK download link."
            }
            val updatesDir = File(context.applicationContext.cacheDir, "updates").apply {
                if (!exists()) mkdirs()
                // Clean old cached APKs to keep storage lean
                listFiles()?.forEach { runCatching { it.delete() } }
            }
            val targetFile = File(updatesDir, updateInfo.apkFileName.ifBlank { "kings-classes-update.apk" })

            val request = Request.Builder()
                .url(updateInfo.apkDownloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "KingsClasses/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Download failed (HTTP ${response.code}).")
                }
                val body = response.body ?: error("Empty download response.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: updateInfo.apkSizeBytes
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        var lastReported = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReported) {
                                    lastReported = pct
                                    withContext(Dispatchers.Main) {
                                        onProgress(pct / 100f)
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }
            withContext(Dispatchers.Main) { onProgress(1f) }
            targetFile
        }
    }

    fun canInstallUnknownApps(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    fun openReleasePage(context: Context, url: String) {
        val safeUrl = if (isTrustedGitHubUrl(url)) url else RELEASES_PAGE_URL
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
