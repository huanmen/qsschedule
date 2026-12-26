package io.github.huanmen.timetable.campus

import android.app.Application
import android.webkit.HttpAuthHandler
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.huanmen.timetable.core.campus.AccessMode
import io.github.huanmen.timetable.core.campus.CampusAccess
import io.github.huanmen.timetable.core.campus.CampusLease
import io.github.huanmen.timetable.core.campus.CampusProblem
import io.github.huanmen.timetable.core.campus.CampusUnavailableException
import io.github.huanmen.timetable.core.ui.glass.GlassQuality
import io.github.huanmen.timetable.core.ui.glass.GlassSettings
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import kotlinx.coroutines.CompletableDeferred
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CampusGateTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val events = mutableListOf<String>()

    private inner class FakeLease : CampusLease {
        override val http = OkHttpClient()
        override suspend fun prepareWeb() { events += "web" }
        override fun answerProxyAuth(handler: HttpAuthHandler, host: String, realm: String) = false
        override val interrupted = CompletableDeferred<CampusProblem>()
        override fun close() { events += "close" }
    }

    private inner class FakeAccess : CampusAccess {
        var next = CompletableDeferred<CampusLease>()
        override suspend fun acquire(mode: AccessMode): CampusLease { events += "acquire $mode"; return next.await() }
        fun ready() = FakeLease().also { next.complete(it) }
        fun fail(problem: CampusProblem) { next.completeExceptionally(CampusUnavailableException(problem)) }
    }

    private val access = FakeAccess()
    private var open by mutableStateOf(true)

    private fun show() = rule.setContent {
        TimetableTheme(glassSettings = GlassSettings(quality = GlassQuality.BLUR_TINT)) {
            CompositionLocalProvider(LocalCampusHost provides CampusHost(access, { events += "market" }, { events += "account" })) {
                if (open) CampusGate(onGiveUp = { events += "give up"; open = false }) { Text("学校页面") }
            }
        }
    }

    @Test fun holdsTheConnectionExactlyAsLongAsTheContentIsShown() {
        show()
        rule.onNodeWithText("学校页面").assertDoesNotExist()
        access.ready()
        rule.onNodeWithText("学校页面").assertIsDisplayed()
        assertEquals(listOf("acquire INTERACTIVE", "web"), events)
        open = false
        rule.waitForIdle()
        assertEquals(listOf("acquire INTERACTIVE", "web", "close"), events)
    }

    @Test fun anInterruptionReplacesTheContentAndOnlyReconnectsWhenAsked() {
        show()
        val lease = access.ready()
        rule.waitForIdle()
        lease.interrupted.complete(CampusProblem.TakenOver)
        rule.onNodeWithText("账号已在别处连接").assertIsDisplayed()
        rule.onNodeWithText("学校页面").assertDoesNotExist()
        assertEquals(listOf("acquire INTERACTIVE", "web", "close"), events)
        access.next = CompletableDeferred()
        rule.onNodeWithText("重试").performClick()
        access.ready()
        rule.onNodeWithText("学校页面").assertIsDisplayed()
        assertEquals(2, events.count { it.startsWith("acquire") })
    }

    @Test fun withoutThePluginItOffersTheMarketAndStopsWaiting() {
        show()
        access.fail(CampusProblem.PluginMissing)
        rule.onNodeWithText("安装插件").performClick()
        rule.waitForIdle()
        assertEquals(listOf("acquire INTERACTIVE", "give up", "market"), events)
    }

    @Test fun checkingAgainAfterJoiningCampusWifiNeedsNoPlugin() {
        show()
        access.fail(CampusProblem.PluginMissing)
        rule.onNodeWithText("重新检查").also { access.next = CompletableDeferred() }.performClick()
        access.ready()
        rule.onNodeWithText("学校页面").assertIsDisplayed()
    }

    @Test fun aWrongPasswordLeadsToTheAccount() {
        show()
        access.fail(CampusProblem.WrongPassword)
        rule.onNodeWithText("检查账号").performClick()
        rule.waitForIdle()
        assertEquals(listOf("acquire INTERACTIVE", "give up", "account"), events)
    }

    @Test fun givingUpWhileConnectingCancelsTheRequest() {
        show()
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithText("取消").performClick()
        rule.waitForIdle()
        access.ready()
        rule.waitForIdle()
        assertEquals(listOf("acquire INTERACTIVE", "give up"), events)
    }
}
