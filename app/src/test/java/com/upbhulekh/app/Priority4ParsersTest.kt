package com.upbhulekh.app

import com.upbhulekh.app.data.District
import com.upbhulekh.app.data.EcourtsApi
import com.upbhulekh.app.data.EdistrictStatusHelper
import com.upbhulekh.app.data.NcertApi
import com.upbhulekh.app.data.OfficerDirectoryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Priority4ParsersTest {

    @Test
    fun edistrictStatusMapperCoversAllStandardStages() {
        assertEquals(8, EdistrictStatusHelper.standardStages.size)
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Submitted").contains("जमा"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Under Verification").contains("सत्यापन"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Lekhpal Report Awaited").contains("लेखपाल"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Forwarded to Tehsildar").contains("तहसीलदार"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Approved").contains("स्वीकृत"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Certificate Issued").contains("जारी"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Rejected").contains("अस्वीकृत"))
        assertTrue(EdistrictStatusHelper.mapStatusToHindi("Pending for Correction").contains("संशोधन"))
        assertEquals("202612345", EdistrictStatusHelper.normalizeSrn("  2026 12345 "))
    }

    @Test
    fun officerDirectoryParsesMultipleUpNicTableLayouts() {
        // Pratapgarh style
        val pratapgarhHtml = """
            <table>
              <thead><tr><th>Sl No</th><th>DESIGNATION</th><th>OFFICE ADDRESS</th><th>CONTACT NO</th></tr></thead>
              <tbody>
                <tr><td>1</td><td>DISTRICT MAGISTRATE</td><td>COLLECTORATE</td><td>9454417520 \ 05342-220401, 228188</td></tr>
              </tbody>
            </table>
        """.trimIndent()
        val pList = OfficerDirectoryApi.parseDirectoryHtml(pratapgarhHtml)
        assertEquals(1, pList.size)
        assertEquals("DISTRICT MAGISTRATE", pList[0].name)
        assertEquals("COLLECTORATE", pList[0].address)
        assertTrue(pList[0].phones.contains("9454417520"))
        assertTrue(pList[0].phones.contains("05342-220401"))

        // Varanasi style with obfuscated email
        val varanasiHtml = """
            <table>
              <tr><th>Name</th><th>Designation</th><th>Email</th><th>Address</th><th>Phone</th></tr>
              <tr><td>Shri A. Kumar</td><td>DM</td><td>dm-var [at] nic [dot] in</td><td>Collectorate</td><td>0542-2508400</td></tr>
            </table>
        """.trimIndent()
        val vList = OfficerDirectoryApi.parseDirectoryHtml(varanasiHtml)
        assertEquals(1, vList.size)
        assertEquals("Shri A. Kumar", vList[0].name)
        assertEquals("DM", vList[0].designation)
        assertEquals("dm-var@nic.in", vList[0].email)
        assertEquals(listOf("0542-2508400"), vList[0].phones)

        assertEquals("gbnagar", OfficerDirectoryApi.districtSlug(District("141", "गौतम बुद्ध नगर", "Gautam Buddha Nagar")))
        assertEquals("maharajganj", OfficerDirectoryApi.districtSlug(District("187", "महाराजगंज", "Mahrajganj")))
        assertTrue(OfficerDirectoryApi.candidateUrls("varanasi").any { it.contains("/about-district/whos-who/") })
    }

    @Test
    fun ecourtsHelpersAndHtmlParserWork() {
        assertEquals("UPPG010000012024", EcourtsApi.normalizeCnr(" up-pg 01000001-2024 "))
        val homeHtml = """<input type="hidden" name="app_token" id='app_token' value="abc123def">"""
        assertEquals("abc123def", EcourtsApi.extractAppToken(homeHtml))
        val capDiv = """<img id="captcha_image" src="/ecourtindia_v6/vendor/securimage/securimage_show.php?f2802faa35" />"""
        assertEquals("securimage_show.php?f2802faa35", EcourtsApi.extractCaptchaPath(capDiv))

        val caseHtml = """
            <table>
              <tr><td>Case Type</td><td>Civil Suit</td><td>Filing Date</td><td>10-01-2024</td></tr>
              <tr><td>Next Hearing Date</td><td>15-01-2027</td></tr>
            </table>
        """.trimIndent()
        val res = EcourtsApi.parseCaseHtml(caseHtml)
        assertFalse(res.notFound)
        assertEquals(3, res.pairs.size)
        assertEquals("Case Type" to "Civil Suit", res.pairs[0])
        assertEquals("Next Hearing Date" to "15-01-2027", res.pairs[2])

        val missing = EcourtsApi.parseCaseHtml("<div>This Case Code does not exist</div>")
        assertTrue(missing.notFound)
    }

    @Test
    fun ncertCatalogParserSkipsCommentsAndBuildsDirectPdfUrls() {
        val sampleHtml = """
            <html><body><script>
            function change1(sind) {
              if((document.test.tclass.value==1) && (document.test.tsubject.options[sind].text=="English")) {
                document.test.tbook.options[0].text="..Select Book Title..";
                //document.test.tbook.options[1].text="Marigold";
                document.test.tbook.options[1].text="Mridang";
                document.test.tbook.options[1].value="textbook.php?aemr1=0-9"
                //document.test.tbook.options[1].value="textbook.php?aeen1=0-10"
              }
              else if((document.test.tclass.value==11) && (document.test.tsubject.options[sind].text=="Physics")) {
                document.test.tbook.options[1].text="Physics Part I";
                document.test.tbook.options[1].value="textbook.php?kepy1=0-7"
              }
            }
            </script></body></html>
        """.trimIndent()
        val books = NcertApi.parseTextbookCatalog(sampleHtml)
        assertEquals(2, books.size)
        val mridang = books.firstOrNull { it.bookCode == "aemr1" }
        assertNotNull(mridang)
        assertEquals("Mridang", mridang?.title)
        assertEquals("Class I", mridang?.classLabel)
        assertEquals(9, mridang?.endChapter)
        assertEquals("https://ncert.nic.in/textbook/pdf/aemr1ps.pdf", mridang?.prelimsPdfUrl)
        assertEquals("https://ncert.nic.in/textbook/pdf/aemr101.pdf", mridang?.chapterPdfUrl(1))
        assertEquals("https://ncert.nic.in/textbook/pdf/aemr1dd.zip", mridang?.fullBookZipUrl)
        assertTrue(books.none { it.bookCode == "aeen1" })
    }
}
