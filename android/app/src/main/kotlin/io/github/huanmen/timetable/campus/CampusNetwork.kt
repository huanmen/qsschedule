package io.github.huanmen.timetable.campus

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.HttpAuthHandler
import io.github.huanmen.timetable.core.campus.AccessMode
import io.github.huanmen.timetable.core.campus.CampusAccess
import io.github.huanmen.timetable.core.campus.CampusLease
import io.github.huanmen.timetable.core.campus.CampusProblem
import io.github.huanmen.timetable.core.campus.CampusUnavailableException
import io.github.huanmen.timetable.plugin.CampusAccessProvider
import io.github.huanmen.timetable.plugin.PluginRegistry
import io.github.huanmen.timetable.school
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

internal enum class DefaultNetwork {
    OFFLINE, PROBE, PLUGIN,
    /** 学校系统在外网就能打开。 */
    OPEN,
}

private fun defaultNetwork(context: Context): DefaultNetwork {
    if (context.school.campusProbe == null) return DefaultNetwork.OPEN
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val network = manager.activeNetwork ?: return DefaultNetwork.OFFLINE
    val capabilities = manager.getNetworkCapabilities(network) ?: return DefaultNetwork.OFFLINE
    return if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    ) DefaultNetwork.PROBE else DefaultNetwork.PLUGIN
}

class CampusNetwork internal constructor(
    private val network: () -> DefaultNetwork,
    private val probe: () -> Call,
    private val plugin: () -> CampusAccess?,
) : CampusAccess {
    constructor(context: Context) : this(
        { defaultNetwork(context) },
        { probeClient.newCall(Request.Builder().url(checkNotNull(context.school.campusProbe)).build()) },
        { PluginRegistry.installed<CampusAccessProvider>(context).firstOrNull()?.campusAccess(context) },
    )

    private suspend fun direct(): Boolean {
        currentCoroutineContext().ensureActive()
        return when (network()) {
            DefaultNetwork.OFFLINE -> throw CampusUnavailableException(CampusProblem.Offline)
            DefaultNetwork.PROBE -> reachable()
            DefaultNetwork.PLUGIN -> false
            DefaultNetwork.OPEN -> true
        }
    }

    internal suspend fun status(): String = try {
        when {
            direct() -> "学校入口可以直连"
            plugin() != null -> "不能直连，查询时可尝试使用校园网插件"
            else -> "请连接校园 WiFi 或安装校园网插件"
        }
    } catch (_: CampusUnavailableException) {
        "当前没有网络连接"
    }

    override suspend fun acquire(mode: AccessMode): CampusLease {
        if (direct()) return DirectLease()
        currentCoroutineContext().ensureActive()
        val access = plugin() ?: throw CampusUnavailableException(CampusProblem.PluginMissing)
        return access.acquire(mode)
    }

    private suspend fun reachable() = suspendCancellableCoroutine<Boolean> { continuation ->
        val call = probe()
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resume(false)

            override fun onResponse(call: Call, response: Response) {
                // 登录跳转、未授权等也说明教务服务器可达，不能因此挤掉电脑端连接。
                continuation.resume(response.use { it.code in 200..499 })
            }
        })
    }

    private class DirectLease : CampusLease {
        override val http = directClient
        override val interrupted: Deferred<CampusProblem> = CompletableDeferred()
        override suspend fun prepareWeb() = Unit
        override fun answerProxyAuth(handler: HttpAuthHandler, host: String, realm: String) = false
        override fun close() = Unit
    }

    private companion object {
        val directClient = OkHttpClient()
        val probeClient = directClient.newBuilder()
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(2, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
    }
}
