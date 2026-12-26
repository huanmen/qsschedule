package io.github.huanmen.timetable.feature.settings

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.huanmen.timetable.core.domain.model.Semester
import io.github.huanmen.timetable.core.domain.model.Term
import io.github.huanmen.timetable.core.ui.glass.GlassSettings
import io.github.huanmen.timetable.core.ui.glass.LocalBackdropColor
import io.github.huanmen.timetable.core.ui.theme.TimetableTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Synthetic-data renders of 我的 for visual review; run with -Pgallery=true. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w392dp-h860dp-xxhdpi")
class MineGalleryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun render(name: String, dark: Boolean, photo: List<Color>, content: @Composable () -> Unit) {
        assumeTrue(System.getProperty("timetable.gallery") == "true")
        rule.setContent {
            TimetableTheme(darkTheme = dark, glassSettings = GlassSettings(apiLevel = 32)) {
                CompositionLocalProvider(LocalBackdropColor provides photo[1]) {
                    Box(Modifier.fillMaxSize()) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(Brush.verticalGradient(photo))
                            drawCircle(photo[2], size.minDimension * .5f, Offset(size.width * .85f, size.height * .25f))
                            drawCircle(photo[0], size.minDimension * .4f, Offset(size.width * .1f, size.height * .7f))
                        }
                        content()
                    }
                }
            }
        }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val out = File("build/gallery").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val semester = Semester("demo", "2026-2027 第一学期", 2026, Term.AUTUMN, LocalDate.now().minusWeeks(7), 18)
    private val imported = MineUiState(activeSemester = semester, activeSemesterId = "demo", teachingWeeks = 17,
        semesters = listOf(MineSemesterOption("demo", "2026-2027 第一学期")))

    @Composable private fun Mine(state: MineUiState) = MineScreen(state, onHomePreferenceChange = {}, onWeekendDisplayModeChange = {},
        onPersonalizationClick = {}, onStudyClick = {}, onCheckChangesClick = {}, onHomeworkClick = {}, onSchoolChecksClick = {}, onReminderSettingsClick = {}, onEduImportClick = {},
        onCampusMapClick = {}, onStartDateClick = {}, onSemesterSelect = {}, onDataClick = {}, onPrivacyAboutClick = {})

    @Test fun mineLight() = render("mine-light", false, listOf(Color(0xFFBFE3F2), Color(0xFFE9F3EE), Color(0xFFF6D9A8))) { Mine(imported) }
    @Test fun mineDarkPhoto() = render("mine-light-darkphoto", false, listOf(Color(0xFF15202E), Color(0xFF2B3C4A), Color(0xFF7A4A2A))) { Mine(imported) }
    @Test fun mineDark() = render("mine-dark", true, listOf(Color(0xFF0B1320), Color(0xFF14202C), Color(0xFF2B4A5A))) { Mine(imported) }
    @Config(qualifiers = "w392dp-h2600dp-xxhdpi")
    @Test fun personalization() = render("personal-light", false, listOf(Color(0xFF15202E), Color(0xFF2B3C4A), Color(0xFF7A4A2A))) {
        PersonalizationScreen(
            themeMode = io.github.huanmen.timetable.core.ui.theme.TimetableThemeMode.SYSTEM, onThemeModeChange = {},
            glassQuality = io.github.huanmen.timetable.core.ui.glass.GlassQuality.FULL_LENS, onGlassQualityChange = {},
            functionalAlpha = .45f, functionalBlur = 13f, contentAlpha = .5f, contentBlur = 14f,
            widgetBackgroundAlpha = .96f, glassWidgetBackgroundAlpha = .85f, onWidgetBackgroundAlphaChange = { _, _ -> },
            onFunctionalAlphaChange = {}, onFunctionalBlurChange = {}, onContentAlphaChange = {}, onContentBlurChange = {},
            onResetFunctionalGlassParameters = {}, onResetContentGlassParameters = {},
            backgroundSource = io.github.huanmen.timetable.core.ui.background.BackgroundSource.SCENE,
            backgroundMotion = io.github.huanmen.timetable.core.ui.background.BackgroundMotion.DYNAMIC,
            backgroundCarouselEnabled = false, backgroundCarouselIntervalSeconds = 60,
            personalizationScrollState = androidx.compose.foundation.rememberScrollState(),
            importedBackgrounds = emptyList(), selectedBackgroundPath = null,
            onBackgroundSourceChange = {}, onBackgroundMotionChange = {}, onBackgroundCarouselEnabledChange = {},
            onBackgroundCarouselIntervalSecondsChange = {}, onBackgroundImageSelect = {}, onBackgroundImageDelete = {},
            onChooseBackgroundImage = {}, onBack = {},
        )
    }
    @Test fun mineEmpty() = render("mine-empty", false, listOf(Color(0xFFBFE3F2), Color(0xFFE9F3EE), Color(0xFFF6D9A8))) { Mine(MineUiState()) }
}
