package com.upbhulekh.app.data

/**
 * Pure regex detectors for extracting actionable UP citizen identifiers
 * from offline Devanagari/English OCR output (Khatauni, CSC receipt,
 * court notice, bank passbook, or registry paper).
 */
object OcrExtractors {
    data class ExtractedEntities(
        val srns: List<String> = emptyList(),
        val cnrs: List<String> = emptyList(),
        val ifscs: List<String> = emptyList(),
        val pincodes: List<String> = emptyList(),
        val khataNumbers: List<String> = emptyList(),
        val gataNumbers: List<String> = emptyList()
    ) {
        val isEmpty: Boolean
            get() = srns.isEmpty() && cnrs.isEmpty() && ifscs.isEmpty() &&
                pincodes.isEmpty() && khataNumbers.isEmpty() && gataNumbers.isEmpty()
    }

    // eCourts CNR: 4 letters (state/dist) + 2 alphanumeric (court) + 10 digits = 16 chars
    private val cnrRegex = Regex("""(?<![A-Z0-9])[A-Z]{4}[A-Z0-9]{2}\d{10}(?![A-Z0-9])""")
    // Bank IFSC: 4 uppercase letters + '0' + 6 alphanumeric
    private val ifscRegex = Regex("""(?<![A-Z0-9])[A-Z]{4}0[A-Z0-9]{6}(?![A-Z0-9])""")
    // Indian PIN code: 6 digits starting with 1-8
    private val pinRegex = Regex("""(?<!\d)[1-8]\d{5}(?!\d)""")
    // eDistrict SRN / application number: 12-15 digits
    private val srnRegex = Regex("""(?<!\d)\d{12,15}(?!\d)""")
    // Khata number (Hindi & English labels)
    private val khataRegex = Regex(
        """(?:खाता(?:\s*(?:संख्या|सं\.?|नं\.?))?|khata(?:\s*(?:no\.?|number))?)\s*[:\-–.]?\s*(\d{1,6})""",
        RegexOption.IGNORE_CASE
    )
    // Gata / Khasra number (Hindi & English labels)
    private val gataRegex = Regex(
        """(?:गाटा|खसरा|gata|khasra)(?:\s*(?:संख्या|सं\.?|नं\.?|no\.?|number))?\s*[:\-–.]?\s*(\d{1,5}(?:[क-हa-zA-Z]|मि\.?)?)""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            if (ch in '\u0966'..'\u096F') append(('0' + (ch - '\u0966')))
            else append(ch)
        }
    }

    fun extractAll(rawText: String): ExtractedEntities {
        if (rawText.isBlank()) return ExtractedEntities()
        val normalized = normalizeDigits(rawText)
        val upper = normalized.uppercase()

        val cnrs = cnrRegex.findAll(upper).map { it.value }.distinct().toList()
        val ifscs = ifscRegex.findAll(upper).map { it.value }.distinct().toList()
        val srns = srnRegex.findAll(normalized)
            .map { it.value }
            .filter { cand -> cnrs.none { it.contains(cand) } }
            .distinct()
            .toList()
        val pincodes = pinRegex.findAll(normalized)
            .map { it.value }
            .filter { cand -> srns.none { it.contains(cand) } && cnrs.none { it.contains(cand) } }
            .distinct()
            .toList()
        val khatas = khataRegex.findAll(normalized)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
        val gatas = gataRegex.findAll(normalized)
            .map { it.groupValues[1] }
            .distinct()
            .toList()

        return ExtractedEntities(
            srns = srns,
            cnrs = cnrs,
            ifscs = ifscs,
            pincodes = pincodes,
            khataNumbers = khatas,
            gataNumbers = gatas
        )
    }
}
