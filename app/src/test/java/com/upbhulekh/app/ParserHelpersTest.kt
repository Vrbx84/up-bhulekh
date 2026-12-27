package com.upbhulekh.app

import com.upbhulekh.app.data.IgrsApi
import com.upbhulekh.app.data.JansunwaiApi
import com.upbhulekh.app.data.MandiApi
import com.upbhulekh.app.data.NakshaApi
import com.upbhulekh.app.data.VaadApi
import com.upbhulekh.app.data.WeatherApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserHelpersTest {

    @Test
    fun igrsParseTableRowsSkipsHeaderAndExtractsData() {
        val html = """
            <table>
              <tr><th>क्र.</th><th>वर्ष</th><th>पंजी सं.</th><th>पक्षकार का नाम</th><th>पता</th><th>पंजीकरण तिथि</th></tr>
              <tr><td>1</td><td>2025</td><td>101</td><td>राम कुमार</td><td>कंसा पट्टी</td><td>01-01-2025</td></tr>
              <tr><td>छोटी</td><td>रो</td></tr>
            </table>
        """.trimIndent()
        val rows = IgrsApi.parseTableRows(html)
        assertEquals(1, rows.size)
        assertEquals("राम कुमार", rows[0].cells[3])
    }

    @Test
    fun igrsParseRateDocsExtractsHiddenFormInputs() {
        val html = """
            <table>
              <tr>
                <td>
                  <form id="getUploadDoc0">
                    <input type="hidden" name="districtCode" value="173">
                    <input type="hidden" name="sroOfficeCode" value="287">
                    <input type="hidden" name="uploadRateListDate" value="01-09-2024">
                    <input type="hidden" name="uploadRateListEndDate" value="">
                  </form>
                </td>
              </tr>
            </table>
        """.trimIndent()
        val docs = IgrsApi.parseRateDocs(html)
        assertEquals(1, docs.size)
        assertEquals("173", docs[0].districtCode)
        assertEquals("287", docs[0].sroCode)
        assertEquals("01-09-2024", docs[0].fromDate)
        assertTrue(docs[0].label.contains("वर्तमान सूची"))
    }

    @Test
    fun igrsParsePdfLinksFiltersDirectPdfOnly() {
        val html = """
            <a href="/files/rate_2024.pdf">रेट लिस्ट 2024</a>
            <a href="javascript:void(0)">Ignore JS</a>
            <a href="#top">Ignore Anchor</a>
        """.trimIndent()
        val docs = IgrsApi.parsePdfLinks(html)
        assertEquals(1, docs.size)
        assertEquals("https://igrsup.gov.in/files/rate_2024.pdf", docs[0].url)
    }

    @Test
    fun jansunwaiParseComplaintHtmlExtractsPairs() {
        val html = """
            <html><body>
              <table>
                <tr><td>शिकायत संख्या:</td><td>400173250001</td></tr>
                <tr><td>स्थिति</td><td>निस्तारित &amp; बंद</td><td>जनपद</td><td>प्रतापगढ़</td></tr>
              </table>
              <script>var secret = 123;</script>
            </body></html>
        """.trimIndent()
        val res = JansunwaiApi.parseComplaintHtml(html)
        assertEquals(3, res.pairs.size)
        assertEquals("शिकायत संख्या" to "400173250001", res.pairs[0])
        assertEquals("स्थिति" to "निस्तारित & बंद", res.pairs[1])
        assertEquals("जनपद" to "प्रतापगढ़", res.pairs[2])
        assertTrue(!res.fullText.contains("secret"))
    }

    @Test
    fun nakshaParsePlacesFiltersEntriesWithoutMapData() {
        val json = """
            [
              {"code":"173","value":"प्रतापगढ़","extraParams":{"hasData":true,"nameEn":"Pratapgarh"}},
              {"code":"999","value":"खाली जिला","extraParams":{"hasData":false,"nameEn":"Empty"}}
            ]
        """.trimIndent()
        val places = NakshaApi.parsePlaces(json)
        assertEquals(1, places.size)
        assertEquals("173", places[0].code)
        assertEquals("Pratapgarh", places[0].nameEn)
    }

    @Test
    fun vaadHtmlHelpersParseHiddenSelectResultAndDetail() {
        val formHtml = """
            <form>
              <input type="hidden" name="__VIEWSTATE" value="abc&amp;123" />
              <input type="submit" name="ctl00${'$'}btn_submit" value="प्रदर्शित करें" />
              <select name="ddl_dist">
                <option value="0">चुनें</option>
                <option value="173" selected="selected">प्रतापगढ़</option>
              </select>
            </form>
        """.trimIndent()
        assertEquals("abc&123", VaadApi.hiddenFields(formHtml)["__VIEWSTATE"])
        val submit = VaadApi.findSubmitButton(formHtml)
        assertNotNull(submit)
        assertEquals("प्रदर्शित करें", submit?.second)
        val opts = VaadApi.selectOptions(formHtml, "ddl_dist")
        assertEquals(2, opts.size)
        assertTrue(opts[1].selected)
        assertEquals("प्रतापगढ़", opts[1].label)

        val resultHtml = """
            <html><body>
              <div>कुल प्रविष्टियाँ : 1</div>
              <table id="DBGrid1">
                <tr><th>वाद संख्या</th><th>गाटा</th><th>विवरण</th></tr>
                <tr><td>T20250257</td><td>551</td><td><a href="case_all_detail.aspx?id=1">देखें</a></td></tr>
              </table>
            </body></html>
        """.trimIndent()
        val result = VaadApi.parseResult(resultHtml)
        assertEquals("कुल प्रविष्टियाँ : 1", result.totalText)
        assertEquals(1, result.rows.size)
        assertEquals("case_all_detail.aspx?id=1", result.rows[0].detailUrl)

        val detailHtml = """
            <html><body><table>
              <tr><td>वाद संख्या:</td><td>T20250257</td></tr>
              <tr><td>स्थिति:</td><td>विचाराधीन</td></tr>
            </table></body></html>
        """.trimIndent()
        val detail = VaadApi.parseDetail(detailHtml)
        assertEquals(2, detail.pairs.size)
        assertEquals("T20250257", detail.pairs[0].second)
    }

    @Test
    fun mandiParsePriceAndWeatherLabels() {
        assertEquals(2400, MandiApi.parsePrice(2400))
        assertEquals(2450, MandiApi.parsePrice("2450.75"))
        assertEquals(0, MandiApi.parsePrice("N/A"))
        assertEquals(0, MandiApi.parsePrice(null))
        assertTrue(WeatherApi.weatherLabelHi(0).contains("साफ़ आसमान"))
        assertTrue(WeatherApi.weatherLabelHi(95).contains("आंधी"))
    }
}
