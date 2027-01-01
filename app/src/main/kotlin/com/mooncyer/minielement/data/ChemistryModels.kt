package com.mooncyer.minielement.data

enum class ElementCategory(val key: String) {
    ALKALI_METAL("alkali_metal"),
    ALKALINE_EARTH("alkaline_earth"),
    TRANSITION_METAL("transition_metal"),
    POST_TRANSITION("post_transition"),
    METALLOID("metalloid"),
    NONMETAL("nonmetal"),
    NOBLE_GAS("noble_gas"),
    LANTHANIDE("lanthanide"),
    ACTINIDE("actinide");

    companion object {
        fun fromKey(key: String): ElementCategory {
            for (e in entries) if (e.key == key) return e
            return TRANSITION_METAL
        }
    }
}

enum class MatterState(val key: String) {
    GAS("gas"),
    LIQUID("liquid"),
    SOLID("solid"),
    PREDICTED_SOLID("predicted_solid");

    companion object {
        fun fromKey(key: String): MatterState {
            for (e in entries) if (e.key == key) return e
            return SOLID
        }
    }
}

class ElementItem(
    val z: Int,
    val symbol: String,
    val zh: String,
    val pinyin: String,
    val en: String,
    val mass: String,
    val massValue: Double,
    val neutrons: Int,
    val category: ElementCategory,
    val state: MatterState,
    val period: Int,
    val group: Int,
    val groupLabel: String,
    val block: String,
    val row: Int,
    val col: Int,
    val shells: IntArray,
    val configFull: String,
    val configShort: String,
    val density: String,
    val meltingPoint: String,
    val boilingPoint: String,
    val electronegativity: String,
    val ionizationEv: String,
    val atomicRadiusPm: String,
    val covalentRadiusPm: String,
    val oxidationStates: String,
    val radioactive: Boolean,
    val halfLife: String,
    val magnetism: String,
    val conductivity: String,
    val discovered: String,
    val colorZh: String,
    val colorEn: String,
    val summaryZh: String,
    val summaryEn: String,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) zh else en
    fun localizedColor(isZh: Boolean): String = if (isZh) colorZh else colorEn
    fun localizedSummary(isZh: Boolean): String = if (isZh) summaryZh else summaryEn
}

class EquationItem(
    val id: String,
    val domain: String,
    val stage: String,
    val textbookZh: String,
    val textbookEn: String,
    val groupId: String,
    val groupZh: String,
    val groupEn: String,
    val titleZh: String,
    val titleEn: String,
    val equation: String,
    val ionicEquation: String,
    val conditionsZh: String,
    val conditionsEn: String,
    val phenomenonZh: String,
    val phenomenonEn: String,
    val typeZh: String,
    val typeEn: String,
    val elements: List<String>,
    val organicGroups: List<String>,
) {
    fun localizedTextbook(isZh: Boolean): String = if (isZh) textbookZh else textbookEn
    fun localizedGroup(isZh: Boolean): String = if (isZh) groupZh else groupEn
    fun localizedTitle(isZh: Boolean): String = if (isZh) titleZh else titleEn
    fun localizedConditions(isZh: Boolean): String = if (isZh) conditionsZh else conditionsEn
    fun localizedPhenomenon(isZh: Boolean): String = if (isZh) phenomenonZh else phenomenonEn
    fun localizedType(isZh: Boolean): String = if (isZh) typeZh else typeEn
}

class IonMethod(
    val titleZh: String,
    val titleEn: String,
    val reagentZh: String,
    val reagentEn: String,
    val observationZh: String,
    val observationEn: String,
    val equation: String,
    val noteZh: String,
    val noteEn: String,
) {
    fun localizedTitle(isZh: Boolean): String = if (isZh) titleZh else titleEn
    fun localizedReagent(isZh: Boolean): String = if (isZh) reagentZh else reagentEn
    fun localizedObservation(isZh: Boolean): String = if (isZh) observationZh else observationEn
    fun localizedNote(isZh: Boolean): String = if (isZh) noteZh else noteEn
}

class IonTestItem(
    val id: String,
    val ion: String,
    val nameZh: String,
    val nameEn: String,
    val isCation: Boolean,
    val flameZh: String,
    val flameEn: String,
    val methods: List<IonMethod>,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) nameZh else nameEn
    fun localizedFlame(isZh: Boolean): String = if (isZh) flameZh else flameEn
}

class OrganicGroupItem(
    val id: String,
    val nameZh: String,
    val nameEn: String,
    val formula: String,
    val structure: String,
    val groupMass: String,
    val example: String,
    val polarityZh: String,
    val polarityEn: String,
    val solubilityZh: String,
    val solubilityEn: String,
    val reactionsZh: String,
    val reactionsEn: String,
    val testZh: String,
    val testEn: String,
    val usesZh: String,
    val usesEn: String,
    val hazardsZh: String,
    val hazardsEn: String,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) nameZh else nameEn
    fun localizedPolarity(isZh: Boolean): String = if (isZh) polarityZh else polarityEn
    fun localizedSolubility(isZh: Boolean): String = if (isZh) solubilityZh else solubilityEn
    fun localizedReactions(isZh: Boolean): String = if (isZh) reactionsZh else reactionsEn
    fun localizedTest(isZh: Boolean): String = if (isZh) testZh else testEn
    fun localizedUses(isZh: Boolean): String = if (isZh) usesZh else usesEn
    fun localizedHazards(isZh: Boolean): String = if (isZh) hazardsZh else hazardsEn
}

class IonLabel(val id: String, val label: String, val nameZh: String, val nameEn: String) {
    fun localizedName(isZh: Boolean): String = if (isZh) nameZh else nameEn
}

class SolubilityData(
    val cations: List<IonLabel>,
    val anions: List<IonLabel>,
    val matrix: Map<String, List<String>>,
)

class ReactivityItem(
    val symbol: String,
    val zh: String,
    val en: String,
    val tier: String,
    val noteZh: String,
    val noteEn: String,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) zh else en
    fun localizedNote(isZh: Boolean): String = if (isZh) noteZh else noteEn
}

class IndicatorItem(
    val nameZh: String,
    val nameEn: String,
    val range: String,
    val acidZh: String,
    val acidEn: String,
    val midZh: String,
    val midEn: String,
    val baseZh: String,
    val baseEn: String,
    val acidColor: Int,
    val baseColor: Int,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) nameZh else nameEn
    fun localizedAcid(isZh: Boolean): String = if (isZh) acidZh else acidEn
    fun localizedMid(isZh: Boolean): String = if (isZh) midZh else midEn
    fun localizedBase(isZh: Boolean): String = if (isZh) baseZh else baseEn
}

class FlameTestItem(
    val symbol: String,
    val ion: String,
    val zh: String,
    val en: String,
    val colorZh: String,
    val colorEn: String,
    val colorInt: Int,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) zh else en
    fun localizedColor(isZh: Boolean): String = if (isZh) colorZh else colorEn
}

class ConstantItem(
    val symbol: String,
    val nameZh: String,
    val nameEn: String,
    val value: String,
) {
    fun localizedName(isZh: Boolean): String = if (isZh) nameZh else nameEn
}

class ReferenceData(
    val solubility: SolubilityData,
    val reactivity: List<ReactivityItem>,
    val indicators: List<IndicatorItem>,
    val flameTests: List<FlameTestItem>,
    val constants: List<ConstantItem>,
)

class SearchResults(
    val elements: List<ElementItem>,
    val equations: List<EquationItem>,
    val ions: List<IonTestItem>,
    val organic: List<OrganicGroupItem>,
) {
    val isEmpty: Boolean
        get() = elements.isEmpty() && equations.isEmpty() && ions.isEmpty() && organic.isEmpty()
}
