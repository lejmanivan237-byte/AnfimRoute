package com.v2ray.ang.handler

import android.os.Build
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.GitHubRelease
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.extension.concatUrl
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Looks for an official release of AnfimRoute newer than the installed one. */
object UpdateCheckerManager {
    suspend fun checkForUpdate(): CheckUpdateResult = withContext(Dispatchers.IO) {
        val list = fetch(AppConfig.APP_API_URL + "?per_page=30")
            ?: throw IllegalStateException("Failed to get response")
        val releases = JsonUtil.fromJsonSafe(list, Array<GitHubRelease>::class.java)
            ?: throw IllegalStateException("Unexpected response")

        // Test builds are published as pre-releases, so only official releases are offered.
        // Many test builds can push the official one off the list, hence the second request.
        val release = releases
            .filterNot { it.prerelease || it.draft }
            .maxWithOrNull { a, b -> compareVersions(versionOf(a), versionOf(b)) }
            ?: fetch(AppConfig.APP_API_URL.concatUrl("latest"))
                ?.let { JsonUtil.fromJsonSafe(it, GitHubRelease::class.java) }
            ?: return@withContext CheckUpdateResult(hasUpdate = false)

        val version = versionOf(release)
        LogUtil.i(AppConfig.TAG, "Latest release: $version (current: ${BuildConfig.ANFIM_VERSION})")
        if (!isNewer(version)) return@withContext CheckUpdateResult(hasUpdate = false)

        val asset = assetFor(release, Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
        CheckUpdateResult(
            hasUpdate = true,
            latestVersion = version,
            releaseNotes = release.body.orEmpty(),
            // Without a fitting file the page of the release is opened.
            downloadUrl = asset?.browserDownloadUrl ?: release.htmlUrl,
            publishedAt = release.publishedAt,
            size = asset?.size ?: 0
        )
    }

    fun isNewer(version: String): Boolean =
        version.isNotBlank() && compareVersions(version, BuildConfig.ANFIM_VERSION) > 0

    /** Tags look like "v1.1" or "v1.1-60", where the last number counts builds. */
    private fun versionOf(release: GitHubRelease): String =
        release.tagName.removePrefix("v").substringBefore("-")

    private fun fetch(url: String): String? {
        val direct = HttpUtil.getUrlContent(UrlContentRequest(url = url, timeout = 5000))
        if (!direct.isNullOrEmpty()) return direct
        return HttpUtil.getUrlContent(
            UrlContentRequest(
                url = url,
                timeout = 5000,
                httpPort = SettingsManager.getHttpPort(),
                proxyUsername = SettingsManager.getSocksUsername(),
                proxyPassword = SettingsManager.getSocksPassword()
            )
        )?.takeIf { it.isNotEmpty() }
    }

    private fun compareVersions(version1: String, version2: String): Int {
        val v1 = version1.split(".")
        val v2 = version2.split(".")

        for (i in 0 until maxOf(v1.size, v2.size)) {
            val num1 = v1.getOrNull(i)?.toIntOrNull() ?: 0
            val num2 = v2.getOrNull(i)?.toIntOrNull() ?: 0
            if (num1 != num2) return num1.compareTo(num2)
        }
        return 0
    }

    private fun assetFor(release: GitHubRelease, abi: String): GitHubRelease.Asset? {
        val apks = release.assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        val own = if (abi == "arm64-v8a") apks.firstOrNull { it.name.contains("arm64", true) } else null
        return own ?: apks.firstOrNull { it.name.contains("universal", true) }
    }
}
