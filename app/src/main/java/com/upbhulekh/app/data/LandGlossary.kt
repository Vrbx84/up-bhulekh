package com.upbhulekh.app.data

/**
 * Offline UP Land & Revenue Glossary written in simple, farmer-friendly Hindi.
 * Searchable bilingually (Devanagari + Roman) via [HindiMatcher].
 */
object LandGlossary {
    enum class Category(val titleHi: String) {
        ALL("सभी"),
        RECORD("अभिलेख"),
        MEASURE("माप व हिस्सा"),
        PROCESS("प्रक्रिया"),
        SECTION("कानूनी धारा")
    }

    data class GlossaryTerm(
        val id: String,
        val titleHi: String,
        val subtitleEn: String,
        val category: Category,
        val simpleMeaningHi: String,
        val keywords: String
    )

    val terms: List<GlossaryTerm> = listOf(
        GlossaryTerm(
            id = "khata",
            titleHi = "खाता (खाता संख्या)",
            subtitleEn = "Khata / Account Number",
            category = Category.RECORD,
            simpleMeaningHi = "किसी परिवार या खातेदारों के समूह के नाम दर्ज सभी खेतों (गाटों) का एक साझा खाता नंबर। एक खाते में एक या कई खेत हो सकते हैं।",
            keywords = "khata sankhya account number land account"
        ),
        GlossaryTerm(
            id = "khasra",
            titleHi = "खसरा",
            subtitleEn = "Khasra Register",
            category = Category.RECORD,
            simpleMeaningHi = "खेत से जुड़ा वह सालाना रिकॉर्ड जिसमें फसल, सिंचाई का साधन, पेड़ और खेती की स्थिति दर्ज होती है। इसे लेखपाल तैयार करता है।",
            keywords = "khasra crop irrigation lekhpal field record"
        ),
        GlossaryTerm(
            id = "gata",
            titleHi = "गाटा (गाटा संख्या)",
            subtitleEn = "Gata / Plot Number",
            category = Category.RECORD,
            simpleMeaningHi = "गांव के भू-नक्शे पर हर अलग खेत या ज़मीन के टुकड़े को दिया गया खास पहचान नंबर। इसे खसरा नंबर या प्लॉट नंबर भी कहते हैं।",
            keywords = "gata plot number bhu naksha zameen"
        ),
        GlossaryTerm(
            id = "khatauni",
            titleHi = "खतौनी",
            subtitleEn = "Khatauni / ROR (Record of Rights)",
            category = Category.RECORD,
            simpleMeaningHi = "मालिकाना हक़ का मुख्य सरकारी कागज़ (अधिकार अभिलेख)। इसमें खातेदार का नाम, पिता/पति का नाम, खेत का क्षेत्रफल, हिस्सा, बैंक लोन और आदेश दर्ज होते हैं।",
            keywords = "khatauni ror record of rights malikana haq"
        ),
        GlossaryTerm(
            id = "fasli",
            titleHi = "फसली वर्ष",
            subtitleEn = "Fasli / Agricultural Year",
            category = Category.RECORD,
            simpleMeaningHi = "खेती और राजस्व का सरकारी साल, जो 1 जुलाई से शुरू होकर अगले साल 30 जून को समाप्त होता है (जैसे 1432फ या 2026-2027)।",
            keywords = "fasli varsh agricultural year july june"
        ),
        GlossaryTerm(
            id = "rakba",
            titleHi = "रकबा (हेक्टेयर / बीघा / बिस्वा)",
            subtitleEn = "Rakba / Area",
            category = Category.MEASURE,
            simpleMeaningHi = "खेत या ज़मीन का कुल क्षेत्रफल। सरकारी खतौनी में यह हेक्टेयर में लिखा होता है। UP में लगभग 1 हेक्टेयर ≈ 3.95 पक्का बीघा (1 बीघा = 20 बिस्वा), पर जिले के अनुसार मान बदलता है।",
            keywords = "rakba area hectare bigha biswa measurement"
        ),
        GlossaryTerm(
            id = "hissa",
            titleHi = "हिस्सा / अंश",
            subtitleEn = "Hissa / Share",
            category = Category.MEASURE,
            simpleMeaningHi = "संयुक्त खाते में प्रत्येक सह-खातेदार की हिस्सेदारी (जैसे 1/2, 1/4) और उसी के हिसाब से उसके हिस्से का क्षेत्रफल (हेक्टेयर में)।",
            keywords = "hissa ansh share co owner saha khatedar"
        ),
        GlossaryTerm(
            id = "chakbandi",
            titleHi = "चकबंदी",
            subtitleEn = "Chakbandi (Land Consolidation)",
            category = Category.PROCESS,
            simpleMeaningHi = "किसान के दूर-दूर बिखरे छोटे खेतों को मिलाकर एक या दो बड़े सुविधाजनक चक (खेत) बना देने की सरकारी प्रक्रिया, ताकि खेती आसान हो।",
            keywords = "chakbandi consolidation chak agriculture"
        ),
        GlossaryTerm(
            id = "dakhil_kharij",
            titleHi = "दाखिल-खारिज (म्यूटेशन)",
            subtitleEn = "Dakhil-Kharij / Mutation",
            category = Category.PROCESS,
            simpleMeaningHi = "ज़मीन बिकने, दान या वसीयत के बाद पुराने मालिक का नाम खतौनी से हटाकर (खारिज) नए मालिक का नाम जोड़ने (दाखिल) की प्रक्रिया।",
            keywords = "dakhil kharij mutation namantaran transfer name"
        ),
        GlossaryTerm(
            id = "varasat",
            titleHi = "वरासत",
            subtitleEn = "Varasat (Succession / Inheritance)",
            category = Category.PROCESS,
            simpleMeaningHi = "खातेदार की मृत्यु के बाद उसकी ज़मीन को उसके कानूनी वारिसों (पुत्र, पुत्री, पत्नी आदि) के नाम बिना मुकदमे के दर्ज कराने की प्रक्रिया।",
            keywords = "varasat warasat succession inheritance legal heir"
        ),
        GlossaryTerm(
            id = "bainama",
            titleHi = "बैनामा",
            subtitleEn = "Bainama (Sale Deed)",
            category = Category.PROCESS,
            simpleMeaningHi = "रजिस्ट्री दफ़्तर (सदर/SRO) में पैसे देकर ज़मीन खरीदने-बेचने का पक्का पंजीकृत दस्तावेज़। इसके बाद दाखिल-खारिज कराना ज़रूरी है।",
            keywords = "bainama sale deed registry purchase"
        ),
        GlossaryTerm(
            id = "danpatra",
            titleHi = "दानपत्र",
            subtitleEn = "Danpatra (Gift Deed)",
            category = Category.PROCESS,
            simpleMeaningHi = "बिना पैसे लिए स्वेच्छा से (आमतौर पर परिवार के सदस्य को) ज़मीन देने का पंजीकृत दस्तावेज़।",
            keywords = "danpatra daan patra gift deed"
        ),
        GlossaryTerm(
            id = "circle_rate",
            titleHi = "सर्कल रेट",
            subtitleEn = "Circle Rate (Minimum Govt Rate)",
            category = Category.MEASURE,
            simpleMeaningHi = "जिला प्रशासन (DM) द्वारा तय ज़मीन की न्यूनतम सरकारी दर। रजिस्ट्री पर स्टाम्प ड्यूटी इसी दर या वास्तविक सौदे की कीमत (जो ज़्यादा हो) पर लगती है।",
            keywords = "circle rate sarkari rate dm rate mulyankan"
        ),
        GlossaryTerm(
            id = "stamp_duty",
            titleHi = "स्टाम्प ड्यूटी",
            subtitleEn = "Stamp Duty",
            category = Category.PROCESS,
            simpleMeaningHi = "ज़मीन या मकान की रजिस्ट्री के समय सरकार को दिया जाने वाला कर। UP में सामान्यतः पुरुष के लिए 7% और महिला के लिए 6% (₹1 करोड़ तक) + 1% पंजीकरण शुल्क लगता है।",
            keywords = "stamp duty fee registration tax shulk"
        ),
        GlossaryTerm(
            id = "rin_bhar",
            titleHi = "ऋण / भार (मॉर्गेज)",
            subtitleEn = "Rin / Bhar (Mortgage Charge)",
            category = Category.RECORD,
            simpleMeaningHi = "ज़मीन को गिरवी रखकर बैंक या समिति से लिया गया कर्ज़ (जैसे KCC)। खतौनी के कॉलम 18 में इसका ब्योरा दर्ज रहता है।",
            keywords = "rin bhar loan mortgage kcc bank charge"
        ),
        GlossaryTerm(
            id = "bandhak",
            titleHi = "बंधक / बंधक-मुक्त",
            subtitleEn = "Bandhak (Encumbrance / Discharge)",
            category = Category.RECORD,
            simpleMeaningHi = "कर्ज़ के कारण ज़मीन पर बैंक का अधिकार 'बंधक' कहलाता है। पूरा कर्ज़ चुका देने पर बैंक NOC देता है और खतौनी में 'बंधक-मुक्त' दर्ज होता है।",
            keywords = "bandhak mukt mortgage release noc encumbrance"
        ),
        GlossaryTerm(
            id = "amaldaramad",
            titleHi = "आदेश / परवाना अमलदरामद",
            subtitleEn = "Parwana Amaldaramad (Order Implementation)",
            category = Category.PROCESS,
            simpleMeaningHi = "तहसीलदार या न्यायालय का वह लिखित आदेश जिसके बाद बदला हुआ नाम या फैसला असली खतौनी के अभिलेख में चढ़ाया जाता है।",
            keywords = "parwana amaldaramad aadesh order implementation"
        ),
        GlossaryTerm(
            id = "vaad",
            titleHi = "वाद (राजस्व वाद)",
            subtitleEn = "Vaad (Revenue Court Case)",
            category = Category.RECORD,
            simpleMeaningHi = "ज़मीन के मालिकाना हक़, बंटवारा, पैमाइश या नाम सुधार को लेकर तहसील/SDM/कमिश्नर कोर्ट में चल रहा मुकदमा।",
            keywords = "vaad case lawsuit rccms court mukadma"
        ),
        GlossaryTerm(
            id = "dhara_24",
            titleHi = "धारा 24 (पैमाइश / मेड़बंदी)",
            subtitleEn = "Section 24 — UP Revenue Code",
            category = Category.SECTION,
            simpleMeaningHi = "खेत की सही सीमा नापने (पैमाइश) और पड़ोसियों के साथ मेड़ तय करने (मेड़बंदी) के लिए SDM के यहाँ दिया जाने वाला आवेदन।",
            keywords = "dhara 24 section 24 paimaish medbandi demarcation"
        ),
        GlossaryTerm(
            id = "dhara_34",
            titleHi = "धारा 34 (नाम सुधार / म्यूटेशन)",
            subtitleEn = "Section 34 — UP Revenue Code",
            category = Category.SECTION,
            simpleMeaningHi = "बैनामा, दान या वसीयत से ज़मीन मिलने पर खतौनी में नया नाम चढ़ाने (दाखिल-खारिज / नामान्तरण) की कानूनी धारा।",
            keywords = "dhara 34 section 34 mutation naam sudhar dakhil kharij"
        ),
        GlossaryTerm(
            id = "dhara_80",
            titleHi = "धारा 80 (अकृषिक / आबादी घोषित)",
            subtitleEn = "Section 80 — UP Revenue Code",
            category = Category.SECTION,
            simpleMeaningHi = "खेती की ज़मीन को मकान, दुकान या फैक्ट्री के लिए गैर-कृषि (अकृषिक / आबादी) घोषित कराने की कानूनी प्रक्रिया।",
            keywords = "dhara 80 section 80 akrishik abadi commercial conversion"
        ),
        GlossaryTerm(
            id = "dhara_116",
            titleHi = "धारा 116 (बंटवारा / कुरा बंटवारा)",
            subtitleEn = "Section 116 — UP Revenue Code",
            category = Category.SECTION,
            simpleMeaningHi = "कई हिस्सेदारों के साझा खेत को कानूनी तौर पर अलग-अलग हिस्सों (कुरों) में बाँटकर नक्शा व खतौनी अलग कराने की धारा।",
            keywords = "dhara 116 section 116 batwara kura partition"
        )
    )

    fun search(query: String, category: Category = Category.ALL): List<GlossaryTerm> {
        val base = if (category == Category.ALL) terms else terms.filter { it.category == category }
        val q = query.trim()
        if (q.isEmpty()) return base
        return base.mapNotNull { term ->
            val score = HindiMatcher.matchScore(
                q,
                "${term.titleHi} ${term.subtitleEn}",
                "${term.keywords} ${term.simpleMeaningHi}"
            )
            if (score > 0) term to score else null
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}
