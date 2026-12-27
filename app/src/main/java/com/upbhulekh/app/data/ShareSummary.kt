package com.upbhulekh.app.data

/**
 * Concise WhatsApp / plain-text share summary formatters for Khatauni,
 * Mandi Rate, and Kisan Weather results. Pure Kotlin for easy unit testing.
 */
object ShareSummary {
    private const val FOOTER = "स्रोत: UP Info Hub (Unofficial)"

    fun formatKhatauni(
        village: String,
        tehsil: String,
        district: String,
        detail: RorDetail
    ): String {
        val totalHa = AppStore.totalAreaOf(detail)
        val bigha = totalHa * AreaConverter.BIGHA_PRECISE_PER_HECTARE
        val ownerNames = detail.owners.take(6).joinToString(", ") { it.name.trim() }
            .ifBlank { "उपलब्ध नहीं" }
        val extraOwners = if (detail.owners.size > 6) " (+${detail.owners.size - 6} अन्य)" else ""
        val chargeStatus = if (detail.chargeTexts.isEmpty()) "कोई नहीं" else "${detail.chargeTexts.size} प्रविष्टि"
        val caseStatus = if (detail.pendingCaseTexts.isEmpty()) "कोई नहीं" else "${detail.pendingCaseTexts.size} वाद"

        return buildString {
            appendLine("खतौनी सारांश (अप्रमाणित)")
            appendLine("ग्राम: $village | तहसील: $tehsil | जिला: $district")
            appendLine("खाता संख्या: ${detail.khata} | गाटा संख्या: ${detail.khasras.size}")
            appendLine("खातेदार: $ownerNames$extraOwners")
            appendLine("कुल क्षेत्रफल: %.6f हे. (लगभग %.3f बीघा)".format(totalHa, bigha))
            appendLine("बंधक/भार: $chargeStatus | विचाराधीन वाद: $caseStatus")
            append(FOOTER)
        }
    }

    fun formatMandiRate(record: MandiRecord, updatedDate: String = ""): String {
        val dateText = updatedDate.ifBlank { record.arrivalDate }.ifBlank { "आज" }
        return buildString {
            appendLine("मंडी भाव अपडेट")
            appendLine("फसल: ${record.commodity}${if (record.variety.isNotBlank() && !record.variety.equals("Other", true)) " (${record.variety})" else ""}")
            appendLine("मंडी: ${record.market}, ${record.district}")
            appendLine("न्यूनतम: ₹${record.minPrice} | मॉडल: ₹${record.modalPrice} | अधिकतम: ₹${record.maxPrice} / क्विंटल")
            appendLine("तिथि: $dateText")
            append(FOOTER)
        }
    }

    fun formatWeather(res: WeatherResult): String = buildString {
        appendLine("किसान मौसम — ${res.district.hindi}")
        appendLine("अभी: ${res.temp}°C • ${WeatherApi.weatherLabelHi(res.code)}")
        appendLine("नमी: ${res.humidity}% | हवा: ${res.windKmh} km/h | वर्षा: ${res.precipitation} mm")
        val nextDays = res.days.take(3)
        if (nextDays.isNotEmpty()) {
            appendLine("अगले ${nextDays.size} दिन:")
            nextDays.forEach { d ->
                appendLine("• ${d.date}: ${d.maxTemp}°/${d.minTemp}°C, बारिश ${d.rainProb}%")
            }
        }
        append(FOOTER)
    }
}
