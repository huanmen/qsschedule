package cn.qztc.timetable

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.graphics.Bitmap
import android.view.PixelCopy
import android.os.Handler
import android.os.Looper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import cn.qztc.timetable.core.domain.calendar.AcademicDay
import cn.qztc.timetable.core.domain.calendar.AcademicDayKind
import cn.qztc.timetable.core.domain.model.PeriodSchemeFactory
import cn.qztc.timetable.core.domain.model.Semester
import cn.qztc.timetable.core.domain.model.Term
import cn.qztc.timetable.core.ui.theme.QztcTheme
import cn.qztc.timetable.feature.settings.SemesterScheduleSettingsScreen
import cn.qztc.timetable.feature.timetable.CampusRouteScreen
import java.time.LocalDate
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OfflineMapCalendarAcceptanceTest {
    @get:Rule val compose = createAndroidComposeRule<FeatureAcceptanceActivity>()

    private fun findWebView(view: View): WebView? = when (view) {
        is WebView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findWebView(view.getChildAt(it)) }
        else -> null
    }

    private fun evaluate(script: String): String? {
        val result = AtomicReference<String?>()
        val done = CountDownLatch(1)
        compose.activity.runOnUiThread {
            val web = findWebView(compose.activity.window.decorView)
            if (web == null) done.countDown() else web.evaluateJavascript(script) { result.set(it); done.countDown() }
        }
        assertTrue("WebView callback timeout", done.await(30, TimeUnit.SECONDS))
        return result.get()
    }

    private fun screenshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("screenshots") != "true") return
        val image = AtomicReference<Bitmap>()
        val copied = AtomicReference<Int>()
        val done = CountDownLatch(1)
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            image.set(bitmap)
            PixelCopy.request(compose.activity.window, bitmap, { copied.set(it); done.countDown() }, Handler(Looper.getMainLooper()))
        }
        if (!done.await(20, TimeUnit.SECONDS) || copied.get() != PixelCopy.SUCCESS) return
        val bitmap = image.get()
        val file = File(compose.activity.getExternalFilesDir(null), name)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    @Test fun packagedMapLoadsSearchesAndRoutesWithoutNetwork() {
        compose.setContent { QztcTheme { CampusRouteScreen("俊秀图书馆", {}) } }
        compose.waitUntil(timeoutMillis = 45_000) {
            evaluate("Boolean(window.CampusApp && window.__mapEditor && document.querySelectorAll('.athletics-svg').length===2)") == "true"
        }
        assertEquals("true", evaluate("Boolean([...document.querySelectorAll('.athletics-svg')].every(i=>i.complete&&i.naturalWidth===661))"))
        compose.waitUntil(timeoutMillis = 30_000) {
            evaluate("Boolean(document.querySelectorAll('img.leaflet-tile').length && [...document.querySelectorAll('img.leaflet-tile')].every(i=>i.complete&&i.naturalWidth===256))") == "true"
        }
        assertEquals("true", evaluate("Boolean(__mapEditor.store.list().some(p=>p.name==='一操') && __mapEditor.store.list().some(p=>p.name==='二操'))"))
        evaluate("CampusApp.setDestination('俊秀图书馆'); __mapEditor.setRoutePoint('start','map-science'); true")
        compose.waitUntil(timeoutMillis = 30_000) { evaluate("Boolean(__mapEditor.route && __mapEditor.route.points.length>10)") == "true" }
        assertEquals("true", evaluate("(() => { document.querySelector('#settings-open').click(); return document.querySelector('#settings').open; })()"))
        assertEquals("true", evaluate("(() => { CampusApp.setLocation({lat:24.868021,lng:118.67256,accuracy:10}); return true; })()"))
        assertEquals("true", evaluate("(() => { document.querySelector('#settings').close(); campusMap.setView(CampusLayout.crop.center,16,{animate:false}); return true; })()"))
        screenshot("offline-map-acceptance.png")
        compose.runOnIdle {
            val web = findWebView(compose.activity.window.decorView)
            assertNotNull(web)
            assertTrue(web!!.settings.blockNetworkLoads)
            assertTrue(!web.settings.allowFileAccess && !web.settings.allowContentAccess)
        }
    }

    @Test fun officialCalendarImportAddsDatesWithoutOverwritingManualChoice() {
        val semester = Semester("acceptance", "合成测试学期", 2026, Term.AUTUMN, LocalDate.of(2026, 8, 31), 20)
        val manual = AcademicDay("academic:acceptance:2026-10-01", semester.id, LocalDate.of(2026, 10, 1), AcademicDayKind.HOLIDAY, "学校自定安排")
        val saved = AtomicReference<List<AcademicDay>>()
        compose.setContent {
            QztcTheme {
                SemesterScheduleSettingsScreen(semester, PeriodSchemeFactory.forSemester(semester.id), listOf(manual), { _, _, days -> saved.set(days) }, {})
            }
        }
        compose.onNodeWithText("填入国务院放假调休").performScrollTo().performClick()
        compose.onNodeWithContentDescription("保存").performClick()
        screenshot("calendar-import-acceptance.png")
        compose.runOnIdle {
            val days = saved.get()
            assertNotNull(days)
            assertEquals(manual, days.single { it.date == manual.date })
            assertTrue(days.any { it.date == LocalDate.of(2026, 9, 25) && it.kind == AcademicDayKind.HOLIDAY })
            assertTrue(days.any { it.date == LocalDate.of(2026, 10, 10) && it.kind == AcademicDayKind.MAKEUP })
            assertEquals(days.map { it.date }.distinct().size, days.size)
        }
    }
}
