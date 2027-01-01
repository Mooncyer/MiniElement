package com.mooncyer.minielement.data

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class ChemistryRepository private constructor(
    val elements: List<ElementItem>,
    val equations: List<EquationItem>,
    val ions: List<IonTestItem>,
    val organicGroups: List<OrganicGroupItem>,
    val reference: ReferenceData,
) {
    val elementsByNumber: Map<Int, ElementItem> = elements.associateBy { it.z }
    val elementsBySymbol: Map<String, ElementItem> = elements.associateBy { it.symbol }
    val atomicWeightsBySymbol: Map<String, Double> = elements.associate { it.symbol to it.massValue }
    val organicGroupsById: Map<String, OrganicGroupItem> = organicGroups.associateBy { it.id }
    val equationGroups: List<Triple<String, String, String>> = equations
        .distinctBy { it.groupId }
        .map { Triple(it.groupId, it.groupZh, it.groupEn) }
    val equationTextbooks: List<Pair<String, String>> = equations
        .distinctBy { it.textbookZh }
        .map { it.textbookZh to it.textbookEn }
        .sortedBy { (tbZh, _) -> TEXTBOOK_ORDER.indexOf(tbZh).let { if (it < 0) 99 else it } }

    fun equationsForElement(symbol: String): List<EquationItem> =
        equations.filter { symbol in it.elements }

    fun equationsForOrganicGroup(groupId: String): List<EquationItem> =
        equations.filter { groupId in it.organicGroups }

    fun equationsForDomain(domain: String): List<EquationItem> = when (domain) {
        "junior" -> equations.filter { it.stage == "junior" }
        "inorganic", "principle", "organic" -> equations.filter { it.domain == domain }
        else -> equations
    }

    fun equationGroupsForDomain(domain: String): List<Triple<String, String, String>> =
        equationsForDomain(domain)
            .distinctBy { it.groupId }
            .map { Triple(it.groupId, it.groupZh, it.groupEn) }

    fun search(rawQuery: String): SearchResults {
        val q = normalizeQuery(rawQuery)
        if (q.isEmpty()) {
            return SearchResults(emptyList(), emptyList(), emptyList(), emptyList())
        }
        val matchedElements = elements.filter { e ->
            e.z.toString() == q ||
                e.symbol.lowercase(Locale.ROOT).contains(q) ||
                e.en.lowercase(Locale.ROOT).contains(q) ||
                e.zh.contains(q) ||
                stripDiacritics(e.pinyin).lowercase(Locale.ROOT).contains(q) ||
                e.category.key.contains(q)
        }.sortedBy { e ->
            when {
                e.z.toString() == q -> 0
                e.symbol.lowercase(Locale.ROOT) == q -> 1
                e.zh == q || e.en.lowercase(Locale.ROOT) == q -> 2
                e.symbol.lowercase(Locale.ROOT).startsWith(q) -> 3
                e.en.lowercase(Locale.ROOT).startsWith(q) -> 4
                else -> 5
            }
        }
        val deepMatch = q.length >= 2 || q.any { it.code > 127 }
        val matchedEquations = equations.filter { eq ->
            eq.titleZh.lowercase(Locale.ROOT).contains(q) ||
                eq.titleEn.lowercase(Locale.ROOT).contains(q) ||
                normalizeFormulaForSearch(eq.equation).contains(q) ||
                normalizeFormulaForSearch(eq.ionicEquation).contains(q) ||
                eq.groupZh.contains(q) ||
                eq.groupEn.lowercase(Locale.ROOT).contains(q) ||
                eq.textbookZh.contains(q) ||
                eq.textbookEn.lowercase(Locale.ROOT).contains(q) ||
                (deepMatch && (
                    eq.typeZh.contains(q) ||
                        eq.typeEn.lowercase(Locale.ROOT).contains(q) ||
                        eq.phenomenonZh.contains(q) ||
                        eq.phenomenonEn.lowercase(Locale.ROOT).contains(q) ||
                        eq.organicGroups.any { oid ->
                            val og = organicGroupsById[oid]
                            og != null && (
                                og.nameZh.contains(q) ||
                                    og.nameEn.lowercase(Locale.ROOT).contains(q) ||
                                    normalizeFormulaForSearch(og.formula).contains(q)
                                )
                        }
                    ))
        }
        val matchedIons = ions.filter { ion ->
            normalizeFormulaForSearch(ion.ion).contains(q) ||
                ion.nameZh.contains(q) ||
                ion.nameEn.lowercase(Locale.ROOT).contains(q)
        }
        val matchedOrganic = organicGroups.filter { org ->
            normalizeFormulaForSearch(org.formula).contains(q) ||
                normalizeFormulaForSearch(org.structure).contains(q) ||
                org.nameZh.contains(q) ||
                org.nameEn.lowercase(Locale.ROOT).contains(q) ||
                org.example.lowercase(Locale.ROOT).contains(q)
        }
        return SearchResults(matchedElements, matchedEquations, matchedIons, matchedOrganic)
    }

    private fun normalizeQuery(input: String): String =
        normalizeFormulaForSearch(input.trim())

    private fun normalizeFormulaForSearch(input: String): String =
        input
            .replace('₀', '0').replace('₁', '1').replace('₂', '2').replace('₃', '3').replace('₄', '4')
            .replace('₅', '5').replace('₆', '6').replace('₇', '7').replace('₈', '8').replace('₉', '9')
            .replace('⁰', '0').replace('¹', '1').replace('²', '2').replace('³', '3').replace('⁴', '4')
            .replace('⁵', '5').replace('⁶', '6').replace('⁷', '7').replace('⁸', '8').replace('⁹', '9')
            .replace('⁺', '+').replace('⁻', '-')
            .lowercase(Locale.ROOT)

    private fun stripDiacritics(input: String): String =
        buildString(input.length) {
            for (ch in input) {
                append(
                    when (ch) {
                        'ā', 'á', 'ǎ', 'à' -> 'a'
                        'ē', 'é', 'ě', 'è' -> 'e'
                        'ī', 'í', 'ǐ', 'ì' -> 'i'
                        'ō', 'ó', 'ǒ', 'ò' -> 'o'
                        'ū', 'ú', 'ǔ', 'ù' -> 'u'
                        'ǖ', 'ǘ', 'ǚ', 'ǜ', 'ü' -> 'v'
                        else -> ch
                    }
                )
            }
        }

    companion object {
        private val TEXTBOOK_ORDER = listOf(
            "人教版九上",
            "人教版九下",
            "人教版必修1",
            "人教版必修2",
            "人教版选必1",
            "人教版选必2",
            "人教版选必3",
        )

        @Volatile
        private var cached: ChemistryRepository? = null

        fun clearCache() {
            synchronized(this) {
                cached = null
            }
        }

        fun load(assets: AssetManager): ChemistryRepository {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val repo = ChemistryRepository(
                    elements = parseElements(readAsset(assets, "data/elements.json")),
                    equations = parseEquations(readAsset(assets, "data/equations.json")),
                    ions = parseIons(readAsset(assets, "data/ions.json")),
                    organicGroups = parseOrganic(readAsset(assets, "data/organic.json")),
                    reference = parseReference(readAsset(assets, "data/reference.json")),
                )
                cached = repo
                return repo
            }
        }

        private fun readAsset(assets: AssetManager, path: String): String =
            assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

        internal fun parseElements(json: String): List<ElementItem> {
            val arr = JSONArray(json)
            val list = ArrayList<ElementItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val shellArr = o.getJSONArray("shells")
                val shells = IntArray(shellArr.length()) { idx -> shellArr.getInt(idx) }
                list.add(
                    ElementItem(
                        z = o.getInt("z"),
                        symbol = o.getString("symbol"),
                        zh = o.getString("zh"),
                        pinyin = o.getString("pinyin"),
                        en = o.getString("en"),
                        mass = o.getString("mass"),
                        massValue = o.getDouble("massValue"),
                        neutrons = o.getInt("neutrons"),
                        category = ElementCategory.fromKey(o.getString("category")),
                        state = MatterState.fromKey(o.getString("state")),
                        period = o.getInt("period"),
                        group = o.getInt("group"),
                        groupLabel = o.getString("groupLabel"),
                        block = o.getString("block"),
                        row = o.getInt("row"),
                        col = o.getInt("col"),
                        shells = shells,
                        configFull = o.getString("configFull"),
                        configShort = o.getString("configShort"),
                        density = o.getString("density"),
                        meltingPoint = o.getString("meltingPoint"),
                        boilingPoint = o.getString("boilingPoint"),
                        electronegativity = o.getString("electronegativity"),
                        ionizationEv = o.getString("ionizationEv"),
                        atomicRadiusPm = o.getString("atomicRadiusPm"),
                        covalentRadiusPm = o.getString("covalentRadiusPm"),
                        oxidationStates = o.getString("oxidationStates"),
                        radioactive = o.getBoolean("radioactive"),
                        halfLife = o.getString("halfLife"),
                        magnetism = o.getString("magnetism"),
                        conductivity = o.getString("conductivity"),
                        discovered = o.getString("discovered"),
                        colorZh = o.getString("colorZh"),
                        colorEn = o.getString("colorEn"),
                        summaryZh = o.getString("summaryZh"),
                        summaryEn = o.getString("summaryEn"),
                    )
                )
            }
            return list
        }

        internal fun parseEquations(json: String): List<EquationItem> {
            val arr = JSONArray(json)
            val list = ArrayList<EquationItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val elArr = o.getJSONArray("elements")
                val els = ArrayList<String>(elArr.length())
                for (j in 0 until elArr.length()) els.add(elArr.getString(j))
                val orgArr = o.optJSONArray("organicGroups")
                val orgIds = if (orgArr != null) {
                    ArrayList<String>(orgArr.length()).also { out ->
                        for (j in 0 until orgArr.length()) out.add(orgArr.getString(j))
                    }
                } else {
                    emptyList()
                }
                list.add(
                    EquationItem(
                        id = o.getString("id"),
                        domain = o.optString("domain", "inorganic"),
                        stage = o.optString("stage", "senior"),
                        textbookZh = o.optString("textbookZh", ""),
                        textbookEn = o.optString("textbookEn", ""),
                        groupId = o.getString("groupId"),
                        groupZh = o.getString("groupZh"),
                        groupEn = o.getString("groupEn"),
                        titleZh = o.getString("titleZh"),
                        titleEn = o.getString("titleEn"),
                        equation = o.getString("equation"),
                        ionicEquation = o.getString("ionicEquation"),
                        conditionsZh = o.getString("conditionsZh"),
                        conditionsEn = o.getString("conditionsEn"),
                        phenomenonZh = o.getString("phenomenonZh"),
                        phenomenonEn = o.getString("phenomenonEn"),
                        typeZh = o.getString("typeZh"),
                        typeEn = o.getString("typeEn"),
                        elements = els,
                        organicGroups = orgIds,
                    )
                )
            }
            return list
        }

        internal fun parseIons(json: String): List<IonTestItem> {
            val arr = JSONArray(json)
            val list = ArrayList<IonTestItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val mArr = o.getJSONArray("methods")
                val methods = ArrayList<IonMethod>(mArr.length())
                for (j in 0 until mArr.length()) {
                    val m = mArr.getJSONObject(j)
                    methods.add(
                        IonMethod(
                            titleZh = m.getString("titleZh"),
                            titleEn = m.getString("titleEn"),
                            reagentZh = m.getString("reagentZh"),
                            reagentEn = m.getString("reagentEn"),
                            observationZh = m.getString("observationZh"),
                            observationEn = m.getString("observationEn"),
                            equation = m.getString("equation"),
                            noteZh = m.getString("noteZh"),
                            noteEn = m.getString("noteEn"),
                        )
                    )
                }
                list.add(
                    IonTestItem(
                        id = o.getString("id"),
                        ion = o.getString("ion"),
                        nameZh = o.getString("nameZh"),
                        nameEn = o.getString("nameEn"),
                        isCation = o.getString("kind") == "cation",
                        flameZh = o.getString("flameZh"),
                        flameEn = o.getString("flameEn"),
                        methods = methods,
                    )
                )
            }
            return list
        }

        internal fun parseOrganic(json: String): List<OrganicGroupItem> {
            val arr = JSONArray(json)
            val list = ArrayList<OrganicGroupItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    OrganicGroupItem(
                        id = o.getString("id"),
                        nameZh = o.getString("nameZh"),
                        nameEn = o.getString("nameEn"),
                        formula = o.getString("formula"),
                        structure = o.getString("structure"),
                        groupMass = o.getString("groupMass"),
                        example = o.getString("example"),
                        polarityZh = o.getString("polarityZh"),
                        polarityEn = o.getString("polarityEn"),
                        solubilityZh = o.getString("solubilityZh"),
                        solubilityEn = o.getString("solubilityEn"),
                        reactionsZh = o.getString("reactionsZh"),
                        reactionsEn = o.getString("reactionsEn"),
                        testZh = o.getString("testZh"),
                        testEn = o.getString("testEn"),
                        usesZh = o.getString("usesZh"),
                        usesEn = o.getString("usesEn"),
                        hazardsZh = o.getString("hazardsZh"),
                        hazardsEn = o.getString("hazardsEn"),
                    )
                )
            }
            return list
        }

        internal fun parseReference(json: String): ReferenceData {
            val root = JSONObject(json)
            val solObj = root.getJSONObject("solubility")
            val cations = parseIonLabels(solObj.getJSONArray("cations"))
            val anions = parseIonLabels(solObj.getJSONArray("anions"))
            val matObj = solObj.getJSONObject("matrix")
            val matrix = LinkedHashMap<String, List<String>>()
            for (c in cations) {
                val rowArr = matObj.getJSONArray(c.id)
                matrix[c.id] = List(rowArr.length()) { idx -> rowArr.getString(idx) }
            }

            val reactArr = root.getJSONArray("reactivity")
            val reactivity = List(reactArr.length()) { idx ->
                val o = reactArr.getJSONObject(idx)
                ReactivityItem(
                    symbol = o.getString("symbol"),
                    zh = o.getString("zh"),
                    en = o.getString("en"),
                    tier = o.getString("tier"),
                    noteZh = o.getString("noteZh"),
                    noteEn = o.getString("noteEn"),
                )
            }

            val indArr = root.getJSONArray("indicators")
            val indicators = List(indArr.length()) { idx ->
                val o = indArr.getJSONObject(idx)
                IndicatorItem(
                    nameZh = o.getString("nameZh"),
                    nameEn = o.getString("nameEn"),
                    range = o.getString("range"),
                    acidZh = o.getString("acidZh"),
                    acidEn = o.getString("acidEn"),
                    midZh = o.getString("midZh"),
                    midEn = o.getString("midEn"),
                    baseZh = o.getString("baseZh"),
                    baseEn = o.getString("baseEn"),
                    acidColor = parseHexColor(o.getString("acidColor")),
                    baseColor = parseHexColor(o.getString("baseColor")),
                )
            }

            val flameArr = root.getJSONArray("flameTests")
            val flames = List(flameArr.length()) { idx ->
                val o = flameArr.getJSONObject(idx)
                FlameTestItem(
                    symbol = o.getString("symbol"),
                    ion = o.getString("ion"),
                    zh = o.getString("zh"),
                    en = o.getString("en"),
                    colorZh = o.getString("colorZh"),
                    colorEn = o.getString("colorEn"),
                    colorInt = parseHexColor(o.getString("hex")),
                )
            }

            val constArr = root.getJSONArray("constants")
            val constants = List(constArr.length()) { idx ->
                val o = constArr.getJSONObject(idx)
                ConstantItem(
                    symbol = o.getString("symbol"),
                    nameZh = o.getString("nameZh"),
                    nameEn = o.getString("nameEn"),
                    value = o.getString("value"),
                )
            }

            return ReferenceData(
                solubility = SolubilityData(cations, anions, matrix),
                reactivity = reactivity,
                indicators = indicators,
                flameTests = flames,
                constants = constants,
            )
        }

        private fun parseIonLabels(arr: JSONArray): List<IonLabel> =
            List(arr.length()) { idx ->
                val o = arr.getJSONObject(idx)
                IonLabel(
                    id = o.getString("id"),
                    label = o.getString("label"),
                    nameZh = o.getString("nameZh"),
                    nameEn = o.getString("nameEn"),
                )
            }

        private fun parseHexColor(hex: String): Int {
            val clean = hex.removePrefix("#")
            val value = clean.toLong(16)
            return when (clean.length) {
                6 -> (0xFF000000L or value).toInt()
                8 -> value.toInt()
                else -> 0xFF888888.toInt()
            }
        }
    }
}
