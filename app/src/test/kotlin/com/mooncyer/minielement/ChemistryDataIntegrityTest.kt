package com.mooncyer.minielement

import com.mooncyer.minielement.data.ChemistryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChemistryDataIntegrityTest {
    private fun assetText(name: String): String {
        val candidates = listOf(
            File("src/main/assets/data/$name"),
            File("app/src/main/assets/data/$name"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate asset $name from ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun all118ElementsHaveValidCoordsShellsAndBilingualContent() {
        val elements = ChemistryRepository.parseElements(assetText("elements.json"))
        assertEquals(118, elements.size)
        val seenZ = HashSet<Int>()
        val seenSymbols = HashSet<String>()
        val seenGrid = HashSet<Pair<Int, Int>>()

        for (e in elements) {
            assertTrue("Dup Z ${e.z}", seenZ.add(e.z))
            assertTrue("Dup symbol ${e.symbol}", seenSymbols.add(e.symbol))
            assertTrue("Grid collision at ${e.row},${e.col}", seenGrid.add(e.row to e.col))
            assertTrue("Shells contain 0 for ${e.symbol}", e.shells.all { it > 0 })
            assertEquals("Shell sum mismatch for ${e.symbol}", e.z, e.shells.sum())
            assertTrue("Missing Chinese name for ${e.z}", e.zh.isNotBlank())
            assertTrue("Missing English name for ${e.z}", e.en.isNotBlank())
            assertTrue("Missing pinyin for ${e.z}", e.pinyin.isNotBlank())
            assertTrue("Missing summaryZh for ${e.z}", e.summaryZh.length >= 20)
            assertTrue("Missing summaryEn for ${e.z}", e.summaryEn.length >= 20)
            assertTrue("Non-positive massValue for ${e.z}", e.massValue > 0.0)
        }
        assertEquals((1..118).toSet(), seenZ)

        // Regression checks for known bugs in the discontinued original APK:
        val cd = elements.first { it.z == 48 }
        assertEquals("1.69", cd.electronegativity)
        val pm = elements.first { it.z == 61 }
        assertEquals("钷", pm.zh)
        val pd = elements.first { it.z == 46 }
        assertEquals(listOf(2, 8, 18, 18), pd.shells.toList())
        val lead = elements.first { it.z == 82 }
        assertEquals("1749°C", lead.boilingPoint)
        val iodine = elements.first { it.z == 53 }
        assertEquals("113.7°C", iodine.meltingPoint)
    }

    @Test
    fun equationsIonsOrganicAndReferenceParseCleanly() {
        val equations = ChemistryRepository.parseEquations(assetText("equations.json"))
        val ions = ChemistryRepository.parseIons(assetText("ions.json"))
        val organic = ChemistryRepository.parseOrganic(assetText("organic.json"))
        val ref = ChemistryRepository.parseReference(assetText("reference.json"))

        assertTrue("Expected >= 70 equations", equations.size >= 70)
        assertTrue("Expected >= 25 ions", ions.size >= 25)
        assertTrue("Expected >= 16 organic groups", organic.size >= 16)

        // Regression check: SO4^2- must never contain the bogus NO3- Cu+H2SO4 equation.
        val so4 = ions.first { it.id == "so4_2minus" }
        assertFalse(so4.methods.any { it.equation.contains("NO₂") || it.equation.contains("Cu") })

        // Solubility matrix must cover every cation x anion pair.
        assertEquals(ref.solubility.cations.size, ref.solubility.matrix.size)
        for (cat in ref.solubility.cations) {
            val row = ref.solubility.matrix[cat.id]
            assertEquals(ref.solubility.anions.size, row?.size)
        }
        assertTrue(ref.reactivity.size >= 15)
        assertTrue(ref.indicators.size >= 5)
        assertTrue(ref.flameTests.size >= 10)
        assertTrue(ref.constants.size >= 10)
    }
}
