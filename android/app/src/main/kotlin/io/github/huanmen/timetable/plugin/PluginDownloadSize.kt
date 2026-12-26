package io.github.huanmen.timetable.plugin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Download bytes, not a speculative RAM estimate. Bundled plugins download zero bytes. */
object PluginDownloadSize {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val requests = Semaphore(2)
    fun label(bytes: Long): String = when {
        bytes <= 0 -> "无需下载"
        bytes < 1_000_000 -> "${maxOf(1, (bytes + 500) / 1000)} KB"
        else -> String.format(Locale.ROOT, "%.2f MB", bytes / 1_000_000.0)
    }
    suspend fun bytes(url: String): Long? = withContext(Dispatchers.IO) {
        cache[url] ?: requests.withPermit {
            cache[url] ?: runCatching {
                require(URL(url).protocol == "https")
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 5_000; connection.readTimeout = 5_000
                try {
                    require(connection.responseCode == 200)
                    val advertised = connection.getHeaderFieldLong("Content-Length", -1)
                    val size = if (advertised >= 0) advertised else connection.inputStream.use { input ->
                        val buffer = ByteArray(8192); var total = 0L
                        while (true) { val n = input.read(buffer); if (n < 0) break; total += n; require(total <= 4_000_000) }
                        total
                    }
                    cache[url] = size; size
                } finally { connection.disconnect() }
            }.getOrNull()
        }
    }
}
