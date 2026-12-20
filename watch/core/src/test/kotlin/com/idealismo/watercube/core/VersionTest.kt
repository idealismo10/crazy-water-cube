package com.idealismo.watercube.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VersionTest {

    private fun mapGetter(map: Map<String, String>): (String) -> String? = { key -> map[key] }

    @Test
    fun detectsVersionChanges() {
        val map = mutableMapOf(
            "jun2048" to "{}",
            "jun2048.version" to "2.2.2",
        )
        assertEquals(
            VersionChange("2.2.2", "2.3.0"),
            detectVersionChange(mapGetter(map), "jun2048", "2.3.0", "2.2.2"),
        )
        assertNull(detectVersionChange(mapGetter(map), "jun2048", "2.2.2", "2.2.2"))

        val skipped = mapOf("jun2048.version" to "2.1.0")
        assertEquals(
            VersionChange("2.1.0", "2.3.0"),
            detectVersionChange(mapGetter(skipped), "jun2048", "2.3.0", "2.2.2"),
        )

        val messy = mapOf("jun2048.version" to " v2.2.2 ")
        assertEquals(
            VersionChange("2.2.2", "2.3.0"),
            detectVersionChange(mapGetter(messy), "jun2048", "2.3.0", "2.2.2"),
        )
    }

    @Test
    fun detectsLegacyPlayersAndNewPlayers() {
        for (suffix in listOf("", ".best", ".codex", ".theme", ".sound")) {
            val map = mapOf("jun2048$suffix" to "x")
            assertEquals(
                VersionChange("2.2.2", "2.3.0"),
                detectVersionChange(mapGetter(map), "jun2048", "2.3.0", "2.2.2"),
                "jun2048$suffix 应被识别为老玩家",
            )
            assertTrue(hasLegacyData(mapGetter(map), "jun2048"))
        }
        assertNull(detectVersionChange(mapGetter(emptyMap()), "jun2048", "2.3.0", "2.2.2"))
        assertNull(
            detectVersionChange(
                mapGetter(mapOf("jun2048.version" to "2.3.0")),
                "jun2048",
                "2.3.0",
                "2.2.2",
            )
        )
        assertNull(
            detectVersionChange(
                mapGetter(mapOf("jun2048.version" to "   ")),
                "jun2048",
                "2.3.0",
                "2.2.2",
            )
        )
        assertNull(
            detectVersionChange(
                mapGetter(mapOf("jun2048.version" to "v")),
                "jun2048",
                "2.3.0",
                "2.2.2",
            )
        )
        assertEquals(
            VersionChange("2.2.2", "2.3.0"),
            detectVersionChange(
                mapGetter(mapOf("jun2048.sound" to "off")),
                "jun2048",
                "2.3.0",
                "2.2.2",
            ),
        )
        assertNull(
            detectVersionChange(
                mapGetter(mapOf("jun2048.best" to "5")),
                "jun2048",
                "2.2.2",
                "2.2.2",
            )
        )
    }

    @Test
    fun writesAndReadsSeenVersion() {
        val map = mutableMapOf<String, String>()
        val get = mapGetter(map)
        val set: (String, String) -> Unit = { key, value -> map[key] = value }

        assertEquals("jun2048.version", versionKey("jun2048"))
        assertNull(detectVersionChange(get, "jun2048", "2.3.0", "2.2.2"))
        assertFalse(hasLegacyData(get, "jun2048"))

        writeSeenVersion(set, "jun2048", "2.3.0")
        assertEquals("2.3.0", map["jun2048.version"])
        assertEquals("2.3.0", get(versionKey("jun2048")))
        assertFalse(hasLegacyData(get, "jun2048"))
        assertNull(detectVersionChange(get, "jun2048", "2.3.0", "2.2.2"))
        assertEquals(
            VersionChange("2.3.0", "2.4.0"),
            detectVersionChange(get, "jun2048", "2.4.0", "2.2.2"),
        )

        assertTrue(hasLegacyData(mapGetter(mapOf("jun2048.sound" to "off")), "jun2048"))
        assertFalse(hasLegacyData(mapGetter(mapOf("jun2048.version" to "3.0.2")), "jun2048"))
        assertEquals("v2.2.2 → v2.3.0", versionChangeText(VersionChange("2.2.2", "2.3.0")))
        assertEquals(
            "v4.1.0 → v4.1.1\n电脑端图鉴改版",
            versionChangeText(VersionChange("4.1.0", "4.1.1"), Content.VERSION_NOTES),
        )
        assertEquals(
            "v4.1.0 → v4.1.1",
            versionChangeText(VersionChange("4.1.0", "4.1.1")),
        )
        assertEquals(
            "v2.2.2 → v4.0.0",
            versionChangeText(VersionChange("2.2.2", "4.0.0"), Content.VERSION_NOTES),
        )
    }

    @Test
    fun degradingOnThrowingStorage() {
        val throwingGet: (String) -> String? = { throw IllegalStateException("denied") }
        val throwingSet: (String, String) -> Unit = { _, _ -> throw IllegalStateException("denied") }
        assertNull(detectVersionChange(throwingGet, "jun2048", "2.3.0", "2.2.2"))
        assertFalse(hasLegacyData(throwingGet, "jun2048"))
        writeSeenVersion(throwingSet, "jun2048", "2.3.0")
    }
}
