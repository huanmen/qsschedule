package io.github.huanmen.timetable.core.school

import java.io.IOException

/** 需要用户自己动手才能继续的情况。 */
enum class SchoolAction(val instruction: String) {
    ACCOUNT("请先在教务账号设置中保存账号和密码"),
    PASSWORD("教务账号或密码不对，请检查后重新保存"),
    CAPTCHA("学校要求验证码，请打开学校登录页完成验证"),
    CONFIRM("请打开学校登录页完成验证"),
}

/** 读取失败，[message] 直接显示给用户。 */
class SchoolFailure(
    message: String,
    val action: SchoolAction? = null,
    val retryable: Boolean = action == null,
) : IOException(message) {
    constructor(action: SchoolAction) : this(action.instruction, action)
}
