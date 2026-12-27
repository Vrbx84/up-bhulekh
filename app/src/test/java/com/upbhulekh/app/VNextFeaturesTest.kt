package com.upbhulekh.app

import com.upbhulekh.app.data.AppStore
import com.upbhulekh.app.data.BackupManager
import com.upbhulekh.app.data.BackupPayload
import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.FavoriteOwner
import com.upbhulekh.app.data.FavoriteVillage
import com.upbhulekh.app.data.MandiRecord
import com.upbhulekh.app.data.MonitoredKhata
import com.upbhulekh.app.data.RorDetail
import com.upbhulekh.app.data.RorKhasra
import com.upbhulekh.app.data.RorOwner
import com.upbhulekh.app.data.ShareSummary
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.data.WeatherDay
import com.upbhulekh.app.data.WeatherDistrict
import com.upbhulekh.app.data.WeatherResult
import com.upbhulekh.app.ui.Preset
import com.upbhulekh.app.ui.shouldOpenInCustomTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VNextFeaturesTest {

    private val d = District("173", "प्रतापगढ", "Pratapgarh")
    private val t = Tehsil("00836", "पट्टी", "Patti")
    private val v = Village("159132", "कंसा पट्टी", "Kansapatti", "पट्टी")

    private fun sampleDetail(
        area: String = "0.603000",
        owners: List<RorOwner> = listOf(RorOwner("राम कुमार", "श्याम", "कंसा पट्टी", "1/2", "0.301")),
        charges: List<String> = emptyList(),
        cases: List<String> = emptyList(),
        remarks: List<String> = emptyList()
    ) = RorDetail(
        khata = "00152",
        uniqueCode = "1591320551000012",
        khasras = listOf("551" to area),
        owners = owners,
        landTypes = listOf("1-क"),
        remarks = remarks,
        revenuePayable = "15.00",
        khasraDetails = listOf(RorKhasra("551", area, "1420")),
        chargeTexts = charges,
        pendingCaseTexts = cases
    )

    @Test
    fun backupRoundTripAndDeduplicationWork() {
        val fv = FavoriteVillage(d, t, v)
        val fo = FavoriteOwner(d, t, v, "असगर अली", "बाबू")
        val detail = sampleDetail()
        val mk = MonitoredKhata(
            district = d, tehsil = t, village = v,
            khata = "00152", uniqueCode = "1591320551000012", ownerLabel = "राम कुमार",
            totalArea = AppStore.totalAreaOf(detail), ownerCount = 1, khasraCount = 1,
            chargeCount = 0, pendingCaseCount = 0, remarkCount = 0,
            snapshotSignature = AppStore.signatureOf(detail), checkedAtMs = 1000L
        )
        val payload = BackupPayload(
            schemaVersion = 1,
            app = "up-info-hub",
            exportedAtMs = 123456L,
            themeId = "obsidian_dark",
            mandiState = "Uttar Pradesh",
            recent = Preset(d, t, v),
            favVillages = listOf(fv),
            favOwners = listOf(fo),
            monitored = listOf(mk)
        )
        val json = BackupManager.buildBackupJson(payload)
        assertFalse(json.contains("apiKey", ignoreCase = true))
        assertFalse(json.contains("jwt", ignoreCase = true))

        val restored = BackupManager.parseAndValidateBackup(json)
        assertEquals(1, restored.schemaVersion)
        assertEquals("up-info-hub", restored.app)
        assertEquals(1, restored.favVillages.size)
        assertEquals(1, restored.favOwners.size)
        assertEquals(1, restored.monitored.size)
        assertEquals("obsidian_dark", restored.themeId)

        // Dedup merge keeps single ID & picks newer monitored snapshot
        assertEquals(1, BackupManager.mergeFavVillages(listOf(fv), listOf(fv)).size)
        assertEquals(1, BackupManager.mergeFavOwners(listOf(fo), listOf(fo)).size)
        val newer = mk.copy(checkedAtMs = 5000L, totalArea = 0.7)
        val mergedM = BackupManager.mergeMonitored(listOf(mk), listOf(newer))
        assertEquals(1, mergedM.size)
        assertEquals(5000L, mergedM[0].checkedAtMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupRejectsWrongApp() {
        BackupManager.parseAndValidateBackup("""{"schemaVersion":1,"app":"other-app"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupRejectsWrongSchemaVersion() {
        BackupManager.parseAndValidateBackup("""{"schemaVersion":99,"app":"up-info-hub"}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupRejectsMalformedJson() {
        BackupManager.parseAndValidateBackup("{bad-json")
    }

    @Test
    fun shareSummariesContainKeyFieldsAndAttribution() {
        val kh = ShareSummary.formatKhatauni("कंसा पट्टी", "पट्टी", "प्रतापगढ", sampleDetail())
        assertTrue(kh.contains("कंसा पट्टी"))
        assertTrue(kh.contains("00152"))
        assertTrue(kh.contains("राम कुमार"))
        assertTrue(kh.contains("UP Info Hub (Unofficial)"))

        val mr = ShareSummary.formatMandiRate(
            MandiRecord("UP", "Pratapgarh", "Patti", "Wheat", "Desi", "FAQ", "27-12-2026", 2200, 2450, 2350)
        )
        assertTrue(mr.contains("Wheat"))
        assertTrue(mr.contains("₹2350"))
        assertTrue(mr.contains("UP Info Hub (Unofficial)"))

        val w = ShareSummary.formatWeather(
            WeatherResult(
                WeatherDistrict("प्रतापगढ़", "Pratapgarh", 25.89, 81.94),
                "2026-12-27T12:00", 24.5, 23.0, 52, 0.0, 8.2, 0,
                listOf(WeatherDay("2026-12-28", 1, 25.0, 12.0, 10))
            )
        )
        assertTrue(w.contains("प्रतापगढ़"))
        assertTrue(w.contains("24.5°C"))
        assertTrue(w.contains("2026-12-28"))
        assertTrue(w.contains("UP Info Hub (Unofficial)"))
    }

    @Test
    fun monitorDiffDetectsUnchangedAndChangedSnapshots() {
        val base = sampleDetail()
        val snap = MonitoredKhata(
            district = d, tehsil = t, village = v,
            khata = "00152", uniqueCode = "1591320551000012", ownerLabel = "राम कुमार",
            totalArea = AppStore.totalAreaOf(base), ownerCount = 1, khasraCount = 1,
            chargeCount = 0, pendingCaseCount = 0, remarkCount = 0,
            snapshotSignature = AppStore.signatureOf(base), checkedAtMs = 1L
        )
        assertTrue(AppStore.diffMonitored(snap, base).isEmpty())

        val changed = sampleDetail(
            area = "0.750000",
            owners = listOf(
                RorOwner("राम कुमार", "श्याम", "कंसा पट्टी", "1/2", "0.375"),
                RorOwner("मोहन", "श्याम", "कंसा पट्टी", "1/2", "0.375")
            ),
            charges = listOf("बैंक बंधक"),
            cases = listOf("वाद संख्या 12")
        )
        val diffs = AppStore.diffMonitored(snap, changed)
        assertTrue(diffs.any { it.contains("क्षेत्रफल") })
        assertTrue(diffs.any { it.contains("खातेदार") })
        assertTrue(diffs.any { it.contains("बंधक") })
        assertTrue(diffs.any { it.contains("वाद") })
    }

    @Test
    fun customTabRoutingMatchesAuthAndSpaPortalsOnly() {
        assertTrue(shouldOpenInCustomTab("https://results.digilocker.gov.in/"))
        assertTrue(shouldOpenInCustomTab("https://voters.eci.gov.in/"))
        assertTrue(shouldOpenInCustomTab("https://employmentnews.gov.in/"))
        assertTrue(shouldOpenInCustomTab("https://cctnsup.gov.in/eFIR/login.aspx"))
        assertTrue(shouldOpenInCustomTab("https://www.ibps.in/"))
        assertFalse(shouldOpenInCustomTab("https://upbhulekh.gov.in/"))
        assertFalse(shouldOpenInCustomTab("javascript:alert(1)"))
    }
}
