package com.v2ray.ang.service

import android.content.Context
import com.v2ray.ang.core.CoreConfigManager
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.RealPingEvent
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.enums.PingType
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.isNotNullEmpty
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.OutboundEndpointParser
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SpeedtestManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

internal object RealPingExecutionLimiter {
    private val customConfigMutex = Mutex()

    suspend fun <T> run(configType: EConfigType, block: () -> T): T {
        // Custom profiles bypass speed-test trimming and start complete Xray configs.
        // Parallel teardown can abort the native probe process, so serialize their
        // JNI measurements globally across batches.
        return if (configType == EConfigType.CUSTOM) {
            customConfigMutex.withLock { block() }
        } else {
            block()
        }
    }
}

/**
 * Worker that runs a batch of real-ping tests independently.
 * Each batch owns its own CoroutineScope/dispatcher and can be cancelled separately.
 */
class RealPingWorkerService(
    private val context: Context,
    private val guids: List<String>,
    private val pingType: PingType = PingType.REAL,
    private val onEvent: (RealPingEvent) -> Unit = {}
) {
    private val job = SupervisorJob()
    private val concurrency = SettingsManager.getRealPingConcurrency()
    // Socket and ICMP checks mostly wait, so more of them can run at once than real tests.
    private val dispatcher = Executors.newFixedThreadPool(
        if (pingType == PingType.REAL) concurrency else concurrency * 2
    ).asCoroutineDispatcher()
    // Real tests that a TCP batch falls back to keep the limit of a real batch.
    private val fallbackPermits = Semaphore(concurrency)
    private val scope = CoroutineScope(job + dispatcher + CoroutineName("RealPingBatchWorker"))

    // Runs the blocking native probe so that a hung call can be abandoned after a timeout.
    private val probeExecutor = Executors.newCachedThreadPool()

    private val runningCount = AtomicInteger(0)
    private val totalCount = AtomicInteger(0)

    fun start() {
        val jobs = guids.map { guid ->
            totalCount.incrementAndGet()
            scope.launch {
                runningCount.incrementAndGet()
                try {
                    val result = when (pingType) {
                        PingType.TCP -> startTcping(guid)
                        PingType.REAL -> startRealPing(guid)
                        PingType.ICMP -> startIcmp(guid)
                    }
                    if (scope.isActive) {
                        onEvent(RealPingEvent.Result(guid, result))
                    }
                } catch (_: Throwable) {
                    // A failed probe still reports a result; otherwise its row never settles.
                    if (scope.isActive) {
                        onEvent(RealPingEvent.Result(guid, -1L))
                    }
                } finally {
                    val count = totalCount.decrementAndGet()
                    val left = runningCount.decrementAndGet()
                    if (scope.isActive) {
                        onEvent(RealPingEvent.Progress("$left / $count"))
                    }
                }
            }
        }

        scope.launch {
            try {
                joinAll(*jobs.toTypedArray())
                if (isActive) {
                    onEvent(RealPingEvent.Finish("0"))
                }
            } catch (_: CancellationException) {
                // If cancelled, don't send finish event to avoid confusion
            } finally {
                close()
            }
        }
    }

    fun cancel() {
        job.cancel()
    }

    private fun close() {
        try {
            dispatcher.close()
        } catch (_: Throwable) {
            // ignore
        }
        try {
            probeExecutor.shutdown()
        } catch (_: Throwable) {
            // ignore
        }
    }

    /**
     * The native delay probe, given a hard timeout so that one hung server cannot keep a
     * whole batch in the testing state. A probe that times out counts as a failure (-1).
     */
    private fun measureWithTimeout(config: String, url: String): Long {
        val probe = probeExecutor.submit(Callable<Long> {
            CoreNativeManager.measureOutboundDelay(config, url)
        })
        return try {
            probe.get(REAL_PING_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            probe.cancel(true)
            -1L
        } catch (_: Throwable) {
            -1L
        }
    }

    private suspend fun startRealPing(guid: String): Long {
        val retFailure = -1L

        val config = MmkvManager.decodeServerConfig(guid) ?: return retFailure
        if (!config.configType.isComplexType()
            && config.configType != EConfigType.HYSTERIA2
            && config.configType != EConfigType.WIREGUARD
            && config.alpn?.startsWith("h3") != true
            && config.server.isNotNullEmpty()
            && config.serverPort?.toIntOrNull() != null
        ) {
            val url = config.server.orEmpty()
            val port = config.serverPort.orEmpty().toInt()
            val tcpTime = SpeedtestManager.socketConnectTime(url, port, 1000)
            if (tcpTime <= -1L) {
                return retFailure
            }
        }

        // Custom profiles run one at a time and a dead one waits out the native timeouts, so
        // rule out the unreachable ones first, in parallel.
        if (config.configType == EConfigType.CUSTOM) {
            val connectTime = customConnectTime(guid)
            if (connectTime != null && connectTime <= -1L) return retFailure
        }

        val configResult = CoreConfigManager.getV2rayConfig4Speedtest(context, guid)
        if (!configResult.status) {
            return retFailure
        }
        val testUrl = SettingsManager.getDelayTestUrl()
        return RealPingExecutionLimiter.run(config.configType) {
            if (config.configType == EConfigType.CUSTOM) {
                // These run one at a time, and abandoning a probe that is still running could
                // let the next one overlap it, so they keep waiting out the native timeouts.
                CoreNativeManager.measureOutboundDelay(configResult.content, testUrl)
            } else {
                measureWithTimeout(configResult.content, testUrl)
            }
        }
    }

    /** TCP connect time to a custom profile's server, or null when TCP cannot check it. */
    private fun customConnectTime(guid: String): Long? {
        val raw = MmkvManager.decodeServerRaw(guid) ?: return null
        val endpoint = OutboundEndpointParser.tcpEndpoint(raw) ?: return null
        return SpeedtestManager.socketConnectTime(endpoint.host, endpoint.port, TCP_TIMEOUT_MS)
    }

    /**
     * Servers that plain TCP cannot reach (UDP protocols, chains, groups) get the real test
     * instead, so that a working server is never reported as dead.
     */
    private suspend fun startTcping(guid: String): Long {
        val config = MmkvManager.decodeServerConfig(guid) ?: return -1L
        if (config.configType == EConfigType.CUSTOM) {
            return customConnectTime(guid) ?: fallbackRealPing(guid)
        }
        val port = config.serverPort?.toIntOrNull()
        if (!config.configType.isComplexType()
            && config.configType != EConfigType.HYSTERIA2
            && config.configType != EConfigType.WIREGUARD
            && config.alpn?.split(',')?.all { it.trim().startsWith("h3") } != true
            && config.server.isNotNullEmpty()
            && port != null
        ) {
            return SpeedtestManager.socketConnectTime(config.server.orEmpty(), port, TCP_TIMEOUT_MS)
        }
        return fallbackRealPing(guid)
    }

    private suspend fun fallbackRealPing(guid: String): Long =
        fallbackPermits.withPermit { startRealPing(guid) }

    private fun startIcmp(guid: String): Long {
        val config = MmkvManager.decodeServerConfig(guid) ?: return -1L
        val host = if (config.configType == EConfigType.CUSTOM) {
            MmkvManager.decodeServerRaw(guid)?.let(OutboundEndpointParser::endpoint)?.host
        } else {
            config.server?.takeUnless { config.configType.isComplexType() }
        }
        return if (host.isNullOrBlank()) -1L else SpeedtestManager.icmpTime(host)
    }

    private companion object {
        const val TCP_TIMEOUT_MS = 1500
        const val REAL_PING_TIMEOUT_MS = 15_000L
    }
}
