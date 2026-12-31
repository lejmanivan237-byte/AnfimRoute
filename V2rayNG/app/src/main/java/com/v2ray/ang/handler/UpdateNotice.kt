package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The update to tell about on every return to the app. It is remembered between checks, because
 * GitHub limits how often one address may ask, and people on one server share an address.
 */
object UpdateNotice {
    private const val FRESH_MS = 60 * 60 * 1000L
    private const val RETRY_MS = 10 * 60 * 1000L

    suspend fun pending(): CheckUpdateResult? = withContext(Dispatchers.IO) {
        val wait = MmkvManager.decodeSettingsLong(AppConfig.PREF_UPDATE_NEXT_CHECK, 0L) - System.currentTimeMillis()
        // A wait longer than the longest one means the clock was moved back.
        if (wait <= 0 || wait > FRESH_MS) {
            try {
                remember(UpdateCheckerManager.checkForUpdate())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to check for updates", e)
                checkAgainIn(RETRY_MS)
            }
        }
        MmkvManager.decodeSettingsString(AppConfig.PREF_UPDATE_NOTICE)
            ?.takeIf { it.isNotBlank() }
            ?.let { JsonUtil.fromJsonSafe(it, CheckUpdateResult::class.java) }
            // The remembered release may be the one installed by now.
            ?.takeIf { UpdateCheckerManager.isNewer(it.latestVersion.orEmpty()) }
    }

    /** Keeps the answer of a check that succeeded. */
    fun remember(result: CheckUpdateResult) {
        val stored = if (result.hasUpdate) JsonUtil.toJson(result) else ""
        MmkvManager.encodeSettings(AppConfig.PREF_UPDATE_NOTICE, stored)
        checkAgainIn(FRESH_MS)
    }

    private fun checkAgainIn(millis: Long) {
        MmkvManager.encodeSettings(AppConfig.PREF_UPDATE_NEXT_CHECK, System.currentTimeMillis() + millis)
    }
}
