package io.github.huanmen.timetable.plugin

import org.junit.Assert.*
import org.junit.Test

class PluginDownloadCountsTest {
    @Test fun countsCompletedDownloadsAcrossVersionsNotRequests() {
        val totals = PluginDownloadCounts.parse("""{"completedDownloads":[{"kind":"week-load","version":1,"count":5},{"kind":"week-load","version":2,"count":3}],"downloadRequests":{"week-load":999}}""")
        assertEquals(8L, totals["week-load"])
        assertNull(totals["unknown"])
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsNegativeCounts() {
        PluginDownloadCounts.parse("""{"completedDownloads":[{"kind":"week-load","count":-1}]}""")
    }
}
