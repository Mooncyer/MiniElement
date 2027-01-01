package com.mooncyer.minielement

import com.mooncyer.minielement.data.ChemistryRepository
import com.mooncyer.minielement.data.ConstantItem
import com.mooncyer.minielement.data.ElementCategory
import com.mooncyer.minielement.data.ElementItem
import com.mooncyer.minielement.data.EquationItem
import com.mooncyer.minielement.data.FlameTestItem
import com.mooncyer.minielement.data.IndicatorItem
import com.mooncyer.minielement.data.IonLabel
import com.mooncyer.minielement.data.IonMethod
import com.mooncyer.minielement.data.IonTestItem
import com.mooncyer.minielement.data.MatterState
import com.mooncyer.minielement.data.OrganicGroupItem
import com.mooncyer.minielement.data.ReactivityItem
import com.mooncyer.minielement.data.ReferenceData
import com.mooncyer.minielement.data.SolubilityData
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChemistryDataIntegrityTest {
    private fun dataText(name: String): String {
        val file = listOf(File("src/data/$name"), File("app/src/data/$name")).firstOrNull { it.isFile }
            ?: error("Could not locate source data $name from ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    private fun packedChemBytes(): ByteArray {
        val file = listOf(
            File("build/generated/s-assets/c.bin"),
            File("app/build/generated/s-assets/c.bin"),
        ).firstOrNull { it.isFile }
            ?: error("Could not locate generated c.bin from ${File(".").absolutePath}")
        return file.readBytes()
    }

    @Test
    fun all118ElementsHaveValidCoordsShellsAndBilingualContent() {
        val elements = parseElements(dataText("elements.json"))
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
        val equations = parseEquations(dataText("equations.json"))
        val ions = parseIons(dataText("ions.json"))
        val organic = parseOrganic(dataText("organic.json"))
        val ref = parseReference(dataText("reference.json"))

        assertTrue("Expected >= 300 equations, got ${equations.size}", equations.size >= 300)
        assertTrue("Expected >= 25 ions", ions.size >= 25)
        assertTrue("Expected >= 20 organic groups, got ${organic.size}", organic.size >= 20)

        val validElements = parseElements(dataText("elements.json")).map { it.symbol }.toSet()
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
            for (sym in eq.elements) assertTrue("Unknown element '$sym' in ${eq.id}", sym in validElements)
            for (oid in eq.organicGroups) {
                assertTrue("Unknown organicGroup '$oid' in ${eq.id}", oid in validOrganic)
                linkedOrganicCounts[oid] = (linkedOrganicCounts[oid] ?: 0) + 1
            }
        }
        for (og in organic) {
            assertTrue("Organic group '${og.id}' should link to >= 1 equation", (linkedOrganicCounts[og.id] ?: 0) >= 1)
        }
        val textbooks = equations.map { it.textbookZh }.toSet()
        assertEquals(
            setOf("人教版九上", "人教版九下", "人教版必修1", "人教版必修2", "人教版选必1", "人教版选必2", "人教版选必3"),
            textbooks,
        )
        assertTrue(equations.first { it.id == "bp4" }.equation.contains("C₆H₁₁O₇NH₄"))
        assertEquals("FeCl₂ + K₃[Fe(CN)₆] = KFe[Fe(CN)₆]↓ + 2KCl", equations.first { it.id == "fe18" }.equation)
        assertTrue(equations.first { it.id == "ae8" }.equation.contains("2NaOH"))
        assertTrue(equations.first { it.id == "cb5" }.equation.contains("4Ag↓"))

        val so4 = ions.first { it.id == "so4_2minus" }
        assertFalse(so4.methods.any { it.equation.contains("NO₂") || it.equation.contains("Cu") })

        assertEquals(ref.solubility.cations.size, ref.solubility.matrix.size)
        for (cat in ref.solubility.cations) {
            assertEquals(ref.solubility.anions.size, ref.solubility.matrix[cat.id]?.size)
        }
        assertTrue(ref.reactivity.size >= 15)
        assertTrue(ref.indicators.size >= 5)
        assertTrue(ref.flameTests.size >= 10)
        assertTrue(ref.constants.size >= 10)
    }

    @Test
    fun packedLzmaBinaryRoundTripsLosslesslyAgainstSourceJson() {
        val jsonEls = parseElements(dataText("elements.json"))
        val jsonEqs = parseEquations(dataText("equations.json"))
        val jsonIons = parseIons(dataText("ions.json"))
        val jsonOrgs = parseOrganic(dataText("organic.json"))
        val jsonRef = parseReference(dataText("reference.json"))

        val decoded = ChemistryRepository.decode(packedChemBytes())
        assertDeepEquals("elements", jsonEls, decoded.elements)
        assertDeepEquals("equations", jsonEqs, decoded.equations)
        assertDeepEquals("ions", jsonIons, decoded.ions)
        assertDeepEquals("organicGroups", jsonOrgs, decoded.organicGroups)
        assertDeepEquals("reference", jsonRef, decoded.reference)
    }

    private fun assertDeepEquals(path: String, expected: Any?, actual: Any?) {
        if (expected === actual) return
        if (expected == null || actual == null) {
            assertEquals(path, expected, actual)
            return
        }
        when {
            expected is IntArray && actual is IntArray -> assertArrayEquals(path, expected, actual)
            expected is List<*> && actual is List<*> -> {
                assertEquals("$path.size", expected.size, actual.size)
                for (i in expected.indices) assertDeepEquals("$path[$i]", expected[i], actual[i])
            }
            expected is Map<*, *> && actual is Map<*, *> -> {
                assertEquals("$path.keys", expected.keys, actual.keys)
                for (k in expected.keys) assertDeepEquals("$path[$k]", expected[k], actual[k])
            }
            expected.javaClass.name.startsWith("com.mooncyer.minielement.data.") && !expected.javaClass.isEnum -> {
                assertEquals("$path.class", expected.javaClass, actual.javaClass)
                for (field in expected.javaClass.declaredFields) {
                    if (java.lang.reflect.Modifier.isStatic(field.modifiers)) continue
                    field.isAccessible = true
                    assertDeepEquals("$path.${field.name}", field.get(expected), field.get(actual))
                }
            }
            else -> assertEquals(path, expected, actual)
        }
    }

    private fun parseElements(json: String): List<ElementItem> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val sh = o.getJSONArray("shells")
            ElementItem(
                z = o.getInt("z"), symbol = o.getString("symbol"), zh = o.getString("zh"), pinyin = o.getString("pinyin"),
                en = o.getString("en"), mass = o.getString("mass"), massValue = o.getDouble("massValue"),
                neutrons = o.getInt("neutrons"), category = ElementCategory.fromKey(o.getString("category")),
                state = MatterState.fromKey(o.getString("state")), period = o.getInt("period"), group = o.getInt("group"),
                groupLabel = o.getString("groupLabel"), block = o.getString("block"), row = o.getInt("row"), col = o.getInt("col"),
                shells = IntArray(sh.length()) { sh.getInt(it) }, configFull = o.getString("configFull"),
                configShort = o.getString("configShort"), density = o.getString("density"), meltingPoint = o.getString("meltingPoint"),
                boilingPoint = o.getString("boilingPoint"), electronegativity = o.getString("electronegativity"),
                ionizationEv = o.getString("ionizationEv"), atomicRadiusPm = o.getString("atomicRadiusPm"),
                covalentRadiusPm = o.getString("covalentRadiusPm"), oxidationStates = o.getString("oxidationStates"),
                radioactive = o.getBoolean("radioactive"), halfLife = o.getString("halfLife"), magnetism = o.getString("magnetism"),
                conductivity = o.getString("conductivity"), discovered = o.getString("discovered"), colorZh = o.getString("colorZh"),
                colorEn = o.getString("colorEn"), summaryZh = o.getString("summaryZh"), summaryEn = o.getString("summaryEn"),
            )
        }
    }

    private fun parseEquations(json: String): List<EquationItem> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val elArr = o.getJSONArray("elements")
            val orgArr = o.optJSONArray("organicGroups")
            EquationItem(
                id = o.getString("id"), domain = o.optString("domain", "inorganic"), stage = o.optString("stage", "senior"),
                textbookZh = o.optString("textbookZh", ""), textbookEn = o.optString("textbookEn", ""),
                groupId = o.getString("groupId"), groupZh = o.getString("groupZh"), groupEn = o.getString("groupEn"),
                titleZh = o.getString("titleZh"), titleEn = o.getString("titleEn"), equation = o.getString("equation"),
                ionicEquation = o.getString("ionicEquation"), conditionsZh = o.getString("conditionsZh"),
                conditionsEn = o.getString("conditionsEn"), phenomenonZh = o.getString("phenomenonZh"),
                phenomenonEn = o.getString("phenomenonEn"), typeZh = o.getString("typeZh"), typeEn = o.getString("typeEn"),
                elements = List(elArr.length()) { elArr.getString(it) },
                organicGroups = if (orgArr != null) List(orgArr.length()) { orgArr.getString(it) } else emptyList(),
            )
        }
    }

    private fun parseIons(json: String): List<IonTestItem> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val mArr = o.getJSONArray("methods")
            IonTestItem(
                id = o.getString("id"), ion = o.getString("ion"), nameZh = o.getString("nameZh"), nameEn = o.getString("nameEn"),
                isCation = o.getString("kind") == "cation", flameZh = o.getString("flameZh"), flameEn = o.getString("flameEn"),
                methods = List(mArr.length()) { j ->
                    val m = mArr.getJSONObject(j)
                    IonMethod(
                        m.getString("titleZh"), m.getString("titleEn"), m.getString("reagentZh"), m.getString("reagentEn"),
                        m.getString("observationZh"), m.getString("observationEn"), m.getString("equation"),
                        m.getString("noteZh"), m.getString("noteEn"),
                    )
                },
            )
        }
    }

    private fun parseOrganic(json: String): List<OrganicGroupItem> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            OrganicGroupItem(
                o.getString("id"), o.getString("nameZh"), o.getString("nameEn"), o.getString("formula"),
                o.getString("structure"), o.getString("groupMass"), o.getString("example"),
                o.getString("polarityZh"), o.getString("polarityEn"), o.getString("solubilityZh"), o.getString("solubilityEn"),
                o.getString("reactionsZh"), o.getString("reactionsEn"), o.getString("testZh"), o.getString("testEn"),
                o.getString("usesZh"), o.getString("usesEn"), o.getString("hazardsZh"), o.getString("hazardsEn"),
            )
        }
    }

    private fun parseReference(json: String): ReferenceData {
        val root = JSONObject(json)
        val solObj = root.getJSONObject("solubility")
        val cations = parseLabels(solObj.getJSONArray("cations"))
        val anions = parseLabels(solObj.getJSONArray("anions"))
        val matObj = solObj.getJSONObject("matrix")
        val matrix = LinkedHashMap<String, List<String>>()
        for (c in cations) {
            val row = matObj.getJSONArray(c.id)
            matrix[c.id] = List(row.length()) { row.getString(it) }
        }
        val react = root.getJSONArray("reactivity")
        val ind = root.getJSONArray("indicators")
        val fl = root.getJSONArray("flameTests")
        val ct = root.getJSONArray("constants")
        return ReferenceData(
            solubility = SolubilityData(cations, anions, matrix),
            reactivity = List(react.length()) { i ->
                val o = react.getJSONObject(i)
                ReactivityItem(o.getString("symbol"), o.getString("zh"), o.getString("en"), o.getString("tier"), o.getString("noteZh"), o.getString("noteEn"))
            },
            indicators = List(ind.length()) { i ->
                val o = ind.getJSONObject(i)
                IndicatorItem(
                    o.getString("nameZh"), o.getString("nameEn"), o.getString("range"),
                    o.getString("acidZh"), o.getString("acidEn"), o.getString("midZh"), o.getString("midEn"),
                    o.getString("baseZh"), o.getString("baseEn"),
                    parseHex(o.getString("acidColor")), parseHex(o.getString("baseColor")),
                )
            },
            flameTests = List(fl.length()) { i ->
                val o = fl.getJSONObject(i)
                FlameTestItem(o.getString("symbol"), o.getString("ion"), o.getString("zh"), o.getString("en"), o.getString("colorZh"), o.getString("colorEn"), parseHex(o.getString("hex")))
            },
            constants = List(ct.length()) { i ->
                val o = ct.getJSONObject(i)
                ConstantItem(o.getString("symbol"), o.getString("nameZh"), o.getString("nameEn"), o.getString("value"))
            },
        )
    }

    private fun parseLabels(arr: JSONArray): List<IonLabel> =
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            IonLabel(o.getString("id"), o.getString("label"), o.getString("nameZh"), o.getString("nameEn"))
        }

    private fun parseHex(hex: String): Int = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()
}
