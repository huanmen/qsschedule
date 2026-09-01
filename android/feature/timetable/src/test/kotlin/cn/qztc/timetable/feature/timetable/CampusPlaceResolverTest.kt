package cn.qztc.timetable.feature.timetable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusPlaceResolverTest {

    @Test
    fun `normalizes qnu building shorthand and room`() {
        assertEquals("朝阳楼", CampusPlaceResolver.normalize("朝阳"))
        assertEquals("荣茂楼", CampusPlaceResolver.normalize("荣茂"))
        assertEquals("朝阳楼4楼404室", CampusPlaceResolver.normalize("朝阳404"))
    }

    @Test
    fun `map search is anchored to the campus building`() {
        assertEquals("朝阳楼", CampusPlaceResolver.buildingName("朝阳404"))
        assertEquals("泉州师范学院 朝阳楼", CampusPlaceResolver.searchQuery("朝阳404"))
    }

    @Test
    fun `offline campus graph resolves buildings and returns a route`() {
        val from = CampusRouteGraph.resolve("校门")!!
        val to = CampusRouteGraph.resolve("朝阳404")!!
        val route = CampusRouteGraph.route(from, to)
        assertEquals("朝阳楼", to.name)
        assertEquals(from.id, route?.points?.first()?.id)
        assertEquals(to.id, route?.points?.last()?.id)
        assertTrue(route!!.distanceMeters > 0)
    }
}
