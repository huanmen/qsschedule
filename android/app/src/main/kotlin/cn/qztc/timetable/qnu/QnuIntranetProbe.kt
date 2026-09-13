package cn.qztc.timetable.qnu

import cn.qztc.timetable.integration.qnu.android.QnuEndpointPolicy
import java.net.HttpURLConnection
import java.net.URL

/** Probe the school academic host. Failure means campus VPN is not connected. */
object QnuIntranetProbe {
    fun isReachable(): Boolean = runCatching {
        val connection = URL(QnuEndpointPolicy.INITIAL_WEBVIEW_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 2_500
        connection.readTimeout = 2_500
        connection.instanceFollowRedirects = true
        connection.requestMethod = "GET"
        connection.connect()
        val code = connection.responseCode
        connection.disconnect()
        code in 200..499
    }.getOrDefault(false)
}
