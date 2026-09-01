package cn.qztc.timetable.feature.timetable

import kotlin.math.cos
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

@Serializable
data class CampusCoordinate(val latitude: Double, val longitude: Double)

data class CampusPoint(
    val id: String,
    val name: String,
    val coordinate: CampusCoordinate,
    val aliases: Set<String> = emptySet(),
)

data class CampusRoute(val points: List<CampusPoint>, val distanceMeters: Int)

/** Small offline walking graph for the QNU Donghai campus. */
object CampusRouteGraph {
    private fun point(id: String, name: String, latitude: Double, longitude: Double, vararg aliases: String) =
        CampusPoint(id, name, CampusCoordinate(latitude, longitude), aliases.toSet())

    val points: List<CampusPoint> = listOf(
        point("main-entrance", "东海校区主入口", 24.8711932, 118.6660304, "东海校区大门", "校门", "泉州师范学院"),
        point("east-gate", "东门接驳点", 24.8708996, 118.6673956, "东门"),
        point("north-junction", "明德路北口", 24.8719233, 118.6680193, "明德路"),
        point("chaoyang", "朝阳楼", 24.8721969, 118.6687428, "朝阳", "朝阳楼", "黄朝阳教学楼"),
        point("baolong-lab", "宝龙实验楼", 24.8713997, 118.6678557, "实验楼", "宝龙实验楼", "实验楼A"),
        point("wangai-lab", "王爱约实验楼", 24.8726488, 118.6676949, "王爱约实验楼"),
        point("science", "理工学院", 24.8712473, 118.6685932, "理工学院", "慈山楼", "慈山"),
        point("central-square", "中山广场", 24.8687077, 118.6638441, "中山广场", "求是路", "行知路"),
        point("wenke", "文科楼", 24.8693083, 118.6629049, "文科楼", "文科楼A栋"),
        point("rongmao", "荣茂楼", 24.8681494, 118.6634778, "荣茂", "荣茂楼", "荣茂综合楼"),
        point("gym", "风雨操场", 24.8686042, 118.6651225, "风雨操场", "操场", "体育馆"),
        point("education", "教育科学学院", 24.8672652, 118.6636725, "教育科学学院", "教育学院"),
    )

    val connections: List<Pair<String, String>> = listOf(
        "main-entrance" to "east-gate",
        "main-entrance" to "north-junction",
        "east-gate" to "north-junction",
        "north-junction" to "chaoyang",
        "north-junction" to "baolong-lab",
        "north-junction" to "wangai-lab",
        "north-junction" to "science",
        "main-entrance" to "central-square",
        "central-square" to "wenke",
        "central-square" to "rongmao",
        "central-square" to "gym",
        "central-square" to "education",
        "wenke" to "rongmao",
        "rongmao" to "gym",
        "gym" to "education",
        "central-square" to "north-junction",
    )

    private val pointById = points.associateBy(CampusPoint::id)
    private val pointByAlias = points.flatMap { point ->
        (point.aliases + point.name).map { alias -> alias to point }
    }.toMap()

    fun point(id: String): CampusPoint = pointById.getValue(id)

    fun resolve(raw: String): CampusPoint? {
        val normalized = CampusPlaceResolver.normalize(raw)
        val building = CampusPlaceResolver.buildingName(normalized)
        return pointByAlias[normalized]
            ?: pointByAlias[building]
            ?: pointByAlias.entries.firstOrNull { normalized.contains(it.key) }?.value
    }

    fun nearest(coordinate: CampusCoordinate): CampusPoint? {
        val candidate = points.minByOrNull { distanceMeters(it.coordinate, coordinate) } ?: return null
        return candidate.takeIf { distanceMeters(it.coordinate, coordinate) <= 2_500 }
    }

    fun route(from: CampusPoint, to: CampusPoint): CampusRoute? {
        if (from.id == to.id) return CampusRoute(listOf(from), 0)
        val adjacency = mutableMapOf<String, MutableList<String>>()
        connections.forEach { (a, b) ->
            adjacency.getOrPut(a) { mutableListOf() }.add(b)
            adjacency.getOrPut(b) { mutableListOf() }.add(a)
        }
        val distance = points.associate { it.id to Double.POSITIVE_INFINITY }.toMutableMap()
        val previous = mutableMapOf<String, String?>()
        val open = points.map(CampusPoint::id).toMutableSet()
        distance[from.id] = 0.0
        while (open.isNotEmpty()) {
            val current = open.minByOrNull { distance[it] ?: Double.POSITIVE_INFINITY } ?: break
            open.remove(current)
            if (current == to.id) break
            val currentDistance = distance[current] ?: continue
            adjacency[current].orEmpty().forEach { next ->
                if (next !in open) return@forEach
                val candidate = currentDistance + distanceMeters(point(current).coordinate, point(next).coordinate)
                if (candidate < (distance[next] ?: Double.POSITIVE_INFINITY)) {
                    distance[next] = candidate
                    previous[next] = current
                }
            }
        }
        if (distance[to.id] == Double.POSITIVE_INFINITY) return null
        val ids = buildList {
            var cursor: String? = to.id
            while (cursor != null) {
                add(cursor)
                cursor = previous[cursor]
            }
        }.asReversed()
        return CampusRoute(ids.map(::point), distance[to.id]!!.toInt())
    }

    fun distanceMeters(a: CampusCoordinate, b: CampusCoordinate): Double {
        val latScale = 111_320.0
        val lonScale = latScale * cos(Math.toRadians((a.latitude + b.latitude) / 2))
        val dy = (a.latitude - b.latitude) * latScale
        val dx = (a.longitude - b.longitude) * lonScale
        return sqrt(dx * dx + dy * dy)
    }
}
