package com.upbhulekh.app.data

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Pure offline Uttar Pradesh Stamp Duty & Registration Fee Estimator (2026 rules).
 *
 * Rules modeled:
 *  - Male (पुरुष): 7% Stamp Duty + 1% Registration Fee
 *  - Female (महिला): 6% Stamp Duty on value up to ₹1 Crore (1% rebate capped at ₹1,00,000;
 *    excess above ₹1 Crore charged at 7%) + 1% Registration Fee
 *  - Joint — Male + Female (संयुक्त): 6.5% Stamp Duty + 1% Registration Fee
 *  - Joint — Female + Female (महिला संयुक्त): 6% Stamp Duty (with same ₹1 Cr rebate cap) + 1% Registration Fee
 *
 * Always verify exact payable amount (including municipal/development cesses and
 * exemption slabs) on the official IGRSUP calculator.
 */
object StampDutyCalculator {
    const val OFFICIAL_CALC_URL = "https://igrsup.gov.in/igrsup/stampFeesCalculator"
    const val FEMALE_REBATE_CAP_VALUE = 10_000_000.0 // ₹1 Crore
    const val MAX_FEMALE_REBATE = 100_000.0 // 1% of ₹1 Crore
    const val REGISTRATION_RATE = 0.01

    enum class OwnershipType(val titleHi: String, val rateLabel: String) {
        MALE("पुरुष (Male)", "7% स्टाम्प + 1% पंजीकरण"),
        FEMALE("महिला (Female)", "6% स्टाम्प (₹1 करोड़ तक) + 1% पंजीकरण"),
        JOINT_MALE_FEMALE("संयुक्त — पुरुष + महिला", "6.5% स्टाम्प + 1% पंजीकरण"),
        JOINT_FEMALE_FEMALE("महिला संयुक्त (F + F)", "6% स्टाम्प (₹1 करोड़ तक) + 1% पंजीकरण")
    }

    enum class AreaType(val titleHi: String, val noteHi: String) {
        URBAN(
            "नगरीय (Urban)",
            "नोट: नगर निगम/निकाय क्षेत्रों में स्थानीय सर्कल रेट, विकास शुल्क या विशेष अधिभार अलग हो सकता है।"
        ),
        RURAL(
            "ग्रामीण (Rural)",
            "नोट: ग्रामीण क्षेत्रों में कृषि/आवासीय भूमि का मूल्यांकन DM सर्कल रेट सूची व सड़क की दूरी के अनुसार होता है।"
        )
    }

    data class StampDutyResult(
        val propertyValue: Double,
        val ownershipType: OwnershipType,
        val areaType: AreaType,
        val stampDuty: Double,
        val registrationFee: Double,
        val totalPayable: Double,
        val femaleSavings: Double,
        val effectiveStampRatePct: Double,
        val rebateCappedAtOneCrore: Boolean
    )

    fun parsePositiveAmount(raw: String): Double? {
        val clean = raw.trim().replace(",", "").replace("₹", "").replace(" ", "")
        val v = clean.toDoubleOrNull() ?: return null
        return if (v.isFinite() && v >= 0.0) v else null
    }

    fun valueFromAreaAndRate(area: Double, circleRate: Double): Double =
        if (!area.isFinite() || !circleRate.isFinite() || area <= 0.0 || circleRate <= 0.0) 0.0
        else area * circleRate

    fun calculate(
        propertyValue: Double,
        ownershipType: OwnershipType,
        areaType: AreaType = AreaType.RURAL
    ): StampDutyResult {
        if (!propertyValue.isFinite() || propertyValue <= 0.0) {
            return StampDutyResult(
                propertyValue = 0.0,
                ownershipType = ownershipType,
                areaType = areaType,
                stampDuty = 0.0,
                registrationFee = 0.0,
                totalPayable = 0.0,
                femaleSavings = 0.0,
                effectiveStampRatePct = 0.0,
                rebateCappedAtOneCrore = false
            )
        }

        val maleStampDuty = propertyValue * 0.07
        var rebateCapped = false
        val stampDuty = when (ownershipType) {
            OwnershipType.MALE -> maleStampDuty
            OwnershipType.FEMALE, OwnershipType.JOINT_FEMALE_FEMALE -> {
                if (propertyValue <= FEMALE_REBATE_CAP_VALUE) {
                    propertyValue * 0.06
                } else {
                    rebateCapped = true
                    (FEMALE_REBATE_CAP_VALUE * 0.06) + ((propertyValue - FEMALE_REBATE_CAP_VALUE) * 0.07)
                }
            }
            OwnershipType.JOINT_MALE_FEMALE -> propertyValue * 0.065
        }

        val registrationFee = propertyValue * REGISTRATION_RATE
        val savings = (maleStampDuty - stampDuty).coerceAtLeast(0.0)
        val total = stampDuty + registrationFee
        val effRatePct = (stampDuty / propertyValue) * 100.0

        return StampDutyResult(
            propertyValue = propertyValue,
            ownershipType = ownershipType,
            areaType = areaType,
            stampDuty = stampDuty,
            registrationFee = registrationFee,
            totalPayable = total,
            femaleSavings = savings,
            effectiveStampRatePct = effRatePct,
            rebateCappedAtOneCrore = rebateCapped
        )
    }

    fun formatInr(amount: Double): String {
        val rounded = amount.roundToLong()
        val fmt = NumberFormat.getIntegerInstance(Locale("en", "IN"))
        return "₹${fmt.format(rounded)}"
    }

    fun formatShareSummary(result: StampDutyResult): String = buildString {
        appendLine("UP स्टाम्प ड्यूटी अनुमान (2026 नियम)")
        appendLine("क्षेत्र: ${result.areaType.titleHi}")
        appendLine("स्वामित्व: ${result.ownershipType.titleHi}")
        appendLine("संपत्ति मूल्य: ${formatInr(result.propertyValue)}")
        appendLine("स्टाम्प ड्यूटी (${"%.2f".format(Locale.US, result.effectiveStampRatePct)}%): ${formatInr(result.stampDuty)}")
        appendLine("पंजीकरण शुल्क (1%): ${formatInr(result.registrationFee)}")
        appendLine("कुल देय राशि: ${formatInr(result.totalPayable)}")
        if (result.femaleSavings > 0.0) {
            appendLine("बचत (पुरुष दर की तुलना में): ${formatInr(result.femaleSavings)}")
        }
        if (result.rebateCappedAtOneCrore) {
            appendLine("नोट: महिला 1% छूट पहले ₹1 करोड़ तक ही लागू है (अधिकतम बचत ₹1,00,000)।")
        }
        append("आधिकारिक जांच: $OFFICIAL_CALC_URL • UP Info Hub (Unofficial)")
    }
}
