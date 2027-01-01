package com.mooncyer.minielement.data

import android.content.res.AssetManager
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
        val q = normalizeFormulaForSearch(rawQuery.trim())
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

    private fun normalizeFormulaForSearch(input: String): String =
        buildString(input.length) {
            for (ch in input) {
                val mapped = when (ch) {
                    in '₀'..'₉' -> '0' + (ch - '₀')
                    '⁰' -> '0'
                    '¹' -> '1'
                    '²' -> '2'
                    '³' -> '3'
                    in '⁴'..'⁹' -> '4' + (ch - '⁴')
                    '⁺' -> '+'
                    '⁻' -> '-'
                    else -> ch
                }
                append(mapped)
            }
        }.lowercase(Locale.ROOT)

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

    private class Reader(private val data: ByteArray, private var pos: Int, private val end: Int) {
        fun ubyte(): Int = data[pos++].toInt() and 0xFF

        fun uvarint(): Int {
            var res = 0
            var shift = 0
            while (true) {
                val b = ubyte()
                res = res or ((b and 0x7F) shl shift)
                if ((b and 0x80) == 0) return res
                shift += 7
            }
        }

        fun bytes(n: Int): ByteArray {
            val out = data.copyOfRange(pos, pos + n)
            pos += n
            return out
        }

        fun rgbColor(): Int {
            val r = ubyte()
            val g = ubyte()
            val b = ubyte()
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        fun readDeltaTable(): IntArray {
            val count = uvarint()
            val out = IntArray(count)
            var cp = 0
            for (i in 0 until count) {
                cp += uvarint()
                out[i] = cp
            }
            return out
        }

        fun at(): Int = pos
        fun skip(n: Int) { pos += n }
        fun hasMore(): Boolean = pos < end
    }

    private class TextReader(private val data: ByteArray, private var pos: Int, private val cpTable: IntArray) {
        private val sb = StringBuilder(64)

        fun col(n: Int): Array<String> {
            val out = arrayOfNulls<String>(n)
            for (i in 0 until n) out[i] = next()
            @Suppress("UNCHECKED_CAST")
            return out as Array<String>
        }

        private fun next(): String {
            sb.setLength(0)
            while (true) {
                val b = data[pos++].toInt() and 0xFF
                if (b == 0) return sb.toString()
                if (b < 0x80) {
                    sb.append(b.toChar())
                } else if (b < 0xF0) {
                    sb.appendCodePoint(cpTable[b - 0x80])
                } else {
                    val lo = data[pos++].toInt() and 0xFF
                    sb.appendCodePoint(cpTable[112 + ((b - 0xF0) shl 8) + lo])
                }
            }
        }
    }

    companion object {
        private val TEXTBOOK_ORDER = arrayOf(
            "人教版九上",
            "人教版九下",
            "人教版必修1",
            "人教版必修2",
            "人教版选必1",
            "人教版选必2",
            "人教版选必3",
        )
        private val SOL_CODES = arrayOf("S", "SS", "I", "D", "N")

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
                val bytes = assets.open("c.bin").use { it.readBytes() }
                val repo = decode(bytes)
                cached = repo
                return repo
            }
        }

        internal fun decode(packed: ByteArray): ChemistryRepository {
            val raw = Lzma1.decode(packed)
            val hdr = Reader(raw, 0, raw.size)
            val sepLen = hdr.uvarint()
            val sepStart = hdr.at()
            val sep = Reader(raw, sepStart, sepStart + sepLen)
            hdr.skip(sepLen)

            val topTbl = hdr.readDeltaTable()
            val restTbl = hdr.readDeltaTable()
            val cpTable = IntArray(topTbl.size + restTbl.size)
            topTbl.copyInto(cpTable, 0)
            restTbl.copyInto(cpTable, topTbl.size)
            val txt = TextReader(raw, hdr.at(), cpTable)

            val elCount = sep.uvarint()
            val orgCount = sep.uvarint()
            val eqCount = sep.uvarint()
            val ionCount = sep.uvarint()
            val catCount = sep.uvarint()
            val anCount = sep.uvarint()
            val rctCount = sep.uvarint()
            val indCount = sep.uvarint()
            val flmCount = sep.uvarint()
            val ctsCount = sep.uvarint()

            // Fixed/numeric sections from sep
            val elNeutrons = sep.bytes(elCount)
            val elPeriod = sep.bytes(elCount)
            val elGroup = sep.bytes(elCount)
            val elRow = sep.bytes(elCount)
            val elCol = sep.bytes(elCount)
            val elRad = sep.bytes((elCount + 7) / 8)
            val elShells = Array(elCount) {
                val n = sep.ubyte()
                IntArray(n) { sep.ubyte() }
            }

            val eqElIdx = Array(eqCount) {
                val n = sep.ubyte()
                IntArray(n) { sep.ubyte() }
            }
            val eqOrgIdx = Array(eqCount) {
                val n = sep.ubyte()
                IntArray(n) { sep.ubyte() }
            }
            val tbCount = sep.ubyte()
            val eqTbIdx = sep.bytes(eqCount)
            val grpCount = sep.ubyte()
            val eqGrpIdx = sep.bytes(eqCount)

            val ionKinds = sep.bytes((ionCount + 7) / 8)
            val ionMethodCounts = IntArray(ionCount) { sep.ubyte() }
            var totalMethods = 0
            for (c in ionMethodCounts) totalMethods += c

            val solMatrixBytes = Array(catCount) { sep.bytes(anCount) }
            val indAcidColors = IntArray(indCount)
            val indBaseColors = IntArray(indCount)
            for (i in 0 until indCount) {
                indAcidColors[i] = sep.rgbColor()
                indBaseColors[i] = sep.rgbColor()
            }
            val flmColors = IntArray(flmCount) { sep.rgbColor() }

            // Stream 1: symbol / neutral columns (matches pack_assets.py t_sym order)
            val elSym = txt.col(elCount)
            val elMass = txt.col(elCount)
            val elCat = txt.col(elCount)
            val elState = txt.col(elCount)
            val elGroupLabel = txt.col(elCount)
            val elBlock = txt.col(elCount)
            val elCfgFull = txt.col(elCount)
            val elCfgShort = txt.col(elCount)
            val elDensity = txt.col(elCount)
            val elMelt = txt.col(elCount)
            val elBoil = txt.col(elCount)
            val elElectro = txt.col(elCount)
            val elIonEv = txt.col(elCount)
            val elRadPm = txt.col(elCount)
            val elCovPm = txt.col(elCount)
            val elOx = txt.col(elCount)
            val elHalf = txt.col(elCount)
            val elMag = txt.col(elCount)
            val elCond = txt.col(elCount)
            val elDisc = txt.col(elCount)

            val orgId = txt.col(orgCount)
            val orgFormula = txt.col(orgCount)
            val orgStruct = txt.col(orgCount)
            val orgMass = txt.col(orgCount)
            val orgEx = txt.col(orgCount)

            val grpId = txt.col(grpCount)
            val eqId = txt.col(eqCount)
            val eqDomain = txt.col(eqCount)
            val eqStage = txt.col(eqCount)
            val eqEquation = txt.col(eqCount)
            val eqIonic = txt.col(eqCount)

            val ionId = txt.col(ionCount)
            val ionFormula = txt.col(ionCount)
            val mEq = txt.col(totalMethods)

            val catId = txt.col(catCount)
            val anId = txt.col(anCount)
            val catLbl = txt.col(catCount)
            val anLbl = txt.col(anCount)

            val rctSym = txt.col(rctCount)
            val rctTier = txt.col(rctCount)
            val indRange = txt.col(indCount)
            val flmSym = txt.col(flmCount)
            val flmIon = txt.col(flmCount)
            val ctsSym = txt.col(ctsCount)
            val ctsVal = txt.col(ctsCount)

            // Stream 2: English columns (matches pack_assets.py t_en order)
            val elEn = txt.col(elCount)
            val elColorEn = txt.col(elCount)
            val elSumEn = txt.col(elCount)
            val orgNameEn = txt.col(orgCount)
            val orgPolEn = txt.col(orgCount)
            val orgSolEn = txt.col(orgCount)
            val orgReactEn = txt.col(orgCount)
            val orgTestEn = txt.col(orgCount)
            val orgUsesEn = txt.col(orgCount)
            val orgHazEn = txt.col(orgCount)
            val tbEn = txt.col(tbCount)
            val grpEn = txt.col(grpCount)
            val eqTitleEn = txt.col(eqCount)
            val eqCondEn = txt.col(eqCount)
            val eqPhenEn = txt.col(eqCount)
            val eqTypeEn = txt.col(eqCount)
            val ionNameEn = txt.col(ionCount)
            val ionFlameEn = txt.col(ionCount)
            val mTitleEn = txt.col(totalMethods)
            val mReagEn = txt.col(totalMethods)
            val mObsEn = txt.col(totalMethods)
            val mNoteEn = txt.col(totalMethods)
            val catNameEn = txt.col(catCount)
            val anNameEn = txt.col(anCount)
            val rctEn = txt.col(rctCount)
            val rctNoteEn = txt.col(rctCount)
            val indNameEn = txt.col(indCount)
            val indAcidEn = txt.col(indCount)
            val indMidEn = txt.col(indCount)
            val indBaseEn = txt.col(indCount)
            val flmEn = txt.col(flmCount)
            val flmColorEn = txt.col(flmCount)
            val ctsNameEn = txt.col(ctsCount)

            // Stream 3: Chinese columns (matches pack_assets.py t_zh order)
            val elZh = txt.col(elCount)
            val elPinyin = txt.col(elCount)
            val elColorZh = txt.col(elCount)
            val elSumZh = txt.col(elCount)
            val orgNameZh = txt.col(orgCount)
            val orgPolZh = txt.col(orgCount)
            val orgSolZh = txt.col(orgCount)
            val orgReactZh = txt.col(orgCount)
            val orgTestZh = txt.col(orgCount)
            val orgUsesZh = txt.col(orgCount)
            val orgHazZh = txt.col(orgCount)
            val tbZh = txt.col(tbCount)
            val grpZh = txt.col(grpCount)
            val eqTitleZh = txt.col(eqCount)
            val eqCondZh = txt.col(eqCount)
            val eqPhenZh = txt.col(eqCount)
            val eqTypeZh = txt.col(eqCount)
            val ionNameZh = txt.col(ionCount)
            val ionFlameZh = txt.col(ionCount)
            val mTitleZh = txt.col(totalMethods)
            val mReagZh = txt.col(totalMethods)
            val mObsZh = txt.col(totalMethods)
            val mNoteZh = txt.col(totalMethods)
            val catNameZh = txt.col(catCount)
            val anNameZh = txt.col(anCount)
            val rctZh = txt.col(rctCount)
            val rctNoteZh = txt.col(rctCount)
            val indNameZh = txt.col(indCount)
            val indAcidZh = txt.col(indCount)
            val indMidZh = txt.col(indCount)
            val indBaseZh = txt.col(indCount)
            val flmZh = txt.col(flmCount)
            val flmColorZh = txt.col(flmCount)
            val ctsNameZh = txt.col(ctsCount)

            val elements = List(elCount) { i ->
                val mass = elMass[i]
                ElementItem(
                    z = i + 1,
                    symbol = elSym[i],
                    zh = elZh[i],
                    pinyin = elPinyin[i],
                    en = elEn[i],
                    mass = mass,
                    massValue = mass.trim('(', ')', '[', ']').toDouble(),
                    neutrons = elNeutrons[i].toInt() and 0xFF,
                    category = ElementCategory.fromKey(elCat[i]),
                    state = MatterState.fromKey(elState[i]),
                    period = elPeriod[i].toInt() and 0xFF,
                    group = elGroup[i].toInt() and 0xFF,
                    groupLabel = elGroupLabel[i],
                    block = elBlock[i],
                    row = elRow[i].toInt() and 0xFF,
                    col = elCol[i].toInt() and 0xFF,
                    shells = elShells[i],
                    configFull = elCfgFull[i],
                    configShort = elCfgShort[i],
                    density = elDensity[i],
                    meltingPoint = elMelt[i],
                    boilingPoint = elBoil[i],
                    electronegativity = elElectro[i],
                    ionizationEv = elIonEv[i],
                    atomicRadiusPm = elRadPm[i],
                    covalentRadiusPm = elCovPm[i],
                    oxidationStates = elOx[i],
                    radioactive = ((elRad[i ushr 3].toInt() ushr (i and 7)) and 1) != 0,
                    halfLife = elHalf[i],
                    magnetism = elMag[i],
                    conductivity = elCond[i],
                    discovered = elDisc[i],
                    colorZh = elColorZh[i],
                    colorEn = elColorEn[i],
                    summaryZh = elSumZh[i],
                    summaryEn = elSumEn[i],
                )
            }

            val organicGroups = List(orgCount) { i ->
                OrganicGroupItem(
                    id = orgId[i],
                    nameZh = orgNameZh[i],
                    nameEn = orgNameEn[i],
                    formula = orgFormula[i],
                    structure = orgStruct[i],
                    groupMass = orgMass[i],
                    example = orgEx[i],
                    polarityZh = orgPolZh[i],
                    polarityEn = orgPolEn[i],
                    solubilityZh = orgSolZh[i],
                    solubilityEn = orgSolEn[i],
                    reactionsZh = orgReactZh[i],
                    reactionsEn = orgReactEn[i],
                    testZh = orgTestZh[i],
                    testEn = orgTestEn[i],
                    usesZh = orgUsesZh[i],
                    usesEn = orgUsesEn[i],
                    hazardsZh = orgHazZh[i],
                    hazardsEn = orgHazEn[i],
                )
            }

            val equations = List(eqCount) { i ->
                val tb = eqTbIdx[i].toInt() and 0xFF
                val gi = eqGrpIdx[i].toInt() and 0xFF
                val eIdx = eqElIdx[i]
                val oIdx = eqOrgIdx[i]
                EquationItem(
                    id = eqId[i],
                    domain = eqDomain[i],
                    stage = eqStage[i],
                    textbookZh = tbZh[tb],
                    textbookEn = tbEn[tb],
                    groupId = grpId[gi],
                    groupZh = grpZh[gi],
                    groupEn = grpEn[gi],
                    titleZh = eqTitleZh[i],
                    titleEn = eqTitleEn[i],
                    equation = eqEquation[i],
                    ionicEquation = eqIonic[i],
                    conditionsZh = eqCondZh[i],
                    conditionsEn = eqCondEn[i],
                    phenomenonZh = eqPhenZh[i],
                    phenomenonEn = eqPhenEn[i],
                    typeZh = eqTypeZh[i],
                    typeEn = eqTypeEn[i],
                    elements = List(eIdx.size) { elSym[eIdx[it]] },
                    organicGroups = if (oIdx.isEmpty()) emptyList() else List(oIdx.size) { orgId[oIdx[it]] },
                )
            }

            var mOff = 0
            val ions = List(ionCount) { i ->
                val mCnt = ionMethodCounts[i]
                val methods = List(mCnt) { j ->
                    val idx = mOff + j
                    IonMethod(
                        titleZh = mTitleZh[idx],
                        titleEn = mTitleEn[idx],
                        reagentZh = mReagZh[idx],
                        reagentEn = mReagEn[idx],
                        observationZh = mObsZh[idx],
                        observationEn = mObsEn[idx],
                        equation = mEq[idx],
                        noteZh = mNoteZh[idx],
                        noteEn = mNoteEn[idx],
                    )
                }
                mOff += mCnt
                IonTestItem(
                    id = ionId[i],
                    ion = ionFormula[i],
                    nameZh = ionNameZh[i],
                    nameEn = ionNameEn[i],
                    isCation = ((ionKinds[i ushr 3].toInt() ushr (i and 7)) and 1) != 0,
                    flameZh = ionFlameZh[i],
                    flameEn = ionFlameEn[i],
                    methods = methods,
                )
            }

            val cations = List(catCount) { i -> IonLabel(catId[i], catLbl[i], catNameZh[i], catNameEn[i]) }
            val anions = List(anCount) { i -> IonLabel(anId[i], anLbl[i], anNameZh[i], anNameEn[i]) }
            val matrix = LinkedHashMap<String, List<String>>(catCount)
            for (i in 0 until catCount) {
                val row = solMatrixBytes[i]
                matrix[catId[i]] = List(anCount) { SOL_CODES[row[it].toInt() and 0xFF] }
            }
            val reactivity = List(rctCount) { i ->
                ReactivityItem(rctSym[i], rctZh[i], rctEn[i], rctTier[i], rctNoteZh[i], rctNoteEn[i])
            }
            val indicators = List(indCount) { i ->
                IndicatorItem(
                    indNameZh[i], indNameEn[i], indRange[i],
                    indAcidZh[i], indAcidEn[i], indMidZh[i], indMidEn[i], indBaseZh[i], indBaseEn[i],
                    indAcidColors[i], indBaseColors[i],
                )
            }
            val flameTests = List(flmCount) { i ->
                FlameTestItem(flmSym[i], flmIon[i], flmZh[i], flmEn[i], flmColorZh[i], flmColorEn[i], flmColors[i])
            }
            val constants = List(ctsCount) { i ->
                ConstantItem(ctsSym[i], ctsNameZh[i], ctsNameEn[i], ctsVal[i])
            }

            return ChemistryRepository(
                elements = elements,
                equations = equations,
                ions = ions,
                organicGroups = organicGroups,
                reference = ReferenceData(SolubilityData(cations, anions, matrix), reactivity, indicators, flameTests, constants),
            )
        }
    }
}
