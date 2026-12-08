package com.foldstudio.wallpaper.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class GitHubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val contentType: String
)

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val isPrerelease: Boolean,
    val apkAsset: GitHubReleaseAsset?
)

sealed interface OtaUpdateState {
    data object Idle : OtaUpdateState

    data class Checking(val isManual: Boolean) : OtaUpdateState

    data class UpToDate(
        val currentVersion: String,
        val latestCheckedTag: String?,
        val checkedAtMillis: Long,
        val isManual: Boolean
    ) : OtaUpdateState

    data class UpdateAvailable(
        val currentVersion: String,
        val release: GitHubReleaseInfo,
        val isManual: Boolean
    ) : OtaUpdateState

    data class Downloading(
        val release: GitHubReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : OtaUpdateState

    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean
    ) : OtaUpdateState

    data class Error(
        val message: String,
        val isManual: Boolean
    ) : OtaUpdateState
}

class GitHubOtaUpdater private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<OtaUpdateState>(OtaUpdateState.Idle)
    val state: StateFlow<OtaUpdateState> = _state.asStateFlow()

    fun getInstalledVersionName(): String = readInstalledVersionName(appContext)

    suspend fun checkForUpdates(isManual: Boolean, skippedTag: String?) {
        val current = _state.value
        if (current is OtaUpdateState.Checking || current is OtaUpdateState.Downloading) {
            return
        }

        val currentVersion = getInstalledVersionName()
        _state.value = OtaUpdateState.Checking(isManual = isManual)

        val result = withContext(Dispatchers.IO) {
            runCatching { fetchLatestRelease() }
        }

        result.onSuccess { latestRelease ->
            val now = System.currentTimeMillis()
            if (latestRelease == null) {
                _state.value = OtaUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    latestCheckedTag = null,
                    checkedAtMillis = now,
                    isManual = isManual
                )
                return
            }

            if (shouldPromptForUpdate(
                    installedVersion = currentVersion,
                    release = latestRelease,
                    skippedTag = skippedTag,
                    isManualCheck = isManual
                )
            ) {
                _state.value = OtaUpdateState.UpdateAvailable(
                    currentVersion = currentVersion,
                    release = latestRelease,
                    isManual = isManual
                )
            } else {
                _state.value = OtaUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    latestCheckedTag = latestRelease.tagName,
                    checkedAtMillis = now,
                    isManual = isManual
                )
            }
        }.onFailure { err ->
            _state.value = OtaUpdateState.Error(
                message = err.message ?: "Unable to reach GitHub releases",
                isManual = isManual
            )
        }
    }

    suspend fun downloadAndInstall(activityContext: Context, release: GitHubReleaseInfo) {
        val asset = release.apkAsset
        if (asset == null) {
            openReleaseInBrowser(activityContext, release.htmlUrl)
            return
        }
        if (_state.value is OtaUpdateState.Downloading) return

        val totalSize = asset.sizeBytes.coerceAtLeast(0L)
        _state.value = OtaUpdateState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = totalSize
        )

        val downloadResult = withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(appContext.cacheDir, "ota_updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { stale ->
                    runCatching { stale.delete() }
                }

                val safeName = asset.name
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }
                val finalApk = File(updatesDir, safeName)
                val tempApk = File(updatesDir, "$safeName.tmp")

                val conn = openFollowedConnection(asset.downloadUrl, acceptHeader = "*/*")
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        error("Download failed (HTTP $code)")
                    }
                    val resolvedTotal = conn.contentLengthLong.takeIf { it > 0L } ?: totalSize
                    var downloaded = 0L
                    var lastEmitMillis = 0L

                    conn.inputStream.use { input ->
                        FileOutputStream(tempApk).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMillis >= 100L ||
                                    (resolvedTotal > 0L && downloaded >= resolvedTotal)
                                ) {
                                    lastEmitMillis = now
                                    _state.value = OtaUpdateState.Downloading(
                                        release = release,
                                        downloadedBytes = downloaded,
                                        totalBytes = resolvedTotal
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!tempApk.renameTo(finalApk)) {
                        tempApk.copyTo(finalApk, overwrite = true)
                        tempApk.delete()
                    }
                    finalApk
                } finally {
                    conn.disconnect()
                }
            }
        }

        downloadResult.onSuccess { apkFile ->
            val canInstall = canRequestInstalls()
            _state.value = OtaUpdateState.ReadyToInstall(
                release = release,
                apkFile = apkFile,
                needsInstallPermission = !canInstall
            )
            if (canInstall) {
                withContext(Dispatchers.Main) {
                    launchPackageInstaller(activityContext, apkFile)
                }
            }
        }.onFailure { err ->
            _state.value = OtaUpdateState.Error(
                message = err.message ?: "APK download failed",
                isManual = true
            )
        }
    }

    fun installOrRequestPermission(activityContext: Context) {
        val current = _state.value as? OtaUpdateState.ReadyToInstall ?: return
        if (!canRequestInstalls()) {
            _state.value = current.copy(needsInstallPermission = true)
            launchInstallPermissionSettings(activityContext)
        } else {
            _state.value = current.copy(needsInstallPermission = false)
            launchPackageInstaller(activityContext, current.apkFile)
        }
    }

    fun onAppResumed(activityContext: Context) {
        val current = _state.value as? OtaUpdateState.ReadyToInstall ?: return
        if (current.needsInstallPermission && canRequestInstalls()) {
            _state.value = current.copy(needsInstallPermission = false)
            launchPackageInstaller(activityContext, current.apkFile)
        }
    }

    fun markReleaseSkipped(release: GitHubReleaseInfo) {
        _state.value = OtaUpdateState.UpToDate(
            currentVersion = getInstalledVersionName(),
            latestCheckedTag = release.tagName,
            checkedAtMillis = System.currentTimeMillis(),
            isManual = false
        )
    }

    fun openReleaseInBrowser(activityContext: Context, url: String = RELEASES_WEB_URL) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (activityContext !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            activityContext.startActivity(intent)
        }.onFailure { err ->
            _state.value = OtaUpdateState.Error(
                message = err.message ?: "Unable to open browser",
                isManual = true
            )
        }
    }

    private fun fetchLatestRelease(): GitHubReleaseInfo? {
        val latestConn = openFollowedConnection(
            LATEST_RELEASE_API_URL,
            acceptHeader = "application/vnd.github+json"
        )
        try {
            when (val code = latestConn.responseCode) {
                in 200..299 -> {
                    val body = latestConn.inputStream.bufferedReader().use { it.readText() }
                    return parseReleaseJson(JSONObject(body))
                }
                404 -> {
                    // Repository has no published "latest" release yet; inspect recent releases list
                    val listConn = openFollowedConnection(
                        RELEASES_LIST_API_URL,
                        acceptHeader = "application/vnd.github+json"
                    )
                    try {
                        val listCode = listConn.responseCode
                        if (listCode !in 200..299) {
                            if (listCode == 404) return null
                            error("GitHub API returned HTTP $listCode")
                        }
                        val listBody = listConn.inputStream.bufferedReader().use { it.readText() }
                        val array = JSONArray(listBody)
                        for (i in 0 until array.length()) {
                            val parsed = parseReleaseJson(array.getJSONObject(i))
                            if (parsed != null) return parsed
                        }
                        return null
                    } finally {
                        listConn.disconnect()
                    }
                }
                else -> {
                    val rateMsg = latestConn.errorStream?.bufferedReader()?.use { it.readText() }
                        ?.takeIf { it.isNotBlank() }
                        ?.let { runCatching { JSONObject(it).optString("message") }.getOrNull() }
                    error(rateMsg ?: "GitHub API returned HTTP $code")
                }
            }
        } finally {
            latestConn.disconnect()
        }
    }

    private fun openFollowedConnection(urlString: String, acceptHeader: String): HttpURLConnection {
        var currentUrl = urlString
        var redirects = 0
        while (redirects <= 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "FoldScapeStudio-OTA")
                if (currentUrl.startsWith("https://api.github.com")) {
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    error("Redirect response missing Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return conn
        }
        error("Too many HTTP redirects while contacting GitHub")
    }

    private fun canRequestInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    private fun launchInstallPermissionSettings(activityContext: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        ).apply {
            if (activityContext !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            activityContext.startActivity(intent)
        }.onFailure { err ->
            _state.value = OtaUpdateState.Error(
                message = err.message ?: "Unable to open install permission settings",
                isManual = true
            )
        }
    }

    private fun launchPackageInstaller(activityContext: Context, apkFile: File) {
        if (!apkFile.exists()) {
            _state.value = OtaUpdateState.Error(
                message = "Downloaded APK file is no longer available in cache",
                isManual = true
            )
            return
        }
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (activityContext !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            activityContext.startActivity(installIntent)
        }.onFailure { err ->
            _state.value = OtaUpdateState.Error(
                message = err.message ?: "Unable to launch package installer",
                isManual = true
            )
        }
    }

    companion object {
        const val GITHUB_OWNER = "InnerKobold"
        const val GITHUB_REPO = "FoldWallpaperStudio"
        const val GITHUB_REPO_SLUG = "$GITHUB_OWNER/$GITHUB_REPO"
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        const val RELEASES_LIST_API_URL =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=5"
        const val RELEASES_WEB_URL =
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

        @Volatile
        private var instance: GitHubOtaUpdater? = null

        fun getInstance(context: Context): GitHubOtaUpdater {
            return instance ?: synchronized(this) {
                instance ?: GitHubOtaUpdater(context).also { instance = it }
            }
        }

        fun isOtaEnabledForBuild(context: Context): Boolean =
            (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

        @Suppress("DEPRECATION")
        fun readInstalledVersionName(context: Context): String = runCatching {
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                ?.versionName
                ?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "1.0.0"

        fun normalizeVersionParts(rawVersion: String): List<Int> {
            val stripped = rawVersion.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            val parts = stripped.split('.')
                .mapNotNull { segment -> segment.trim().toIntOrNull() }
            return parts.ifEmpty { listOf(0) }
        }

        fun compareVersions(installedVersion: String, remoteTag: String): Int {
            val localParts = normalizeVersionParts(installedVersion)
            val remoteParts = normalizeVersionParts(remoteTag)
            val maxLen = maxOf(localParts.size, remoteParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                val cmp = r.compareTo(l)
                if (cmp != 0) return cmp
            }
            return 0
        }

        fun selectBestApkAsset(assets: List<GitHubReleaseAsset>): GitHubReleaseAsset? {
            val apkCandidates = assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) ||
                    asset.contentType.equals(
                        "application/vnd.android.package-archive",
                        ignoreCase = true
                    )
            }
            if (apkCandidates.isEmpty()) return null
            return apkCandidates.firstOrNull {
                !it.name.contains("debug", ignoreCase = true)
            } ?: apkCandidates.firstOrNull()
        }

        fun shouldPromptForUpdate(
            installedVersion: String,
            release: GitHubReleaseInfo,
            skippedTag: String?,
            isManualCheck: Boolean
        ): Boolean {
            if (compareVersions(installedVersion, release.tagName) <= 0) {
                return false
            }
            if (!isManualCheck &&
                !skippedTag.isNullOrBlank() &&
                release.tagName.equals(skippedTag, ignoreCase = true)
            ) {
                return false
            }
            return true
        }

        fun parseReleaseJson(obj: JSONObject): GitHubReleaseInfo? {
            if (obj.optBoolean("draft", false)) return null
            val tagName = obj.optString("tag_name").trim()
            if (tagName.isBlank()) return null
            val title = obj.optString("name").trim().ifBlank { tagName }
            val releaseNotes = obj.optString("body").trim()
            val htmlUrl = obj.optString("html_url").trim().ifBlank { RELEASES_WEB_URL }
            val publishedAt = obj.optString("published_at").trim()
            val isPrerelease = obj.optBoolean("prerelease", false)

            val assetsArray = obj.optJSONArray("assets") ?: JSONArray()
            val assets = buildList {
                for (i in 0 until assetsArray.length()) {
                    val assetObj = assetsArray.getJSONObject(i)
                    val downloadUrl = assetObj.optString("browser_download_url").trim()
                    val name = assetObj.optString("name").trim()
                    if (name.isNotBlank() && downloadUrl.isNotBlank()) {
                        add(
                            GitHubReleaseAsset(
                                name = name,
                                downloadUrl = downloadUrl,
                                sizeBytes = assetObj.optLong("size", 0L),
                                contentType = assetObj.optString("content_type", "")
                            )
                        )
                    }
                }
            }

            return GitHubReleaseInfo(
                tagName = tagName,
                title = title,
                releaseNotes = releaseNotes,
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
                isPrerelease = isPrerelease,
                apkAsset = selectBestApkAsset(assets)
            )
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 KB"
            if (bytes < 1024L * 1024L) {
                val kb = (bytes / 1024L).coerceAtLeast(1L)
                return "$kb KB"
            }
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
