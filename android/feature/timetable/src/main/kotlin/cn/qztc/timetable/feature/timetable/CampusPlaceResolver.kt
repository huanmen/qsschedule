package cn.qztc.timetable.feature.timetable

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Converts the abbreviations used by the academic system into stable campus names.
 * The resolver deliberately keeps the campus data local and does not contain map keys.
 */
object CampusPlaceResolver {
    private val roomPattern = Regex("(朝阳|荣茂)(?:楼)?\\s*(\\d{3,4})")

    fun normalize(raw: String): String {
        val value = raw.trim().replace(" ", "")
        if (value.isBlank()) return value
        roomPattern.matchEntire(value)?.let { match ->
            val building = if (match.groupValues[1] == "朝阳") "朝阳楼" else "荣茂楼"
            val room = match.groupValues[2]
            return "$building${room.first()}楼${room}室"
        }
        return when {
            value == "朝阳" || value == "朝阳楼" -> "朝阳楼"
            value == "荣茂" || value == "荣茂楼" -> "荣茂楼"
            value.startsWith("朝阳楼") -> value
            value.startsWith("荣茂楼") -> value
            else -> value
        }
    }

    fun buildingName(raw: String): String {
        val value = normalize(raw)
        return when {
            value.startsWith("朝阳") -> "朝阳楼"
            value.startsWith("荣茂") -> "荣茂楼"
            else -> value
        }
    }

    fun searchQuery(raw: String): String = "泉州师范学院 ${buildingName(raw)}"

    fun routeIntent(context: Context, raw: String): Intent? {
        val destination = normalize(raw)
        if (destination.isBlank()) return null
        val amap = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(
                "amapuri://route/plan/?sourceApplication=qsschedule" +
                    "&dname=${Uri.encode(searchQuery(destination))}&dev=0&t=0",
            ),
        )
        val canUseAmap = context.packageManager.queryIntentActivities(amap, 0).isNotEmpty()
        if (canUseAmap) return amap
        return Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(searchQuery(destination))}"))
    }
}
