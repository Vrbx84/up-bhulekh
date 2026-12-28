package com.upbhulekh.app

import com.upbhulekh.app.data.BackupManager
import com.upbhulekh.app.data.BackupPayload
import com.upbhulekh.app.data.PinnedServices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedServicesTest {

    @Test
    fun encodeDecodeAndDeduplicateRespectMaxSix() {
        val raw = PinnedServices.encodeIds(
            listOf("खतौनी", "भू-नक्शा", "खतौनी", "मंडी भाव", "सर्कल रेट", "वाद स्थिति", "वरासत स्थिति", "GPS लैंड कैमरा")
        )
        val decoded = PinnedServices.decodeIds(raw)
        assertEquals(6, decoded.size)
        assertEquals(listOf("खतौनी", "भू-नक्शा", "मंडी भाव", "सर्कल रेट", "वाद स्थिति", "वरासत स्थिति"), decoded)
    }

    @Test
    fun toggleAddsAndRemovesCleanly() {
        var list = emptyList<String>()
        list = PinnedServices.toggleId(list, "खतौनी")
        assertEquals(listOf("खतौनी"), list)
        list = PinnedServices.toggleId(list, "खतौनी")
        assertTrue(list.isEmpty())

        val full = listOf("a", "b", "c", "d", "e", "f")
        assertEquals(full, PinnedServices.toggleId(full, "g"))
        assertEquals(listOf("a", "b", "c", "d", "e"), PinnedServices.toggleId(full, "f"))
    }

    @Test
    fun decodeHandlesInvalidJsonGracefully() {
        assertEquals(emptyList<String>(), PinnedServices.decodeIds(null))
        assertEquals(emptyList<String>(), PinnedServices.decodeIds(""))
        assertEquals(emptyList<String>(), PinnedServices.decodeIds("{broken"))
    }

    @Test
    fun backupRoundTripsPinnedServiceIdsBackwardsCompatibly() {
        val payload = BackupPayload(
            schemaVersion = 1,
            app = "up-info-hub",
            exportedAtMs = 999L,
            themeId = "obsidian_dark",
            mandiState = "Uttar Pradesh",
            recent = null,
            favVillages = emptyList(),
            favOwners = emptyList(),
            monitored = emptyList(),
            pinnedServiceIds = listOf("खतौनी", "मंडी भाव (दैनिक)", "GPS लैंड कैमरा")
        )
        val json = BackupManager.buildBackupJson(payload)
        val restored = BackupManager.parseAndValidateBackup(json)
        assertEquals(1, restored.schemaVersion)
        assertEquals(listOf("खतौनी", "मंडी भाव (दैनिक)", "GPS लैंड कैमरा"), restored.pinnedServiceIds)

        // Old backup JSON without pinnedServiceIds remains valid
        val legacyJson = """{"schemaVersion":1,"app":"up-info-hub","exportedAt":1}"""
        val legacy = BackupManager.parseAndValidateBackup(legacyJson)
        assertEquals(emptyList<String>(), legacy.pinnedServiceIds)
    }
}
