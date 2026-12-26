package io.github.huanmen.timetable.core.campus

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 用户接下来能做的事。各页面用自己的方式打开对应界面。 */
enum class ProblemAction(val label: String) {
    GET_PLUGIN("安装插件"),
    CHECK_ACCOUNT("检查账号"),
    RETRY("重试"),
}

/** 全 App 对同一个问题用同一套说法。 */
data class ProblemText(val title: String, val detail: String, val action: ProblemAction)

fun CampusProblem.text(zone: ZoneId = ZoneId.systemDefault()): ProblemText = when (this) {
    CampusProblem.PluginMissing -> ProblemText(
        "不在校园网", "连接校园 WiFi，或安装校园网插件", ProblemAction.GET_PLUGIN)
    CampusProblem.CredentialsMissing -> ProblemText(
        "未填写校园网账号", "与 EasyConnect 账号相同", ProblemAction.CHECK_ACCOUNT)
    CampusProblem.WrongPassword -> ProblemText(
        "账号或密码不对", "自动登录已停止，修改后恢复", ProblemAction.CHECK_ACCOUNT)
    CampusProblem.CaptchaRequired -> ProblemText(
        "需要图形验证码", "先在 EasyConnect 登录一次，再回来重试", ProblemAction.RETRY)
    CampusProblem.SmsNotProvided -> ProblemText(
        "未收到短信验证码", "重试会重新发送", ProblemAction.RETRY)
    is CampusProblem.TooFrequent -> ProblemText(
        "登录太频繁", "${CLOCK.format(Instant.ofEpochMilli(retryAtMillis).atZone(zone))} 后恢复自动登录", ProblemAction.RETRY)
    CampusProblem.TakenOver -> ProblemText(
        "账号已在别处连接", "重试会断开另一处", ProblemAction.RETRY)
    CampusProblem.Disconnected -> ProblemText(
        "校园网已断开", "由你手动断开", ProblemAction.RETRY)
    CampusProblem.Offline -> ProblemText(
        "连不上学校", "检查网络后重试", ProblemAction.RETRY)
    is CampusProblem.GatewayProblem -> ProblemText(
        "学校网关没有放行", detail, ProblemAction.RETRY)
}

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
