package cn.qztc.timetable.vpn

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import cn.qztc.timetable.adskip.AdSkipAccessibilityService

/**
 * 校园 VPN 自动登录引擎：会话激活期间周期扫描 EasyConnect 窗口，
 * 按登录表单 → 短信验证 → 失败弹窗 → 门户成功 的顺序自动处理。
 * 只操作 EasyConnect 自身控件，不读取其页面内容用于其他用途。
 */
object CampusVpnAutomation {
    private const val EC = CampusVpn.EC_PACKAGE
    private const val POLL_MS = 1200L
    private const val ACTION_COOLDOWN_MS = 3000L
    private const val TIMEOUT_MS = 240_000L

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var serviceRef: java.lang.ref.WeakReference<AdSkipAccessibilityService>? = null
    private val lastAction = mutableMapOf<String, Long>()

    /** 会话启动时调用：绑定服务实例、把 EasyConnect 加入无障碍包过滤、启动轮询。 */
    fun start(service: AdSkipAccessibilityService) {
        serviceRef = java.lang.ref.WeakReference(service)
        if (thread == null) {
            thread = HandlerThread("campus-vpn-auto").apply { start() }
            handler = Handler(thread!!.looper)
        }
        runCatching { service.refreshPackageFilter() }
        handler?.removeCallbacks(pollTask)
        handler?.post(pollTask)
    }

    fun stop() {
        handler?.removeCallbacks(pollTask)
        serviceRef?.get()?.runCatching { refreshPackageFilter() }
    }

    private val pollTask: Runnable = Runnable {
        val st = CampusVpnRuntime.state.value
        if (st == CampusVpnRuntime.State.IDLE || st == CampusVpnRuntime.State.SUCCESS) return@Runnable
        val service = serviceRef?.get()
        if (service == null) {
            handler?.postDelayed(pollTask, POLL_MS)
            return@Runnable
        }
        // 累计运行时长（NEED_SMS 不计入超时）
        val now = SystemClock.elapsedRealtime()
        if (CampusVpnRuntime.lastTickAt != 0L && st == CampusVpnRuntime.State.RUNNING) {
            CampusVpnRuntime.runningMs += now - CampusVpnRuntime.lastTickAt
        }
        CampusVpnRuntime.lastTickAt = now
        if (CampusVpnRuntime.runningMs > TIMEOUT_MS) {
            fail("自动登录超时，请打开 EasyConnect 手动处理")
            return@Runnable
        }
        runCatching { handle(service) }.onFailure { android.util.Log.w("CampusVpn", "automation tick", it) }
        handler?.postDelayed(pollTask, POLL_MS)
    }

    private fun fail(msg: String) {
        CampusVpnRuntime.setState(CampusVpnRuntime.State.FAILED, msg)
        stop()
    }

    internal fun handle(service: AccessibilityService) {
        val st = CampusVpnRuntime.state.value
        if (st != CampusVpnRuntime.State.RUNNING && st != CampusVpnRuntime.State.NEED_SMS) return
        if (service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true) return
        val root = service.rootInActiveWindow ?: return
        if (root.packageName?.toString() != EC) return

        fun byId(id: String): AccessibilityNodeInfo? =
            root.findAccessibilityNodeInfosByViewId("$EC:id/$id").firstOrNull()

        // 1. 短信验证弹窗
        val smsField = byId("smsauth_edtSms")
        if (smsField != null) {
            val code = CampusVpnRuntime.smsCode
            if (st != CampusVpnRuntime.State.NEED_SMS) {
                CampusVpnRuntime.setState(CampusVpnRuntime.State.NEED_SMS, "EasyConnect 要求短信验证码")
            }
            if (code != null && code.length >= 4) {
                setText(smsField, code)
                byId("button1")?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                CampusVpnRuntime.smsCode = null
                CampusVpnRuntime.setState(CampusVpnRuntime.State.RUNNING, "验证码已提交")
            }
            return
        }

        // 2. 连接失败弹窗
        val title = byId("alertTitle")?.text?.toString().orEmpty()
        if (title.contains("连接失败")) {
            byId("button2")?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            fail("EasyConnect 报告连接失败：请确认已断开 Clash 等其他 VPN、学校 VPN 服务可用")
            return
        }

        // 3. 门户页 = 已登录成功
        if (byId("rcNameTextView") != null || byId("btn_favorite") != null) {
            CampusVpnRuntime.setState(CampusVpnRuntime.State.SUCCESS, "EasyConnect 已登录，校园 VPN 已连接")
            // 成功即把 EasyConnect 收回后台，用户无感
            runCatching { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
            stop()
            return
        }

        // 4. 登录表单
        val login = byId("auth_btnLogin")
        if (login != null) {
            val userField = byId("passauth_edtUserName")
            val passField = byId("passauth_edtPassword")
            var changed = false
            if (userField != null && userField.text?.toString().isNullOrEmpty() && CampusVpnRuntime.user.isNotEmpty()) {
                setText(userField, CampusVpnRuntime.user)
                changed = true
            }
            if (passField != null && passField.text?.toString().isNullOrEmpty() && CampusVpnRuntime.password.isNotEmpty()) {
                setText(passField, CampusVpnRuntime.password)
                changed = true
            }
            listOf("auth_chkSavePassword", "auth_chkAutoLogin").forEach { id ->
                byId(id)?.let { box ->
                    if (!box.isChecked) {
                        box.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        changed = true
                    }
                }
            }
            if (changed) return // 等下一轮确认回填结果再提交
            val u = userField?.text?.toString().orEmpty()
            val p = passField?.text?.toString().orEmpty()
            if (u.isNotBlank() && p.isNotBlank()) {
                if (throttle("login")) {
                    login.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    CampusVpnRuntime.setState(CampusVpnRuntime.State.RUNNING, "已提交登录")
                }
            } else if (CampusVpnRuntime.user.isEmpty()) {
                fail("未配置账号密码，请先在本插件中填写并保存")
            }
            return
        }

        // 5. 连接页（地址 + 连接按钮）
        byId("connect_btnConnect")?.let { connect ->
            if (throttle("connect")) {
                connect.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                CampusVpnRuntime.setState(CampusVpnRuntime.State.RUNNING, "已点击连接")
            }
        }
    }

    private fun throttle(key: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastAction[key] ?: 0L
        if (now - last < ACTION_COOLDOWN_MS) return false
        lastAction[key] = now
        return true
    }

    private fun setText(node: AccessibilityNodeInfo, value: String) {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
}
