package cn.qztc.timetable.integration.qnu.android

import java.net.URI

object QnuEndpointPolicy {

    private const val ACADEMIC_HOST = "jw.qztc.edu.cn"
    private const val IDENTITY_HOST = "id.qztc.edu.cn"
    private const val TIMETABLE_PATH = "/academic/manager/coursearrange/showTimetable.do"

    fun isTrustedAcademicUrl(url: String): Boolean = parse(url)?.let { uri ->
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(ACADEMIC_HOST, ignoreCase = true)
    } ?: false

    fun isTimetableUrl(url: String): Boolean = parse(url)?.let { uri ->
        isTrustedAcademicUrl(url) && uri.path == TIMETABLE_PATH
    } ?: false

    fun isAuthenticationUrl(url: String): Boolean = parse(url)?.let { uri ->
        if (!uri.scheme.equals("https", ignoreCase = true)) return@let false
        val path = uri.path.orEmpty().lowercase()
        uri.host.equals(IDENTITY_HOST, ignoreCase = true) ||
            (uri.host.equals(ACADEMIC_HOST, ignoreCase = true) &&
                (path.contains("/login/") || path.endsWith("login.jsp") || path.endsWith("login.do")))
    } ?: false

    fun resolve(currentUrl: String, location: String): String? = runCatching {
        URI(currentUrl).resolve(location).toString()
    }.getOrNull()

    private fun parse(url: String): URI? = runCatching { URI(url) }.getOrNull()
}
