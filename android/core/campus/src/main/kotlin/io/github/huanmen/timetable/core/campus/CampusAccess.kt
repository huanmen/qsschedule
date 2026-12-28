package io.github.huanmen.timetable.core.campus

import android.webkit.HttpAuthHandler
import kotlinx.coroutines.Deferred
import okhttp3.OkHttpClient

/**
 * App 本体访问学校内网的唯一入口。
 *
 * 课表、成绩、作业等功能只依赖这里，不知道网络来自校园 WiFi 还是 App 自带的校园网。
 * 用法：`access.acquire(mode).use { lease -> … }`，用完必须 close，最后一个使用者离开后连接立即断开。
 */
interface CampusAccess {
    /** 取得一次校内网络使用权，需要时会登录和连接。失败抛 [CampusUnavailableException]。 */
    suspend fun acquire(mode: AccessMode): CampusLease
}

enum class AccessMode {
    /** 用户正看着屏幕，可以请他输入验证码。用户的主动操作不受自动登录频率限制。 */
    INTERACTIVE,
    /** 定时检查或插件发起，受自动登录频率限制。 */
    BACKGROUND,
}

interface CampusLease : AutoCloseable {
    /** 访问校内网站时自动走校园网，其他网站走原网络。 */
    val http: OkHttpClient

    /** 让网页组件也走校园网。加载页面之前调用；在校园 WiFi 下什么也不做。 */
    suspend fun prepareWeb()

    /** 在 WebViewClient.onReceivedHttpAuthRequest 中调用；返回 false 表示不是校园网的询问。 */
    fun answerProxyAuth(handler: HttpAuthHandler, host: String, realm: String): Boolean

    /** 连接自行中断时完成，用于及时停下正在进行的查询。 */
    val interrupted: Deferred<CampusProblem>

    override fun close()
}

/** 为什么现在用不了校内网络。界面据此决定提示什么、给什么按钮。 */
sealed interface CampusProblem {
    /** 不在校园网，这个 App 也没有自带校园网。可跳转 EasyConnect。 */
    data object OffCampus : CampusProblem
    /** 不在校园网，App 的校园网也没有填账号或没有开启。可跳转 EasyConnect。 */
    data object NotSetUp : CampusProblem
    data object WrongPassword : CampusProblem
    /** 网关要求图形验证码，App 不代填。 */
    data object CaptchaRequired : CampusProblem
    /** 等待短信验证码超时，或用户取消了输入。 */
    data object SmsNotProvided : CampusProblem
    /** 自动登录达到频率上限。[retryAtMillis] 是下次允许的时间（System.currentTimeMillis）。 */
    data class TooFrequent(val retryAtMillis: Long) : CampusProblem
    /** 账号在别处接入。不会自动抢回。 */
    data object TakenOver : CampusProblem
    /** 用户主动断开，或换了账号。 */
    data object Disconnected : CampusProblem
    /** 没有网络，或连不上学校网关。 */
    data object Offline : CampusProblem
    /** 网关拒绝或返回了无法识别的内容。[detail] 不含账号、密码和登录状态，可以显示。 */
    data class GatewayProblem(val detail: String) : CampusProblem {
        // 异常文本会进日志，网关写给用户的说明不进。
        override fun toString() = "GatewayProblem"
    }
}

class CampusUnavailableException(val problem: CampusProblem) : java.io.IOException(problem.toString())
