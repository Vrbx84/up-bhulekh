package com.upbhulekh.app

import com.upbhulekh.app.data.StampDutyCalculator
import com.upbhulekh.app.data.StampDutyCalculator.AreaType
import com.upbhulekh.app.data.StampDutyCalculator.OwnershipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StampDutyCalculatorTest {

    @Test
    fun maleRateIs7PercentStampPlus1PercentReg() {
        val res = StampDutyCalculator.calculate(1_000_000.0, OwnershipType.MALE, AreaType.URBAN)
        assertEquals(70_000.0, res.stampDuty, 0.01)
        assertEquals(10_000.0, res.registrationFee, 0.01)
        assertEquals(80_000.0, res.totalPayable, 0.01)
        assertEquals(0.0, res.femaleSavings, 0.01)
        assertFalse(res.rebateCappedAtOneCrore)
    }

    @Test
    fun femaleRateUpToOneCroreGetsFullOnePercentRebate() {
        val res = StampDutyCalculator.calculate(10_000_000.0, OwnershipType.FEMALE, AreaType.RURAL)
        assertEquals(600_000.0, res.stampDuty, 0.01)
        assertEquals(100_000.0, res.registrationFee, 0.01)
        assertEquals(700_000.0, res.totalPayable, 0.01)
        assertEquals(100_000.0, res.femaleSavings, 0.01)
        assertFalse(res.rebateCappedAtOneCrore)
    }

    @Test
    fun femaleRateAboveOneCroreCapsRebateAtOneLakh() {
        // ₹2 Crore: 6% on first ₹1 Cr (6L) + 7% on next ₹1 Cr (7L) = 13L stamp, 2L reg = 15L total
        val res = StampDutyCalculator.calculate(20_000_000.0, OwnershipType.FEMALE, AreaType.URBAN)
        assertEquals(1_300_000.0, res.stampDuty, 0.01)
        assertEquals(200_000.0, res.registrationFee, 0.01)
        assertEquals(1_500_000.0, res.totalPayable, 0.01)
        assertEquals(100_000.0, res.femaleSavings, 0.01)
        assertTrue(res.rebateCappedAtOneCrore)
        assertEquals(6.5, res.effectiveStampRatePct, 0.001)
    }

    @Test
    fun jointMaleFemaleIs6Point5PercentPlus1Percent() {
        val res = StampDutyCalculator.calculate(2_000_000.0, OwnershipType.JOINT_MALE_FEMALE)
        assertEquals(130_000.0, res.stampDuty, 0.01)
        assertEquals(20_000.0, res.registrationFee, 0.01)
        assertEquals(150_000.0, res.totalPayable, 0.01)
        assertEquals(10_000.0, res.femaleSavings, 0.01)
    }

    @Test
    fun jointFemaleFemaleMatchesFemaleRateAndCap() {
        val underCap = StampDutyCalculator.calculate(5_000_000.0, OwnershipType.JOINT_FEMALE_FEMALE)
        assertEquals(300_000.0, underCap.stampDuty, 0.01)
        assertEquals(50_000.0, underCap.registrationFee, 0.01)
        assertEquals(50_000.0, underCap.femaleSavings, 0.01)

        val overCap = StampDutyCalculator.calculate(15_000_000.0, OwnershipType.JOINT_FEMALE_FEMALE)
        assertEquals(950_000.0, overCap.stampDuty, 0.01)
        assertEquals(100_000.0, overCap.femaleSavings, 0.01)
        assertTrue(overCap.rebateCappedAtOneCrore)
    }

    @Test
    fun zeroAndNegativeInputsReturnZeroes() {
        val zero = StampDutyCalculator.calculate(0.0, OwnershipType.FEMALE)
        assertEquals(0.0, zero.totalPayable, 0.001)
        assertEquals(0.0, zero.femaleSavings, 0.001)

        val neg = StampDutyCalculator.calculate(-500_000.0, OwnershipType.MALE)
        assertEquals(0.0, neg.totalPayable, 0.001)
        assertEquals(0.0, neg.stampDuty, 0.001)

        assertEquals(0.0, StampDutyCalculator.valueFromAreaAndRate(-10.0, 5000.0), 0.001)
        assertEquals(500_000.0, StampDutyCalculator.valueFromAreaAndRate(100.0, 5000.0), 0.001)
        assertEquals(1_500_000.0, StampDutyCalculator.parsePositiveAmount("₹15,00,000")!!, 0.01)
    }
}
