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

        assertTrue("Expected >= 300 equations, got ${equations.size}", equations.size >= 300)
        assertTrue("Expected >= 25 ions", ions.size >= 25)
        assertTrue("Expected >= 20 organic groups, got ${organic.size}", organic.size >= 20)

        val validElements = ChemistryRepository.parseElements(assetText("elements.json")).map { it.symbol }.toSet()
        val validOrganic = organic.map { it.id }.toSet()
        val validDomains = setOf("inorganic", "principle", "organic")
        val validStages = setOf("junior", "senior")
        val seenIds = HashSet<String>()
        val linkedOrganicCounts = HashMap<String, Int>()

        for (eq in equations) {
            assertTrue("Duplicate equation id ${eq.id}", seenIds.add(eq.id))
            assertTrue("Invalid domain ${eq.domain} for ${eq.id}", eq.domain in validDomains)
            assertTrue("Invalid stage ${eq.stage} for ${eq.id}", eq.stage in validStages)
            assertTrue("Missing textbookZh for ${eq.id}", eq.textbookZh.isNotBlank())
            assertTrue("Missing textbookEn for ${eq.id}", eq.textbookEn.isNotBlank())
            assertTrue("Missing elements for ${eq.id}", eq.elements.isNotEmpty())
            for (sym in eq.elements) {
                assertTrue("Unknown element '$sym' in ${eq.id}", sym in validElements)
            }
            for (oid in eq.organicGroups) {
                assertTrue("Unknown organicGroup '$oid' in ${eq.id}", oid in validOrganic)
                linkedOrganicCounts[oid] = (linkedOrganicCounts[oid] ?: 0) + 1
            }
        }
        for (og in organic) {
            val count = linkedOrganicCounts[og.id] ?: 0
            assertTrue("Organic group '${og.id}' should link to >= 1 equation", count >= 1)
        }
        // All 7 PEP textbooks (9A, 9B, Book 1/2, Sel. 1/2/3) must be represented.
        val textbooks = equations.map { it.textbookZh }.toSet()
        assertEquals(
            setOf("人教版九上", "人教版九下", "人教版必修1", "人教版必修2", "人教版选必1", "人教版选必2", "人教版选必3"),
            textbooks,
        )
        // Regression checks on stoichiometry-corrected entries.
        assertTrue(equations.first { it.id == "bp4" }.equation.contains("C₆H₁₁O₇NH₄"))
        assertEquals("FeCl₂ + K₃[Fe(CN)₆] = KFe[Fe(CN)₆]↓ + 2KCl", equations.first { it.id == "fe18" }.equation)
        assertTrue(equations.first { it.id == "ae8" }.equation.contains("2NaOH"))
        assertTrue(equations.first { it.id == "cb5" }.equation.contains("4Ag↓"))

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
