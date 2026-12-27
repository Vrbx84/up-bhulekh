package com.upbhulekh.app.data

/**
 * Pure hectare-based land area conversion helpers for UP land records.
 * UP Bigha varies by district/region; 3.95369 is the standard approximate
 * factor (1 hectare = 2.47105 acres ≈ 3.95369 UP pucca bigha).
 */
object AreaConverter {
    const val SQM_PER_HECTARE = 10_000.0
    const val ACRES_PER_HECTARE = 2.47105
    const val BIGHA_PER_HECTARE = 3.95
    const val BIGHA_PRECISE_PER_HECTARE = 3.95369
    const val BISWA_PER_BIGHA = 20.0
    const val SQFT_PER_HECTARE = 107_639.0

    data class Result(
        val hectares: Double,
        val sqMeters: Double,
        val acres: Double,
        val bigha: Double,
        val sqFeet: Double
    )

    fun convert(hectares: Double): Result = Result(
        hectares = hectares,
        sqMeters = hectares * SQM_PER_HECTARE,
        acres = hectares * ACRES_PER_HECTARE,
        bigha = hectares * BIGHA_PER_HECTARE,
        sqFeet = hectares * SQFT_PER_HECTARE
    )

    fun parseHectare(input: String): Double? =
        input.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
}
