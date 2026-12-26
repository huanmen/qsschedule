package io.github.huanmen.timetable.plugin

import io.github.huanmen.timetable.distribution.DistributionClient
import io.github.huanmen.timetable.update.AppUpdateClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream

/** Completed, per-version deduplicated downloads; never use HTTP request counts as downloads. */
internal object PluginDownloadCounts {
    internal fun parse(raw: String): Map<String, Long> {
        val rows = Json.parseToJsonElement(raw).jsonObject["completedDownloads"]?.jsonArray ?: error("Missing download totals")
        require(rows.size <= 10000)
        val totals = mutableMapOf<String, Long>()
        rows.forEach { row ->
            val item = row.jsonObject
            val kind = item.getValue("kind").jsonPrimitive.content
            val count = item.getValue("count").jsonPrimitive.long
            require(count >= 0)
            totals[kind] = Math.addExact(totals[kind] ?: 0, count)
        }
        return totals
    }
    suspend fun fetch(): Map<String, Long>? = withContext(Dispatchers.IO) {
        try {
            val connection = AppUpdateClient.openTrustedConnection(DistributionClient.baseUrl + "/api/stats", "GET", "application/json")
            try {
                connection.connectTimeout = 5000; connection.readTimeout = 5000
                require(connection.responseCode == 200)
                val bytes = ByteArrayOutputStream()
                connection.inputStream.use { AppUpdateClient.copyLimited(it, bytes, 512 * 1024) }
                parse(bytes.toString("UTF-8"))
            } finally { connection.disconnect() }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { null }
    }
}
