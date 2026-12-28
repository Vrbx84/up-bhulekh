package com.upbhulekh.app

import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.Tehsil
import com.upbhulekh.app.data.Village
import com.upbhulekh.app.ui.Preset
import com.upbhulekh.app.ui.Screen
import com.upbhulekh.app.ui.ScreenStackSerializer
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenStackSerializerTest {

    @Test
    fun roundTripsComplexBackStack() {
        val district = District("173", "प्रतापगढ", "Pratapgarh")
        val tehsil = Tehsil("00836", "पट्टी", "Patti")
        val village = Village("159132", "कंसा पट्टी", "Kansapatti", "पट्टी")
        val stack = listOf(
            Screen.Home,
            Screen.Khatauni(preset = Preset(district, tehsil, village), khasraMode = true),
            Screen.Vaad(mode = 1, gata = "551", districtName = "प्रतापगढ", villageName = "कंसा पट्टी"),
            Screen.Naksha(districtName = "प्रतापगढ", gata = "551"),
            Screen.Registry(district = district),
            Screen.Web(title = "CBSE", url = "https://www.cbse.gov.in/", jsAfterLoad = "void(0);"),
            Screen.Jansunwai,
            Screen.Ecourts,
            Screen.Ncert,
            Screen.StampDuty,
            Screen.Glossary,
            Screen.DistrictMap,
            Screen.OcrScanner,
            Screen.GpsLandCamera,
            Screen.Weather("Pratapgarh"),
            Screen.PostalPin("230001"),
            Screen.Ifsc("SBIN0000157"),
            Screen.Officers(district),
            Screen.Settings
        )

        val encoded = ScreenStackSerializer.encode(stack)
        val decoded = ScreenStackSerializer.decode(encoded)
        assertEquals(stack, decoded)
    }

    @Test
    fun fallsBackToHomeOnBlankOrCorruptPayload() {
        assertEquals(listOf(Screen.Home), ScreenStackSerializer.decode(null))
        assertEquals(listOf(Screen.Home), ScreenStackSerializer.decode(""))
        assertEquals(listOf(Screen.Home), ScreenStackSerializer.decode("{not-json"))
        assertEquals(listOf(Screen.Home), ScreenStackSerializer.decode("[]"))
        assertEquals(listOf(Screen.Home), ScreenStackSerializer.decode("""[{"t":"unknown"}]"""))
    }
}
