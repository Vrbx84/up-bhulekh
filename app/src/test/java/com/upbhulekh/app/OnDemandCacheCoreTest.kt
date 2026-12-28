package com.upbhulekh.app

import com.upbhulekh.app.data.OnDemandCacheCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OnDemandCacheCoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun putGetAndStatsWork() {
        var now = 1_000_000L
        val cacheDir = tempFolder.newFolder("api_cache")
        val core = OnDemandCacheCore(cacheDir, maxBytes = 1024L * 1024L, clock = { now })

        assertTrue(core.put("weather", "weather:pratapgarh", """{"temp":24.5}"""))
        val hit = core.get("weather:pratapgarh")
        assertNotNull(hit)
        assertEquals("weather", hit?.category)
        assertEquals("""{"temp":24.5}""", hit?.payload)
        assertEquals(1_000_000L, hit?.savedAtMs)

        val stats = core.stats()
        assertEquals(1, stats.itemCount)
        assertTrue(stats.totalBytes > 0L)
    }

    @Test
    fun sha256FilenameIsSafeAndDeterministic() {
        val h1 = OnDemandCacheCore.sha256Hex("mandi:../escape?a=b&c=d")
        val h2 = OnDemandCacheCore.sha256Hex("mandi:../escape?a=b&c=d")
        val h3 = OnDemandCacheCore.sha256Hex("mandi:other")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
        assertFalse(h1.contains("/"))
        assertFalse(h1.contains(".."))
    }

    @Test
    fun blankAndCaptchaEntriesAreIgnored() {
        val core = OnDemandCacheCore(tempFolder.newFolder("api_cache"))
        assertFalse(core.put("mandi", "k1", ""))
        assertFalse(core.put("mandi", "k2", "   "))
        assertFalse(core.put("mandi", "  ", """{"ok":true}"""))
        assertFalse(core.put("captcha", "cap:1", "base64data"))
        assertEquals(0, core.stats().itemCount)
    }

    @Test
    fun lruEvictionRemovesOldestWhenOverLimit() {
        var now = 10_000L
        val cacheDir = tempFolder.newFolder("api_cache")
        val payload = "X".repeat(300)
        // Compute exact wrapped entry size so the cap holds 2 entries and evicts 1 on the 3rd
        val probe = OnDemandCacheCore(cacheDir, maxBytes = 10_000L, clock = { now })
        assertTrue(probe.put("mandi", "first", payload))
        val singleSize = probe.stats().totalBytes
        val core = OnDemandCacheCore(cacheDir, maxBytes = singleSize * 2L + 20L, clock = { now })

        now += 1000L
        assertTrue(core.put("mandi", "second", payload))
        // Touch "first" so "second" becomes oldest by lastModified
        now += 1000L
        assertNotNull(core.get("first"))
        now += 1000L
        assertTrue(core.put("mandi", "third", payload))

        assertNotNull(core.get("first"))
        assertNull(core.get("second"))
        assertNotNull(core.get("third"))
    }

    @Test
    fun clearRemovesOnlyCacheFilesAndProtectsSiblings() {
        val root = tempFolder.newFolder("root")
        val cacheDir = File(root, "api_cache").apply { mkdirs() }
        val siblingPdf = File(root, "saved_pdfs/doc.pdf").apply {
            parentFile?.mkdirs()
            writeText("important pdf")
        }
        val core = OnDemandCacheCore(cacheDir)
        core.put("pin", "pin:230001", """[{"Name":"Pratapgarh"}]""")
        assertEquals(1, core.stats().itemCount)

        val removed = core.clear()
        assertEquals(1, removed)
        assertEquals(0, core.stats().itemCount)
        assertTrue(siblingPdf.exists())
        assertEquals("important pdf", siblingPdf.readText())
    }

    @Test
    fun hindiFormatHelpersProduceExpectedLabels() {
        assertEquals("512 B", OnDemandCacheCore.formatSizeHi(512L))
        assertEquals("2.0 KB", OnDemandCacheCore.formatSizeHi(2048L))
        assertEquals("1.5 MB", OnDemandCacheCore.formatSizeHi((1.5 * 1024 * 1024).toLong()))

        val now = 1_000_000_000L
        assertEquals("अभी", OnDemandCacheCore.formatTimeAgoHi(now - 20_000L, now))
        assertEquals("5 मिनट पहले", OnDemandCacheCore.formatTimeAgoHi(now - 300_000L, now))
        assertEquals("2 घंटे पहले", OnDemandCacheCore.formatTimeAgoHi(now - 7_200_000L, now))
        assertEquals("3 दिन पहले", OnDemandCacheCore.formatTimeAgoHi(now - 259_200_000L, now))
        assertTrue(OnDemandCacheCore.offlinePillLabel(now - 300_000L, now).startsWith("ऑफलाइन सेव डेटा •"))
    }
}
