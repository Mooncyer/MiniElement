package com.mooncyer.minielement.ui

import com.mooncyer.minielement.R
import com.mooncyer.minielement.data.ElementCategory
import com.mooncyer.minielement.data.MatterState
import mini.ui.MiniTokens

data class CategoryStyle(val fill: Int, val text: Int, val badge: Int)

/**
 * Semantic chemistry palette paired strictly with MiniUI's Dark/Light tokens.
 * Every fill/text pair is tuned for >= 4.5:1 luminance contrast in both modes.
 */
object ThemePalette {
    fun tokens(isLight: Boolean): MiniTokens = if (isLight) MiniTokens.Light else MiniTokens.Dark

    fun categoryStyle(cat: ElementCategory, isLight: Boolean): CategoryStyle = if (!isLight) {
        when (cat) {
            ElementCategory.ALKALI_METAL -> CategoryStyle(0xFF422128.toInt(), 0xFFFFCFD6.toInt(), 0xFFFF8A9B.toInt())
            ElementCategory.ALKALINE_EARTH -> CategoryStyle(0xFF42301C.toInt(), 0xFFFFDFB8.toInt(), 0xFFFFB86B.toInt())
            ElementCategory.TRANSITION_METAL -> CategoryStyle(0xFF1E2D3D.toInt(), 0xFFD2E6FF.toInt(), 0xFFA1C4FD.toInt())
            ElementCategory.POST_TRANSITION -> CategoryStyle(0xFF1D3536.toInt(), 0xFFC2ECEB.toInt(), 0xFF7FD1CE.toInt())
            ElementCategory.METALLOID -> CategoryStyle(0xFF28351F.toInt(), 0xFFD7EDC4.toInt(), 0xFFA4D47E.toInt())
            ElementCategory.NONMETAL -> CategoryStyle(0xFF1B3529.toInt(), 0xFFC2F0D8.toInt(), 0xFF7ADBA8.toInt())
            ElementCategory.NOBLE_GAS -> CategoryStyle(0xFF2D2340.toInt(), 0xFFE3D4FF.toInt(), 0xFFBEA0FF.toInt())
            ElementCategory.LANTHANIDE -> CategoryStyle(0xFF3E2438.toInt(), 0xFFFFD0F1.toInt(), 0xFFF29AD8.toInt())
            ElementCategory.ACTINIDE -> CategoryStyle(0xFF3E2920.toInt(), 0xFFFFD5C2.toInt(), 0xFFF2A482.toInt())
        }
    } else {
        when (cat) {
            ElementCategory.ALKALI_METAL -> CategoryStyle(0xFFFCE4E8.toInt(), 0xFF7D1D2B.toInt(), 0xFFC13248.toInt())
            ElementCategory.ALKALINE_EARTH -> CategoryStyle(0xFFFCEDE0.toInt(), 0xFF7A410D.toInt(), 0xFFB86314.toInt())
            ElementCategory.TRANSITION_METAL -> CategoryStyle(0xFFE3EEFD.toInt(), 0xFF1B3E78.toInt(), 0xFF2456A1.toInt())
            ElementCategory.POST_TRANSITION -> CategoryStyle(0xFFE0F2F1.toInt(), 0xFF124D4A.toInt(), 0xFF1B7773.toInt())
            ElementCategory.METALLOID -> CategoryStyle(0xFFEAF3E1.toInt(), 0xFF2E5418.toInt(), 0xFF497D28.toInt())
            ElementCategory.NONMETAL -> CategoryStyle(0xFFE1F5EA.toInt(), 0xFF145232.toInt(), 0xFF1E7E4D.toInt())
            ElementCategory.NOBLE_GAS -> CategoryStyle(0xFFEDE7F9.toInt(), 0xFF42267A.toInt(), 0xFF6640B0.toInt())
            ElementCategory.LANTHANIDE -> CategoryStyle(0xFFFBE5F3.toInt(), 0xFF6F1D56.toInt(), 0xFFA63083.toInt())
            ElementCategory.ACTINIDE -> CategoryStyle(0xFFFAEAE3.toInt(), 0xFF733018.toInt(), 0xFFA84928.toInt())
        }
    }

    fun organicBadgeColors(isLight: Boolean): Pair<Int, Int> = if (isLight) {
        0xFFE1F5EA.toInt() to 0xFF145232.toInt()
    } else {
        0xFF1B3529.toInt() to 0xFFC2F0D8.toInt()
    }

    fun ionBadgeColors(isCation: Boolean, isLight: Boolean): Pair<Int, Int> = if (isCation) {
        if (isLight) 0xFFE3EEFD.toInt() to 0xFF1B3E78.toInt()
        else 0xFF1E2D3D.toInt() to 0xFFD2E6FF.toInt()
    } else {
        if (isLight) 0xFFFCE4E8.toInt() to 0xFF7D1D2B.toInt()
        else 0xFF422128.toInt() to 0xFFFFCFD6.toInt()
    }

    fun reactivityBadgeColors(tier: String, tokens: MiniTokens): Pair<Int, Int> {
        val isLight = !tokens.isDark
        val c = tokens.colors
        return when (tier) {
            "strong" -> if (isLight) 0xFFFCE4E8.toInt() to 0xFF7D1D2B.toInt() else 0xFF422128.toInt() to 0xFFFFCFD6.toInt()
            "active" -> if (isLight) 0xFFE3EEFD.toInt() to 0xFF1B3E78.toInt() else 0xFF1E2D3D.toInt() to 0xFFD2E6FF.toInt()
            "ref" -> c.accent to c.onAccent
            else -> c.surface to c.onSurface
        }
    }

    fun solubilityColors(code: String, isLight: Boolean): Pair<Int, Int> = if (!isLight) {
        when (code) {
            "S" -> 0xFF1B382B.toInt() to 0xFFB8F0D2.toInt()
            "SS" -> 0xFF3E341A.toInt() to 0xFFFFE39C.toInt()
            "I" -> 0xFF3F2227.toInt() to 0xFFFFC9CE.toInt()
            "D" -> 0xFF262A44.toInt() to 0xFFD2D8FF.toInt()
            else -> 0xFF1C1F22.toInt() to 0xFFADB7C1.toInt()
        }
    } else {
        when (code) {
            "S" -> 0xFFDDF3E6.toInt() to 0xFF135030.toInt()
            "SS" -> 0xFFFCF0CF.toInt() to 0xFF6E4E07.toInt()
            "I" -> 0xFFFCE2E5.toInt() to 0xFF7D1D2B.toInt()
            "D" -> 0xFFE5E8FA.toInt() to 0xFF2A3273.toInt()
            else -> 0xFFECEFF3.toInt() to 0xFF4A5560.toInt()
        }
    }

    fun categoryNameRes(cat: ElementCategory): Int = when (cat) {
        ElementCategory.ALKALI_METAL -> R.string.cat_alkali_metal
        ElementCategory.ALKALINE_EARTH -> R.string.cat_alkaline_earth
        ElementCategory.TRANSITION_METAL -> R.string.cat_transition_metal
        ElementCategory.POST_TRANSITION -> R.string.cat_post_transition
        ElementCategory.METALLOID -> R.string.cat_metalloid
        ElementCategory.NONMETAL -> R.string.cat_nonmetal
        ElementCategory.NOBLE_GAS -> R.string.cat_noble_gas
        ElementCategory.LANTHANIDE -> R.string.cat_lanthanide
        ElementCategory.ACTINIDE -> R.string.cat_actinide
    }

    fun stateNameRes(state: MatterState): Int = when (state) {
        MatterState.GAS -> R.string.state_gas
        MatterState.LIQUID -> R.string.state_liquid
        MatterState.SOLID -> R.string.state_solid
        MatterState.PREDICTED_SOLID -> R.string.state_predicted_solid
    }

    fun stateShortRes(state: MatterState): Int = when (state) {
        MatterState.GAS -> R.string.state_short_gas
        MatterState.LIQUID -> R.string.state_short_liquid
        MatterState.SOLID, MatterState.PREDICTED_SOLID -> R.string.state_short_solid
    }

    fun magnetismNameRes(key: String): Int = when (key) {
        "diamagnetic" -> R.string.mag_diamagnetic
        "paramagnetic" -> R.string.mag_paramagnetic
        "ferromagnetic" -> R.string.mag_ferromagnetic
        "antiferromagnetic" -> R.string.mag_antiferromagnetic
        else -> if (key.startsWith("ferromagnetic")) R.string.mag_ferromagnetic else R.string.mag_unknown
    }

    fun conductivityNameRes(key: String): Int = when {
        key.startsWith("semiconductor") -> R.string.cond_semiconductor
        key == "conductor" -> R.string.cond_conductor
        key == "insulator" -> R.string.cond_insulator
        else -> R.string.cond_unknown
    }
}
