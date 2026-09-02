package cn.qztc.timetable.feature.timetable

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.PriorityQueue

@Serializable
data class CampusMapBounds(
    val minLatitude: Double,
    val minLongitude: Double,
    val maxLatitude: Double,
    val maxLongitude: Double,
)

@Serializable
data class CampusMapFeature(
    val id: String,
    val kind: String,
    val subtype: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val placeId: String = "",
    val buildingClass: String = "",
    val source: String = "",
    val labelPoint: CampusCoordinate? = null,
    val nodeIds: List<String> = emptyList(),
    val points: List<CampusCoordinate> = emptyList(),
)

@Serializable
data class CampusMapDataset(
    val bounds: CampusMapBounds,
    val campusBoundary: List<CampusCoordinate> = emptyList(),
    val features: List<CampusMapFeature> = emptyList(),
    val attribution: String = "OpenStreetMap contributors",
) {
    val buildings: List<CampusMapFeature> get() = features.filter { it.kind == "building" }
    val roads: List<CampusMapFeature> get() = features.filter { it.kind == "road" }
    val paths: List<CampusMapFeature> get() = features.filter { it.kind == "path" }
    val namedPois: List<CampusMapFeature> get() = features.filter { it.kind == "poi" && it.name.isNotBlank() }

    companion object {
        fun empty(): CampusMapDataset = CampusMapDataset(
            bounds = CampusMapBounds(
                minLatitude = CampusRouteGraph.points.minOf { it.coordinate.latitude },
                minLongitude = CampusRouteGraph.points.minOf { it.coordinate.longitude },
                maxLatitude = CampusRouteGraph.points.maxOf { it.coordinate.latitude },
                maxLongitude = CampusRouteGraph.points.maxOf { it.coordinate.longitude },
            ),
            campusBoundary = emptyList(),
            features = emptyList(),
            attribution = "地图数据暂不可用",
        )
    }
}

object CampusMapRepository {
    private const val assetPath = "campus/campus-map.json"
    private val parserJson = Json { ignoreUnknownKeys = true }

    fun load(context: Context): CampusMapDataset = runCatching {
        context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { reader ->
            parse(reader.readText())
        }
    }.getOrElse { CampusMapDataset.empty() }

    internal fun parse(json: String): CampusMapDataset {
        return parserJson.decodeFromString<CampusMapDataset>(json.removePrefix("\uFEFF"))
    }
}

@Serializable
data class CampusPlaceRecord(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val category: String = "other",
    val isDormitory: Boolean = false,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
data class CampusPlaceDatabase(
    val version: Int = 1,
    val places: List<CampusPlaceRecord> = emptyList(),
)

class CampusPlaceCatalog private constructor(
    val places: List<CampusPoint>,
) {
    private val byAlias = places
        .flatMap { point -> (point.aliases + point.name).map { it to point } }
        .associateBy({ CampusPlaceResolver.normalize(it.first) }, { it.second })

    fun resolve(raw: String): CampusPoint? {
        val normalized = CampusPlaceResolver.normalize(raw)
        val building = CampusPlaceResolver.buildingName(normalized)
        return byAlias[normalized]
            ?: byAlias[building]
            ?: byAlias.entries.firstOrNull { normalized.contains(it.key) }?.value
    }

    fun nearest(coordinate: CampusCoordinate): CampusPoint? {
        val candidate = places.minByOrNull { CampusRouteGraph.distanceMeters(it.coordinate, coordinate) }
            ?: return null
        return candidate.takeIf { CampusRouteGraph.distanceMeters(it.coordinate, coordinate) <= 2_500.0 }
    }

    fun point(id: String): CampusPoint? = places.firstOrNull { it.id == id }

    companion object {
        fun from(database: CampusPlaceDatabase): CampusPlaceCatalog = CampusPlaceCatalog(
            database.places.map { place ->
                CampusPoint(
                    id = place.id,
                    name = place.name,
                    coordinate = CampusCoordinate(place.latitude, place.longitude),
                    aliases = place.aliases.toSet(),
                )
            },
        )

        fun empty(): CampusPlaceCatalog = CampusPlaceCatalog(emptyList())
    }
}

object CampusPlaceRepository {
    private const val assetPath = "campus/places.json"
    private val parserJson = Json { ignoreUnknownKeys = true }

    fun load(context: Context): CampusPlaceCatalog = runCatching {
        context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { reader ->
            fromJson(reader.readText())
        }
    }.getOrElse { CampusPlaceCatalog.empty() }

    internal fun fromJson(json: String): CampusPlaceCatalog = CampusPlaceCatalog.from(
        parserJson.decodeFromString<CampusPlaceDatabase>(json.removePrefix("\uFEFF")),
    )
}

data class CampusMapRoute(
    val points: List<CampusCoordinate>,
    val distanceMeters: Int,
)

/**
 * Builds a small walking graph from the OSM ways shipped with the application.
 * The graph is deliberately created in memory from local data, so route planning does not
 * require a map service or an external navigation application.
 */
object CampusMapRouter {
    private data class Node(val id: String, val coordinate: CampusCoordinate)
    private data class Edge(val to: String, val meters: Double)
    private data class QueueItem(val id: String, val distance: Double) : Comparable<QueueItem> {
        override fun compareTo(other: QueueItem): Int = distance.compareTo(other.distance)
    }

    fun route(
        dataset: CampusMapDataset,
        origin: CampusCoordinate,
        destination: CampusCoordinate,
    ): CampusMapRoute? {
        val nodes = linkedMapOf<String, Node>()
        val adjacency = linkedMapOf<String, MutableList<Edge>>()
        dataset.features
            .filter { it.kind == "road" || it.kind == "path" }
            .forEach { feature ->
                feature.nodeIds.zip(feature.points).forEach { (id, coordinate) ->
                    nodes.putIfAbsent(id, Node(id, coordinate))
                }
                feature.nodeIds.zipWithNext().forEach { (fromId, toId) ->
                    val from = nodes[fromId] ?: return@forEach
                    val to = nodes[toId] ?: return@forEach
                    val baseDistance = CampusRouteGraph.distanceMeters(from.coordinate, to.coordinate)
                    val multiplier = when {
                        feature.kind == "path" -> 0.92
                        feature.subtype in setOf("service", "unclassified", "residential") -> 1.0
                        feature.subtype.endsWith("_link") -> 2.8
                        else -> 2.2
                    }
                    adjacency.getOrPut(fromId) { mutableListOf() }.add(Edge(toId, baseDistance * multiplier))
                    adjacency.getOrPut(toId) { mutableListOf() }.add(Edge(fromId, baseDistance * multiplier))
                }
            }
        if (nodes.isEmpty()) return null

        val from = nearestNode(nodes.values, origin) ?: return null
        val to = nearestNode(nodes.values, destination) ?: return null
        if (from.id == to.id) return CampusMapRoute(listOf(from.coordinate), 0)

        val distances = nodes.keys.associateWith { Double.POSITIVE_INFINITY }.toMutableMap()
        val previous = mutableMapOf<String, String>()
        val queue = PriorityQueue<QueueItem>()
        distances[from.id] = 0.0
        queue += QueueItem(from.id, 0.0)
        while (queue.isNotEmpty()) {
            val current = queue.remove()
            if (current.distance != distances[current.id]) continue
            if (current.id == to.id) break
            adjacency[current.id].orEmpty().forEach { edge ->
                val candidate = current.distance + edge.meters
                if (candidate < (distances[edge.to] ?: Double.POSITIVE_INFINITY)) {
                    distances[edge.to] = candidate
                    previous[edge.to] = current.id
                    queue += QueueItem(edge.to, candidate)
                }
            }
        }
        val total = distances[to.id] ?: Double.POSITIVE_INFINITY
        if (!total.isFinite()) return null
        val pathIds = buildList {
            var cursor: String? = to.id
            while (cursor != null) {
                add(cursor)
                cursor = previous[cursor]
            }
        }.asReversed()
        return CampusMapRoute(pathIds.mapNotNull { nodes[it]?.coordinate }, total.toInt())
    }

    private fun nearestNode(nodes: Collection<Node>, coordinate: CampusCoordinate): Node? =
        nodes.minByOrNull { CampusRouteGraph.distanceMeters(it.coordinate, coordinate) }
            ?.takeIf { CampusRouteGraph.distanceMeters(it.coordinate, coordinate) <= 3_500.0 }
}
