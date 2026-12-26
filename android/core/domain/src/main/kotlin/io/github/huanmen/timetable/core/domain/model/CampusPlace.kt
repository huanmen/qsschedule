package io.github.huanmen.timetable.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class CampusCoordinate(val latitude: Double, val longitude: Double)

data class CampusPlace(val name: String, val coordinate: CampusCoordinate)

data class CampusArea(val latitudes: ClosedFloatingPointRange<Double>, val longitudes: ClosedFloatingPointRange<Double>) {
    fun contains(latitude: Double, longitude: Double) = latitude in latitudes && longitude in longitudes
}
