package io.github.huanmen.timetable.announcement

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AnnouncementFeedTest {
    private val now = Instant.parse("2026-10-06T00:00:00Z")
    private val item = Announcement("release-14", title = "新版本", body = "说明", publishedAt = "2026-10-05T10:00:00Z")
    @Test fun filtersFutureExpiredAndUnrelatedVersions() {
        val feed = AnnouncementFeed(items = listOf(item, item.copy(id = "future", publishedAt = "2026-10-07T10:00:00Z"),
            item.copy(id = "expired", expiresAt = "2026-10-05T11:00:00Z"), item.copy(id = "newer", minVersionCode = 14), item.copy(id = "older", maxVersionCode = 12)))
        assertEquals(listOf(item), feed.visible(13, now))
    }
    @Test fun validatesBeforeCacheReplacement() {
        val text = Json.encodeToString(AnnouncementFeed(items = listOf(item.copy(action = "check_update"))))
        assertEquals("check_update", AnnouncementFeed.parse(text).items.single().action)
        assertThrows(IllegalArgumentException::class.java) { AnnouncementFeed.parse(text.replace("check_update", "open_arbitrary_url")) }
        assertThrows(IllegalArgumentException::class.java) { AnnouncementFeed.parse(Json.encodeToString(AnnouncementFeed(items = listOf(item, item)))) }
        assertThrows(IllegalArgumentException::class.java) { AnnouncementFeed.parse(Json.encodeToString(AnnouncementFeed(schemaVersion = 2, items = emptyList()))) }
    }
    @Test fun revisionChangesUnreadIdentityWithoutChangingId() {
        assertNotEquals(item.readKey, item.copy(revision = 2).readKey)
        assertEquals(item.readKey, item.copy(body = "说明").readKey)
    }
    @Test fun onlyExplicitUninstalledTargetGetsAnUpdateButton() {
        assertFalse(item.hasUpdate(17))
        assertFalse(item.copy(action = "check_update").hasUpdate(17))
        val release = item.copy(action = "check_update", update = AnnouncementUpdate("apk", 18, "a".repeat(64)))
        assertTrue(release.hasUpdate(17))
        assertFalse(release.hasUpdate(18))
        assertFalse(release.hasUpdate(19))
        assertFalse(release.copy(action = null).hasUpdate(17))
        assertEquals(release, AnnouncementFeed.parse(Json.encodeToString(AnnouncementFeed(items = listOf(release)))).items.single())
    }
    @Test fun installedUpdateKeepsItsNoticeIdentityWithoutOfferingADowngrade() {
        assertFalse(item.isUpdateNotice)
        assertFalse(item.copy(action = "check_update").isUpdateNotice)
        val release = item.copy(action = "check_update", update = AnnouncementUpdate("apk", 19, "a".repeat(64)))
        assertTrue(release.isUpdateNotice)
        assertTrue(release.hasUpdate(18))
        assertFalse(release.hasUpdate(19))
        assertFalse(release.hasUpdate(20))
    }
    @Test fun onlyNewestUpdateNoticeSurvivesAndOnlyWhileBehind() {
        val v18 = item.copy(id = "v18", action = "check_update", update = AnnouncementUpdate("apk", 18, "a".repeat(64)))
        val v19 = item.copy(id = "v19", action = "check_update", update = AnnouncementUpdate("apk", 19, "b".repeat(64)))
        val all = listOf(item, v18, v19)
        assertEquals(listOf(item, v19), all.latestUpdateOnly(17))
        assertEquals(listOf(item, v19), all.latestUpdateOnly(18))
        assertEquals(listOf(item), all.latestUpdateOnly(19))
    }
    @Test fun rejectsAmbiguousAndUnsupportedUpdateTargets() {
        listOf(
            item.copy(update = AnnouncementUpdate("apk", 18, "a".repeat(64))),
            item.copy(action = "check_update", update = AnnouncementUpdate("resource", 18, "a".repeat(64))),
            item.copy(action = "check_update", update = AnnouncementUpdate("apk", 0, "a".repeat(64))),
            item.copy(action = "check_update", update = AnnouncementUpdate("apk", 18, "bad")),
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { AnnouncementFeed.parse(Json.encodeToString(AnnouncementFeed(items = listOf(invalid)))) }
        }
    }
}
