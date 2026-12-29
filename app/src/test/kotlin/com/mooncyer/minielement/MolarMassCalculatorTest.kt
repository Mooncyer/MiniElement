package com.mooncyer.minielement

import com.mooncyer.minielement.data.MolarMassCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MolarMassCalculatorTest {
    private val weights = mapOf(
        "H" to 1.008,
        "C" to 12.011,
        "N" to 14.007,
        "O" to 15.999,
        "Na" to 22.990,
        "Al" to 26.982,
        "S" to 32.06,
        "Cl" to 35.45,
        "K" to 39.098,
        "Ca" to 40.078,
        "Fe" to 55.845,
        "Cu" to 63.546,
    )

    @Test
    fun parsesSimpleFormula() {
        val res = MolarMassCalculator.calculate("H2O", weights).getOrThrow()
        assertEquals(18.015, res.totalMass, 0.001)
        assertEquals(2, res.components.size)
        assertEquals(88.81, res.components.first { it.symbol == "O" }.percentage, 0.02)
    }

    @Test
    fun parsesUnicodeSubscriptsAndParentheses() {
        val res = MolarMassCalculator.calculate("Al₂(SO₄)₃", weights).getOrThrow()
        assertEquals(2 * 26.982 + 3 * (32.06 + 4 * 15.999), res.totalMass, 0.002)
        assertEquals(12, res.components.first { it.symbol == "O" }.count)
    }

    @Test
    fun parsesNestedBrackets() {
        val res = MolarMassCalculator.calculate("K₃[Fe(CN)₆]", weights).getOrThrow()
        assertEquals(3 * 39.098 + 55.845 + 6 * (12.011 + 14.007), res.totalMass, 0.002)
    }

    @Test
    fun parsesHydratesWithDotOrMiddleDot() {
        val a = MolarMassCalculator.calculate("CuSO₄·5H₂O", weights).getOrThrow()
        val b = MolarMassCalculator.calculate("CuSO4.5H2O", weights).getOrThrow()
        assertEquals(a.totalMass, b.totalMass, 1e-6)
        assertEquals(63.546 + 32.06 + 4 * 15.999 + 5 * (2 * 1.008 + 15.999), a.totalMass, 0.002)
        assertEquals(10, a.components.first { it.symbol == "H" }.count)
        assertEquals(9, a.components.first { it.symbol == "O" }.count)
    }

    @Test
    fun rejectsMalformedOrUnknownFormulas() {
        assertTrue(MolarMassCalculator.calculate("", weights).isFailure)
        assertTrue(MolarMassCalculator.calculate("   ", weights).isFailure)
        assertTrue(MolarMassCalculator.calculate("Ca(OH", weights).isFailure)
        assertTrue(MolarMassCalculator.calculate("Ca)OH(", weights).isFailure)
        assertTrue(MolarMassCalculator.calculate("Xx2", weights).isFailure)
        assertTrue(MolarMassCalculator.calculate("H2O·", weights).isFailure)
        assertTrue(MolarMassCalculator.calculate("()", weights).isFailure)
    }
}
