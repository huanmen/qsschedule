package io.github.huanmen.timetable.campus

import androidx.compose.runtime.Composable
import io.github.huanmen.timetable.core.campus.AccessMode
import io.github.huanmen.timetable.core.campus.CampusLease
import io.github.huanmen.timetable.core.campus.CampusProblem
import io.github.huanmen.timetable.core.campus.CampusUnavailableException
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusNetworkTest {
    @Test fun `询问网络状态时即使需要校园网也不会申请连接`() = runBlocking {
        for ((ready, expected) in listOf(true to "自动连接", false to "开启")) {
            val network = CampusNetwork({ DefaultNetwork.OUTSIDE }, { error("不应探测") }, { Campus(ready) { error("不应发起登录") } })
            assertTrue(network.status().contains(expected))
        }
    }

    private class Campus(private val ready: Boolean = true, private val open: (AccessMode) -> CampusLease) : BuiltInCampus {
        override suspend fun ready() = ready
        override suspend fun acquire(mode: AccessMode) = open(mode)
        override val summary = emptyFlow<String>()
        @Composable override fun Settings(onBack: () -> Unit) = Unit
        @Composable override fun Overlay() = Unit
    }

    private fun call(status: Int?): Call {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            if (status == null) throw IOException("模拟不可达")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(status).message("test").body("".toResponseBody()).build()
        }.build()
        return client.newCall(Request.Builder().url("https://example.invalid/").build())
    }

    private suspend fun failure(network: CampusNetwork, mode: AccessMode = AccessMode.INTERACTIVE): CampusProblem = try {
        network.acquire(mode).close()
        error("申请应当失败")
    } catch (failure: CampusUnavailableException) {
        failure.problem
    }

    @Test fun `教务可达或跳转登录时直接返回普通租约且不用自带的校园网`() = runBlocking {
        for (status in listOf(200, 302, 401)) {
            val network = CampusNetwork({ DefaultNetwork.PROBE }, { call(status) }, { error("不应用到") })
            network.acquire(AccessMode.BACKGROUND).use {
                it.prepareWeb()
                assertTrue(it.http.followRedirects)
                assertFalse(it.interrupted.isCompleted)
            }
        }
    }

    @Test fun `无网络直接报离线而蜂窝网络跳过探测`() = runBlocking {
        val offline = CampusNetwork({ DefaultNetwork.OFFLINE }, { error("不应探测") }, { error("不应用到") })
        assertEquals(CampusProblem.Offline, failure(offline))
        val cellular = CampusNetwork({ DefaultNetwork.OUTSIDE }, { error("不应探测") }, { null })
        assertEquals(CampusProblem.OffCampus, failure(cellular))
        assertFalse(cellular.status().contains("开启"))
    }

    @Test fun `探测失败时没有自带校园网就报不在校园网而有则原样传入访问方式`() = runBlocking {
        assertEquals(CampusProblem.OffCampus, failure(CampusNetwork({ DefaultNetwork.PROBE }, { call(null) }, { null })))
        val modes = mutableListOf<AccessMode>()
        val network = CampusNetwork({ DefaultNetwork.PROBE }, { call(null) }, {
            Campus { modes += it; throw CampusUnavailableException(CampusProblem.WrongPassword) }
        })
        for (mode in AccessMode.entries) assertEquals(CampusProblem.WrongPassword, failure(network, mode))
        assertEquals(AccessMode.entries.toList(), modes)
    }

    @Test fun `取消申请会取消进行中的探测且不再用自带的校园网`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val pending = object : Call by call(null) {
            override fun enqueue(responseCallback: Callback) { started.complete(Unit) }
        }
        val network = CampusNetwork({ DefaultNetwork.PROBE }, { pending }, { error("不应用到") })
        val task = launch { network.acquire(AccessMode.INTERACTIVE) }
        started.await()
        task.cancelAndJoin()
        assertTrue(pending.isCanceled())
    }
}
