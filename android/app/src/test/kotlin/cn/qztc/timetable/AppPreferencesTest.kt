package cn.qztc.timetable

import cn.qztc.timetable.core.domain.model.HomePreference
import cn.qztc.timetable.core.domain.model.HomeView
import org.junit.Assert.assertEquals
import org.junit.Test

class AppPreferencesTest {
    @Test
    fun `today preference starts on today`() {
        assertEquals(
            TopDestination.Today,
            AppPreferences(homePreference = HomePreference.TODAY).startDestination(),
        )
    }

    @Test
    fun `week preference starts on week timetable`() {
        assertEquals(
            TopDestination.Week,
            AppPreferences(homePreference = HomePreference.WEEK).startDestination(),
        )
    }

    @Test
    fun `last preference restores the last timetable destination`() {
        assertEquals(
            TopDestination.Week,
            AppPreferences(
                homePreference = HomePreference.LAST,
                lastDestination = HomeView.WEEK,
            ).startDestination(),
        )
    }

    @Test
    fun `last preference never starts on mine`() {
        assertEquals(
            TopDestination.Today,
            AppPreferences(
                homePreference = HomePreference.LAST,
                lastDestination = HomeView.MINE,
            ).startDestination(),
        )
    }
}
