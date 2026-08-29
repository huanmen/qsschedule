package cn.qztc.timetable.integration.qnu.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QnuEndpointPolicyTest {

    @Test
    fun `only exact HTTPS academic host is trusted`() {
        assertTrue(QnuEndpointPolicy.isTrustedAcademicUrl("https://jw.qztc.edu.cn/academic/index_frame.jsp"))
        assertFalse(QnuEndpointPolicy.isTrustedAcademicUrl("http://jw.qztc.edu.cn/academic/index_frame.jsp"))
        assertFalse(QnuEndpointPolicy.isTrustedAcademicUrl("https://jw.qztc.edu.cn.example.com/academic/index_frame.jsp"))
    }

    @Test
    fun `personal timetable path is recognized without fixed query parameters`() {
        assertTrue(
            QnuEndpointPolicy.isTimetableUrl(
                "https://jw.qztc.edu.cn/academic/manager/coursearrange/showTimetable.do?id=synthetic&yearid=1",
            ),
        )
        assertFalse(QnuEndpointPolicy.isTimetableUrl("https://jw.qztc.edu.cn/academic/index_frame.jsp"))
    }

    @Test
    fun `identity and academic login pages require authentication`() {
        assertTrue(QnuEndpointPolicy.isAuthenticationUrl("https://id.qztc.edu.cn/portal/login.html"))
        assertTrue(QnuEndpointPolicy.isAuthenticationUrl("https://jw.qztc.edu.cn/academic/login/qztc/login.jsp"))
        assertFalse(QnuEndpointPolicy.isAuthenticationUrl("https://jw.qztc.edu.cn/academic/index_frame.jsp"))
    }
}
