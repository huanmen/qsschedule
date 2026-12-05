package cn.qztc.timetable.vpn

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cn.qztc.timetable.adskip.AdSkipCard
import cn.qztc.timetable.adskip.AdSkipPage
import cn.qztc.timetable.adskip.AdSkipRuntime
import cn.qztc.timetable.core.ui.theme.*
import kotlinx.coroutines.delay

/** 校园 VPN 助手核心逻辑：只拉起 EasyConnect 并驱动其自动登录，不读写凭据之外的数据。 */
object CampusVpn {
    const val EC_PACKAGE = "com.sangfor.vpn.client.phone"
    val EC_AUTOLOGIN = ComponentName(EC_PACKAGE, "$EC_PACKAGE.AutologinActivity")

    fun ecInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(EC_PACKAGE, 0)
    }.isSuccess

    /** 是否存在任一活动 VPN（含 Clash 等第三方；系统层无法区分是否为学校隧道，如实展示）。 */
    @Suppress("DEPRECATION")
    fun vpnActive(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.allNetworks.any {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    }

    /** 拉起 EasyConnect 自动登录页；失败返回 false。 */
    fun launchAutoLogin(context: Context): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = EC_AUTOLOGIN
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        true
    }.getOrDefault(false)
}

@Composable
fun CampusVpnScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalQztcColors.current
    val store = remember(context) { CampusVpnStore(context) }
    val runtimeState by CampusVpnRuntime.state.collectAsState()
    val runtimeMessage by CampusVpnRuntime.message.collectAsState()
    val serviceConnected by AdSkipRuntime.connected.collectAsState()

    var vpnActive by remember { mutableStateOf(false) }
    var ecMissing by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var savedOnce by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var smsInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        ecMissing = !CampusVpn.ecInstalled(context)
        val cred = store.loadCredentials()
        if (cred != null) {
            user = cred.user
            savedOnce = true
        }
        while (true) {
            vpnActive = CampusVpn.vpnActive(context)
            delay(3000)
        }
    }

    // 会话结束时清空内存中的密码
    LaunchedEffect(runtimeState) {
        if (runtimeState == CampusVpnRuntime.State.IDLE || runtimeState == CampusVpnRuntime.State.FAILED) {
            if (runtimeState == CampusVpnRuntime.State.IDLE) CampusVpnRuntime.password = ""
        }
    }

    val busy = runtimeState == CampusVpnRuntime.State.RUNNING || runtimeState == CampusVpnRuntime.State.NEED_SMS
    val statusLine = when (runtimeState) {
        CampusVpnRuntime.State.IDLE -> if (vpnActive) "当前有 VPN 活动（含 Clash 等所有 VPN）" else "当前没有 VPN 活动"
        CampusVpnRuntime.State.RUNNING -> runtimeMessage.ifBlank { "正在自动登录…" }
        CampusVpnRuntime.State.NEED_SMS -> runtimeMessage.ifBlank { "需要短信验证码" }
        CampusVpnRuntime.State.SUCCESS -> runtimeMessage.ifBlank { "校园 VPN 已连接" }
        CampusVpnRuntime.State.FAILED -> runtimeMessage.ifBlank { "自动登录失败" }
    }

    AdSkipPage("校园 VPN 助手", onBack) {
        AdSkipCard {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("VPN 状态", style = QztcTypography.courseTitle, color = colors.ink)
                Text(statusLine, style = QztcTypography.meta, color = colors.mut)
                if (!serviceConnected) {
                    Text(
                        "自动登录依赖本应用的无障碍服务（与广告辅助共用），当前未开启。",
                        style = QztcTypography.meta, color = colors.mut,
                    )
                    Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                        Text("去开启无障碍服务")
                    }
                } else {
                    Button(
                        enabled = !busy && !ecMissing && user.isNotBlank() && password.isNotBlank(),
                        onClick = {
                            val cred = store.loadCredentials()
                            if (cred == null) {
                                runCatching { store.saveCredentials(user, password) }
                                    .onFailure { saveError = it.message }
                            }
                            if (saveError == null) {
                                CampusVpnRuntime.begin(user.trim(), password)
                                if (!CampusVpn.launchAutoLogin(context)) ecMissing = true
                            }
                        },
                    ) {
                        Text(if (busy) "自动登录中…" else "连接校园 VPN")
                    }
                    saveError?.let { Text(it, style = QztcTypography.meta, color = colors.mut) }
                    if (busy) {
                        TextButton(onClick = {
                            CampusVpnRuntime.cancel()
                            CampusVpnAutomation.stop()
                        }) { Text("取消自动登录") }
                    }
                }
                if (ecMissing) {
                    Text(
                        "未检测到 EasyConnect（深信服）客户端，请先安装并完成一次登录。",
                        style = QztcTypography.meta, color = colors.mut,
                    )
                }
            }
        }
        AdSkipCard {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("EasyConnect 账号", style = QztcTypography.courseTitle, color = colors.ink)
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it; savedOnce = false },
                    label = { Text("账号（学号）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; savedOnce = false },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        enabled = user.isNotBlank() && password.isNotBlank() && !busy,
                        onClick = {
                            runCatching { store.saveCredentials(user, password) }
                                .onSuccess {
                                    saveError = null
                                    savedOnce = true
                                }
                                .onFailure { saveError = it.message }
                        },
                    ) { Text("保存凭据") }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (savedOnce) "已加密保存在本机" else "尚未保存",
                        style = QztcTypography.meta, color = colors.mut,
                    )
                }
                saveError?.let { Text(it, style = QztcTypography.meta, color = colors.mut) }
                Text(
                    "凭据使用 Android Keystore 加密后仅保存在本机，不上传、不写入日志或导出文件。",
                    style = QztcTypography.meta, color = colors.mut,
                )
            }
        }
        AdSkipCard {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("使用说明", style = QztcTypography.courseTitle, color = colors.ink)
                Text(
                    "· 点“连接校园 VPN”后会短暂打开 EasyConnect 并自动填写账号密码、提交登录，全程无需手动操作；",
                    style = QztcTypography.meta, color = colors.mut,
                )
                Text(
                    "· 若学校要求短信验证码，会在这里弹出输入框，填写后自动提交；",
                    style = QztcTypography.meta, color = colors.mut,
                )
                Text(
                    "· 手机同时只允许一个 VPN：连接前请先断开 Clash 等其他 VPN，否则 EasyConnect 会报连接失败；",
                    style = QztcTypography.meta, color = colors.mut,
                )
                Text(
                    "· “VPN 状态”反映系统层任一 VPN，不区分具体应用；连接是否成功以 EasyConnect 界面为准。",
                    style = QztcTypography.meta, color = colors.mut,
                )
            }
        }
    }

    // 短信验证码弹窗
    if (runtimeState == CampusVpnRuntime.State.NEED_SMS) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("需要短信验证码") },
            text = {
                Column {
                    Text("EasyConnect 已发送验证码到你的手机，填写后自动提交。", style = QztcTypography.meta)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = smsInput,
                        onValueChange = { smsInput = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("短信验证码") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = smsInput.length >= 4,
                    onClick = {
                        CampusVpnRuntime.submitSmsCode(smsInput)
                        smsInput = ""
                    },
                ) { Text("提交") }
            },
            dismissButton = {
                TextButton(onClick = {
                    CampusVpnRuntime.cancel()
                    CampusVpnAutomation.stop()
                }) { Text("取消登录") }
            },
        )
    }
}
