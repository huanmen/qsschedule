package io.github.huanmen.timetable.campus

import android.webkit.HttpAuthHandler
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.huanmen.timetable.core.campus.AccessMode
import io.github.huanmen.timetable.core.campus.CampusAccess
import io.github.huanmen.timetable.core.campus.CampusLease
import io.github.huanmen.timetable.core.campus.CampusProblem
import io.github.huanmen.timetable.core.campus.CampusUnavailableException
import io.github.huanmen.timetable.core.campus.ProblemAction
import io.github.huanmen.timetable.core.campus.text
import io.github.huanmen.timetable.core.ui.theme.LocalTimetableColors
import io.github.huanmen.timetable.core.ui.theme.TimetableAlertDialog
import io.github.huanmen.timetable.core.ui.theme.TimetableButton
import io.github.huanmen.timetable.core.ui.theme.TimetableButtonTone
import io.github.huanmen.timetable.core.ui.theme.TimetableTypography
import kotlinx.coroutines.delay

/** 页面使用校园网所需的一切：网络入口，以及去校园网设置页的跳转。 */
class CampusHost(val access: CampusAccess, val openSettings: () -> Unit)

val LocalCampusHost = compositionLocalOf<CampusHost> { error("外层没有提供 CampusHost") }

/** 一次校园网使用权的进展。 */
sealed interface CampusConnection {
    data object Connecting : CampusConnection
    class Ready(val lease: CampusLease) : CampusConnection
    class Failed(val problem: CampusProblem) : CampusConnection
}

/**
 * 取得校园网并一直持有，直到离开界面或 [key] 改变；[key] 改变时重新连接。
 * 连接中断后变为 [CampusConnection.Failed]，不会自己重连。
 */
@Composable
fun rememberCampusConnection(mode: AccessMode, key: Any): CampusConnection {
    val access = LocalCampusHost.current.access
    var connection by remember(key) { mutableStateOf<CampusConnection>(CampusConnection.Connecting) }
    LaunchedEffect(key) {
        connection = try {
            access.acquire(mode).use { lease ->
                lease.prepareWeb()
                connection = CampusConnection.Ready(lease)
                CampusConnection.Failed(lease.interrupted.await())
            }
        } catch (error: CampusUnavailableException) {
            CampusConnection.Failed(error.problem)
        }
    }
    return connection
}

/**
 * 需要校园网的内容放在这里面，失败时弹窗说明原因并给出下一步。
 *
 * [connecting] 是连接期间的画面。页面自己已有进度提示时传空内容，免得弹窗挡住缓存。
 * [onGiveUp] 在用户不想再等、或转去设置时调用，调用方应停止显示这个闸门。
 */
@Composable
fun CampusGate(
    onGiveUp: () -> Unit,
    connecting: @Composable () -> Unit = { ConnectingDialog(onGiveUp) },
    content: @Composable (CampusLease) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    when (val now = rememberCampusConnection(AccessMode.INTERACTIVE, attempt)) {
        CampusConnection.Connecting -> connecting()
        is CampusConnection.Ready -> content(now.lease)
        is CampusConnection.Failed -> ProblemDialog(now.problem, onGiveUp, onRetry = { attempt++ })
    }
}

@Composable
fun ConnectingDialog(onGiveUp: () -> Unit) {
    val colors = LocalTimetableColors.current
    var visible by remember { mutableStateOf(false) }
    // 在校园 WiFi 下几乎立即可用，不必闪一下弹窗。
    LaunchedEffect(Unit) { delay(300); visible = true }
    if (visible) TimetableAlertDialog(onDismissRequest = onGiveUp, containerColor = colors.solid,
        title = { Text("正在连接校园网", color = colors.ink) },
        text = { LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.accent) },
        confirmButton = {},
        dismissButton = { TimetableButton(onClick = onGiveUp, tone = TimetableButtonTone.Quiet) { Text("取消") } })
}

@Composable
private fun ProblemDialog(problem: CampusProblem, onGiveUp: () -> Unit, onRetry: () -> Unit) {
    val host = LocalCampusHost.current
    val colors = LocalTimetableColors.current
    val text = remember(problem) { problem.text() }
    TimetableAlertDialog(onDismissRequest = onGiveUp, containerColor = colors.solid,
        title = { Text(text.title, color = colors.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text.detail, color = colors.mut)
                if (problem == CampusProblem.OffCampus || problem == CampusProblem.NotSetUp) {
                    OtherWaysIn(onRetry, recheck = text.action != ProblemAction.RETRY)
                }
            }
        },
        confirmButton = {
            TimetableButton(tone = TimetableButtonTone.Primary, onClick = {
                when (text.action) {
                    ProblemAction.RETRY -> onRetry()
                    ProblemAction.SET_UP, ProblemAction.CHECK_ACCOUNT -> { onGiveUp(); host.openSettings() }
                }
            }) { Text(text.action.label) }
        },
        dismissButton = { TimetableButton(onClick = onGiveUp, tone = TimetableButtonTone.Quiet) { Text("取消") } })
}

/** 不用 App 的校园网时的老办法：连上校园 WiFi 或 EasyConnect。从别的 App 回来会自动再查一次。 */
@Composable
private fun OtherWaysIn(onRetry: () -> Unit, recheck: Boolean) {
    val context = LocalContext.current
    // 弹窗出现时页面本来就在前台，那一次 ON_RESUME 不算“回来”。
    var left by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { left = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (left) onRetry() }
    Column {
        if (EasyConnectBridge.isInstalled(context)) LinkRow("打开 EasyConnect") { EasyConnectBridge.open(context) }
        if (recheck) LinkRow("重新检查", onRetry)
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    val colors = LocalTimetableColors.current
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = TimetableTypography.body.copy(fontWeight = FontWeight(650)), color = colors.accentDeep)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = colors.accentDeep)
    }
}

/** 打开学校网页的 WebView 都用它，由它回应校园网代理的身份询问。 */
open class CampusWebViewClient(private val lease: CampusLease) : WebViewClient() {
    override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
        if (!lease.answerProxyAuth(handler, host, realm)) super.onReceivedHttpAuthRequest(view, handler, host, realm)
    }
}
