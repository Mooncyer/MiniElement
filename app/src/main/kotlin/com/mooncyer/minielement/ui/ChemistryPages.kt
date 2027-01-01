package com.mooncyer.minielement.ui

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.mooncyer.minielement.BuildConfig
import com.mooncyer.minielement.R
import com.mooncyer.minielement.S
import com.mooncyer.minielement.data.ChemistryRepository
import com.mooncyer.minielement.data.ElementItem
import com.mooncyer.minielement.data.EquationItem
import com.mooncyer.minielement.data.IonTestItem
import com.mooncyer.minielement.data.MolarMassCalculator
import com.mooncyer.minielement.data.OrganicGroupItem
import com.mooncyer.minielement.s
import mini.ui.CrownMode
import mini.ui.MiniAction
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniHaptics
import mini.ui.MiniStatus
import mini.ui.MiniThemeMode
import mini.ui.MiniUi
import java.util.Locale

internal object ChemistryPages {

    private fun hideIme(context: Context, view: View) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun buildHomePage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        prefs: Prefs,
        contentWidthDp: Float,
        onOpenTable: () -> Unit,
        onOpenSearch: () -> Unit,
        onOpenEquations: () -> Unit,
        onOpenIons: () -> Unit,
        onOpenOrganic: () -> Unit,
        onOpenSolubility: () -> Unit,
        onOpenCalculator: () -> Unit,
        onOpenReference: () -> Unit,
        onOpenSettings: () -> Unit,
        onOpenAbout: () -> Unit,
        onExitApp: () -> Unit,
    ): Pair<View, ScrollView> {
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors
        val cfg = context.resources.configuration
        val inlineNav = !cfg.isScreenRound && !isNarrowWatch(contentWidthDp) && cfg.fontScale <= 1.3f

        val settingsBtn = ui.iconButton(context.getDrawable(R.drawable.ic_settings)!!, context.s(S.NAV_SETTINGS), onOpenSettings).apply {
            id = R.id.nav_settings
        }
        val headerAction = if (inlineNav) {
            val searchBtn = ui.iconButton(context.getDrawable(R.drawable.ic_search)!!, context.s(S.SEARCH_TITLE), onOpenSearch).apply {
                id = R.id.nav_search
            }
            LinearLayout(context).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                addView(searchBtn)
                addView(settingsBtn)
            }
        } else settingsBtn

        val scaffold = ui.scrollPage(context.getString(R.string.app_name), action = headerAction, maxLines = 1, onTitleClick = onExitApp)
        val body = scaffold.body

        body.addView(
            ui.button(context.s(S.OPEN_PERIODIC_TABLE), MiniButtonStyle.PRIMARY, useGradient = prefs.gradientPrimary && !isLight, onClick = onOpenTable),
            fullWidth(),
        )
        body.addView(
            ui.makeText(context.s(S.NAV_PERIODIC_SUB), ui.tokens.dimensions.captionSp, c.muted).apply {
                gravity = Gravity.CENTER
                setPaddingRelative(context.dp(4), 0, context.dp(4), context.dp(2))
            },
            fullWidth(),
        )
        if (!inlineNav) {
            body.addView(
                ui.itemRow(context.s(S.NAV_SEARCH), context.s(S.NAV_SEARCH_SUB), leading = ui.tintedIcon(R.drawable.ic_search, c.accent), onClick = onOpenSearch),
                fullWidth(),
            )
        }
        body.addView(ui.sectionHeader(context.s(S.HOME_SECTION_TOOLS)), fullWidth())

        val tools = listOf(
            ui.itemRow(context.s(S.NAV_EQUATIONS), context.s(S.NAV_EQUATIONS_SUB, repo.equations.size), leading = ui.tintedIcon(R.drawable.ic_equation, c.accent), onClick = onOpenEquations),
            ui.itemRow(context.s(S.NAV_IONS), context.s(S.NAV_IONS_SUB, repo.ions.size), leading = ui.tintedIcon(R.drawable.ic_ion, c.accent), onClick = onOpenIons),
            ui.itemRow(context.s(S.NAV_ORGANIC), context.s(S.NAV_ORGANIC_SUB, repo.organicGroups.size), leading = ui.tintedIcon(R.drawable.ic_organic, c.accent), onClick = onOpenOrganic),
            ui.itemRow(context.s(S.NAV_SOLUBILITY), context.s(S.NAV_SOLUBILITY_SUB), leading = ui.tintedIcon(R.drawable.ic_solubility, c.accent), onClick = onOpenSolubility),
            ui.itemRow(context.s(S.NAV_CALCULATOR), context.s(S.NAV_CALCULATOR_SUB), leading = ui.tintedIcon(R.drawable.ic_calc, c.accent), onClick = onOpenCalculator),
            ui.itemRow(context.s(S.NAV_REFERENCE), context.s(S.NAV_REFERENCE_SUB), leading = ui.tintedIcon(R.drawable.ic_reference, c.accent), onClick = onOpenReference),
            ui.itemRow(context.s(S.NAV_ABOUT), context.s(S.ABOUT_VERSION, BuildConfig.VERSION_NAME), leading = ui.tintedIcon(R.drawable.ic_info, c.muted), onClick = onOpenAbout),
        )
        ui.addGridOrList(body, tools, adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3), gapDp = 6)
        return scaffold.page to scaffold.scroll
    }

    fun buildSearchPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        initialQuery: String,
        onBack: () -> Unit,
        onQueryChanged: (String) -> Unit,
        onOpenElement: (ElementItem) -> Unit,
        onOpenEquation: (EquationItem) -> Unit,
        onOpenIon: (IonTestItem) -> Unit,
        onOpenOrganic: (OrganicGroupItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.SEARCH_TITLE), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        val input = ui.textField(initialQuery, context.s(S.SEARCH_HINT), singleLine = true, inputType = InputType.TYPE_CLASS_TEXT).apply {
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                    hideIme(context, v); true
                } else false
            }
        }
        val clearBtn = ui.iconButton(context.getDrawable(R.drawable.ic_close)!!, context.s(S.CLEAR_SEARCH)) {
            input.setText(""); input.requestFocus()
        }.apply { visibility = if (initialQuery.isNotEmpty()) View.VISIBLE else View.GONE }
        val inputRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(clearBtn, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = context.dp(4) })
        }
        val resultsBox = ui.column(ui.tokens.dimensions.spaceXs)
        body.addView(inputRow, fullWidth())
        body.addView(resultsBox, fullWidth())

        val cap = 30
        fun addTruncatedIfNeeded(total: Int) {
            if (total > cap) {
                resultsBox.addView(ui.makeText(context.s(S.SEARCH_TRUNCATED, cap, total), ui.tokens.dimensions.captionSp, c.muted).apply {
                    setPaddingRelative(context.dp(12), 0, context.dp(12), context.dp(2))
                }, fullWidth())
            }
        }
        fun populate(query: String) {
            clearBtn.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
            resultsBox.removeAllViews()
            if (query.isBlank()) {
                resultsBox.addView(ui.status(MiniStatus.EMPTY, context.s(S.SEARCH_TITLE), context.s(S.SEARCH_TIP)), fullWidth())
                return
            }
            val res = repo.search(query)
            if (res.isEmpty) {
                resultsBox.addView(ui.status(MiniStatus.EMPTY, context.s(S.NO_RESULTS)), fullWidth())
                return
            }
            if (res.elements.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.s(S.SEARCH_SECTION_ELEMENTS)} (${res.elements.size})"), fullWidth())
                res.elements.take(cap).forEach { resultsBox.addView(PeriodicPages.elementRow(context, ui, it, isZh, isLight, onOpenElement), fullWidth()) }
                addTruncatedIfNeeded(res.elements.size)
            }
            if (res.equations.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.s(S.SEARCH_SECTION_EQUATIONS)} (${res.equations.size})"), fullWidth())
                res.equations.take(cap).forEach { eq ->
                    resultsBox.addView(ui.row(eq.localizedTitle(isZh), "${eq.equation}\n${eq.localizedTextbook(isZh)}") { onOpenEquation(eq) }, fullWidth())
                }
                addTruncatedIfNeeded(res.equations.size)
            }
            if (res.ions.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.s(S.SEARCH_SECTION_IONS)} (${res.ions.size})"), fullWidth())
                res.ions.forEach { ion ->
                    resultsBox.addView(ui.row("${ion.ion}  ${ion.localizedName(isZh)}", context.s(S.ION_METHODS_COUNT, ion.methods.size)) { onOpenIon(ion) }, fullWidth())
                }
            }
            if (res.organic.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.s(S.SEARCH_SECTION_ORGANIC)} (${res.organic.size})"), fullWidth())
                res.organic.forEach { org ->
                    resultsBox.addView(ui.row("${org.localizedName(isZh)} (${org.formula})", org.structure) { onOpenOrganic(org) }, fullWidth())
                }
            }
        }

        populate(initialQuery)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString().orEmpty()
                onQueryChanged(q); populate(q)
            }
        })
        return scaffold.page to scaffold.scroll
    }

    fun buildEquationsListPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        selectedDomain: String,
        selectedGroup: String,
        elementSymbolFilter: String?,
        organicGroupFilter: String?,
        contentWidthDp: Float,
        dialogStyle: MiniConfirmStyle,
        onBack: () -> Unit,
        onDomainSelected: (String) -> Unit,
        onGroupSelected: (String) -> Unit,
        onClearFilter: () -> Unit,
        onEquationClick: (EquationItem) -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val organicFilterItem = organicGroupFilter?.let { repo.organicGroupsById[it] }
        val baseTitle = context.s(S.EQUATIONS_TITLE)
        val title = when {
            elementSymbolFilter != null -> "$baseTitle · $elementSymbolFilter"
            organicFilterItem != null -> "$baseTitle · ${organicFilterItem.formula}"
            else -> baseTitle
        }
        val scaffold = ui.scrollPage(title, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val narrow = isNarrowWatch(contentWidthDp)

        if (elementSymbolFilter != null || organicGroupFilter != null) {
            body.addView(
                ui.pill("${context.s(S.EQ_ALL_GROUPS)}  ×", c.surface, c.accent, onClick = onClearFilter),
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
            )
        } else {
            val domainKeys = arrayOf("all", "junior", "inorganic", "principle", "organic")
            val domainRes = intArrayOf(S.EQ_DOMAIN_ALL, S.EQ_DOMAIN_JUNIOR, S.EQ_DOMAIN_INORGANIC, S.EQ_DOMAIN_PRINCIPLE, S.EQ_DOMAIN_ORGANIC)
            body.addView(ui.chipStrip(domainKeys.mapIndexed { i, key ->
                ui.accentChip(context.s(domainRes[i]), selectedDomain == key) { onDomainSelected(key) }
            }), fullWidth())

            val subOptions = ArrayList<Pair<String, String>>()
            subOptions.add("all" to context.s(S.EQ_ALL_GROUPS))
            if (selectedDomain == "all") {
                for ((tbZh, tbEn) in repo.equationTextbooks) {
                    subOptions.add("tb:$tbZh" to if (isZh) tbZh.removePrefix("人教版") else tbEn.removePrefix("PEP "))
                }
            } else {
                for ((gid, gzh, gen) in repo.equationGroupsForDomain(selectedDomain)) {
                    subOptions.add(gid to if (isZh) gzh else gen)
                }
            }

            if (narrow) {
                val currentLabel = subOptions.firstOrNull { it.first == selectedGroup }?.second ?: context.s(S.EQ_ALL_GROUPS)
                val pillText = context.s(if (selectedDomain == "all") S.EQ_FILTER_TEXTBOOK else S.EQ_FILTER_GROUP, currentLabel)
                val dlgTitle = context.s(if (selectedDomain == "all") S.EQ_SELECT_TEXTBOOK else S.EQ_SELECT_GROUP)
                body.addView(
                    ui.pill(pillText, c.surface, c.accent, selected = selectedGroup != "all") {
                        ui.showSingleChoiceDialog(dlgTitle, subOptions, selectedGroup, dialogStyle, onShowDialog, onGroupSelected)
                    },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            } else {
                body.addView(ui.chipStrip(subOptions.map { (key, lbl) ->
                    ui.accentChip(lbl, selectedGroup == key) { onGroupSelected(key) }
                }), fullWidth())
            }
        }

        val items = when {
            elementSymbolFilter != null -> repo.equationsForElement(elementSymbolFilter)
            organicGroupFilter != null -> repo.equationsForOrganicGroup(organicGroupFilter)
            selectedGroup.startsWith("tb:") -> {
                val tbZh = selectedGroup.removePrefix("tb:")
                repo.equationsForDomain(selectedDomain).filter { it.textbookZh == tbZh }
            }
            selectedGroup == "all" -> repo.equationsForDomain(selectedDomain)
            else -> repo.equationsForDomain(selectedDomain).filter { it.groupId == selectedGroup }
        }
        if (items.isEmpty()) {
            body.addView(ui.status(MiniStatus.EMPTY, context.s(S.NO_RESULTS)), fullWidth())
            return scaffold.page to scaffold.scroll
        }
        body.addView(ui.sectionHeader(context.s(S.EQ_COUNT, items.size)), fullWidth())
        val cfg = context.resources.configuration
        val rows = items.map { eq ->
            ui.row(eq.localizedTitle(isZh), "${eq.equation}\n${eq.localizedTextbook(isZh)}") { onEquationClick(eq) }
        }
        ui.addGridOrList(body, rows, adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 2), 6)
        return scaffold.page to scaffold.scroll
    }

    fun buildEquationDetailPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        eq: EquationItem,
        isZh: Boolean,
        onBack: () -> Unit,
        onOpenElement: (ElementItem) -> Unit,
        onOpenOrganic: (OrganicGroupItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val copyBtn = ui.iconButton(context.getDrawable(R.drawable.ic_copy)!!, context.s(S.EQ_COPY)) {
            val txt = if (eq.ionicEquation.isNotEmpty()) "${eq.localizedTitle(isZh)}\n${eq.equation}\n${eq.ionicEquation}"
            else "${eq.localizedTitle(isZh)}\n${eq.equation}"
            copyToClipboard(context, eq.localizedTitle(isZh), txt)
        }
        val scaffold = ui.scrollPage(eq.localizedTitle(isZh), action = copyBtn, leadingAction = backBtn)
        val body = scaffold.body
        val c = ui.tokens.colors
        val d = ui.tokens.dimensions
        val isLight = !ui.tokens.isDark

        body.addView(ui.card().apply {
            addView(ui.makeText(context.s(S.EQ_MOLECULAR), d.captionSp, c.muted), fullWidth())
            addView(ui.makeText(eq.equation, 16, c.accent, bold = true).apply { setLineSpacing(context.dp(2).toFloat(), 1f) }, fullWidth())
        }, fullWidth())

        body.addView(ui.card().apply {
            addView(ui.makeText(context.s(S.EQ_IONIC), d.captionSp, c.muted), fullWidth())
            if (eq.ionicEquation.isNotEmpty()) {
                addView(ui.makeText(eq.ionicEquation, d.bodySp, c.onSurface, bold = true).apply { setLineSpacing(context.dp(2).toFloat(), 1f) }, fullWidth())
            } else {
                addView(ui.makeText(context.s(S.EQ_IONIC_NA), d.captionSp, c.muted), fullWidth())
            }
        }, fullWidth())

        body.addView(ui.card().apply {
            val tb = eq.localizedTextbook(isZh)
            if (tb.isNotEmpty()) addView(ui.kvRow(context.s(S.EQ_TEXTBOOK), tb, c.accent))
            addView(ui.kvRow(context.s(S.EQ_CATEGORY), eq.localizedGroup(isZh)))
            addView(ui.kvRow(context.s(S.EQ_CONDITIONS), eq.localizedConditions(isZh)))
            addView(ui.kvRow(context.s(S.EQ_TYPE), eq.localizedType(isZh)))
            addView(ui.kvStacked(context.s(S.EQ_PHENOMENON), eq.localizedPhenomenon(isZh)))
        }, fullWidth())

        val linkedOrganic = eq.organicGroups.mapNotNull { repo.organicGroupsById[it] }
        if (linkedOrganic.isNotEmpty()) {
            val (bg, fg) = ThemePalette.organicBadgeColors(isLight)
            body.addView(ui.sectionHeader(context.s(S.EQ_RELATED_ORGANIC)), fullWidth())
            body.addView(ui.chipStrip(linkedOrganic.map { og ->
                ui.pill("${og.localizedName(isZh)} ${og.formula}", bg, fg) { onOpenOrganic(og) }
            }), fullWidth())
        }
        val linkedElements = eq.elements.mapNotNull { repo.elementsBySymbol[it] }
        if (linkedElements.isNotEmpty()) {
            body.addView(ui.sectionHeader(context.s(S.EQ_RELATED_ELEMENTS)), fullWidth())
            body.addView(ui.chipStrip(linkedElements.map { el ->
                val style = ThemePalette.categoryStyle(el.category, isLight)
                ui.pill("${el.symbol} ${el.localizedName(isZh)}", style.fill, style.text) { onOpenElement(el) }
            }), fullWidth())
        }
        return scaffold.page to scaffold.scroll
    }

    fun buildIonsListPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        filterTab: Int,
        contentWidthDp: Float,
        onBack: () -> Unit,
        onTabChanged: (Int) -> Unit,
        onIonClick: (IonTestItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.IONS_TITLE), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val isLight = !ui.tokens.isDark

        val tabRes = intArrayOf(S.FILTER_ALL, S.IONS_CATIONS, S.IONS_ANIONS)
        body.addView(ui.chipStrip(tabRes.mapIndexed { tab, id ->
            ui.accentChip(context.s(id), tab == filterTab) { onTabChanged(tab) }
        }), fullWidth())

        val items = when (filterTab) {
            1 -> repo.ions.filter { it.isCation }
            2 -> repo.ions.filter { !it.isCation }
            else -> repo.ions
        }
        val rows = items.map { ion ->
            val (bg, fg) = ThemePalette.ionBadgeColors(ion.isCation, isLight)
            ui.itemRow(
                ion.localizedName(isZh),
                context.s(S.ION_METHODS_COUNT, ion.methods.size),
                leading = ui.badgeBox(ion.ion, bg, fg, widthDp = 48, heightDp = 36),
            ) { onIonClick(ion) }
        }
        val cfg = context.resources.configuration
        ui.addGridOrList(body, rows, adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3), 6)
        return scaffold.page to scaffold.scroll
    }

    fun buildIonDetailPage(
        context: Context,
        ui: MiniUi,
        ion: IonTestItem,
        isZh: Boolean,
        onBack: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage("${ion.ion}  ${ion.localizedName(isZh)}", leadingAction = backBtn)
        val body = scaffold.body
        val c = ui.tokens.colors

        val flame = ion.localizedFlame(isZh)
        if (flame != "无" && flame != "None") {
            body.addView(ui.card().apply { addView(ui.kvRow(context.s(S.ION_FLAME), flame, c.accent)) }, fullWidth())
        }
        ion.methods.forEachIndexed { idx, method ->
            body.addView(ui.sectionHeader("${idx + 1}. ${method.localizedTitle(isZh)}"), fullWidth())
            body.addView(ui.card().apply {
                addView(ui.kvStacked(context.s(S.ION_REAGENT), method.localizedReagent(isZh)))
                addView(ui.kvStacked(context.s(S.ION_OBSERVATION), method.localizedObservation(isZh)))
                if (method.equation.isNotEmpty()) addView(ui.kvStacked(context.s(S.ION_EQUATION), method.equation, c.accent))
                val note = method.localizedNote(isZh)
                if (note.isNotEmpty()) addView(ui.kvStacked(context.s(S.ION_NOTE), note, c.muted))
            }, fullWidth())
        }
        return scaffold.page to scaffold.scroll
    }

    fun buildOrganicListPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        contentWidthDp: Float,
        onBack: () -> Unit,
        onGroupClick: (OrganicGroupItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.ORGANIC_TITLE), leadingAction = backBtn, maxLines = 1)
        val isLight = !ui.tokens.isDark
        val (bg, fg) = ThemePalette.organicBadgeColors(isLight)
        val rows = repo.organicGroups.map { g ->
            val eqCount = repo.equationsForOrganicGroup(g.id).size
            ui.itemRow(
                g.localizedName(isZh),
                "${g.formula} · ${context.s(S.EQ_COUNT, eqCount)}",
                leading = ui.badgeBox(g.formula, bg, fg, widthDp = 56, heightDp = 36),
            ) { onGroupClick(g) }
        }
        val cfg = context.resources.configuration
        ui.addGridOrList(scaffold.body, rows, adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3), 6)
        return scaffold.page to scaffold.scroll
    }

    fun buildOrganicDetailPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        org: OrganicGroupItem,
        isZh: Boolean,
        onBack: () -> Unit,
        onOpenEquationsForOrganic: (String) -> Unit,
        onOpenEquation: (EquationItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(org.localizedName(isZh), leadingAction = backBtn)
        val body = scaffold.body
        val c = ui.tokens.colors

        body.addView(ui.card().apply {
            addView(ui.makeText(org.formula, 22, c.accent, bold = true).apply { gravity = Gravity.CENTER }, fullWidth())
            addView(ui.makeText(org.structure, ui.tokens.dimensions.bodySp, c.muted).apply { gravity = Gravity.CENTER }, fullWidth())
        }, fullWidth())
        body.addView(ui.card().apply {
            addView(ui.kvRow(context.s(S.ORG_MASS), org.groupMass))
            addView(ui.kvRow(context.s(S.ORG_POLARITY), org.localizedPolarity(isZh)))
            addView(ui.kvStacked(context.s(S.ORG_EXAMPLE), org.example))
            addView(ui.kvStacked(context.s(S.ORG_SOLUBILITY), org.localizedSolubility(isZh)))
            addView(ui.kvStacked(context.s(S.ORG_REACTIONS), org.localizedReactions(isZh)))
            addView(ui.kvStacked(context.s(S.ORG_TEST), org.localizedTest(isZh), c.accent))
            addView(ui.kvStacked(context.s(S.ORG_USES), org.localizedUses(isZh)))
            addView(ui.kvStacked(context.s(S.ORG_HAZARDS), org.localizedHazards(isZh), c.danger))
        }, fullWidth())

        val relatedEqs = repo.equationsForOrganicGroup(org.id)
        if (relatedEqs.isNotEmpty()) {
            body.addView(ui.sectionHeader(context.s(S.SECTION_RELATED)), fullWidth())
            body.addView(ui.button(context.s(S.ORG_RELATED_EQUATIONS, relatedEqs.size), MiniButtonStyle.SECONDARY) { onOpenEquationsForOrganic(org.id) }, fullWidth())
            relatedEqs.take(3).forEach { eq ->
                body.addView(ui.row(eq.localizedTitle(isZh), "${eq.equation}\n${eq.localizedTextbook(isZh)}") { onOpenEquation(eq) }, fullWidth())
            }
        }
        return scaffold.page to scaffold.scroll
    }

    fun buildSolubilityPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        matrixMode: Boolean,
        byCation: Boolean,
        selectedIonIdx: Int,
        initialCrownAxis: CrownAxis,
        savedViewport: FloatArray?,
        motionEnabled: Boolean,
        contentWidthDp: Float,
        dialogStyle: MiniConfirmStyle,
        onBack: () -> Unit,
        onToggleMatrix: (Boolean) -> Unit,
        onToggleAxis: (Boolean) -> Unit,
        onSelectIon: (Int) -> Unit,
        onCrownAxisChanged: (CrownAxis) -> Unit,
        onMatrixCreated: (SolubilityMatrixView) -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ): Pair<View, ScrollView?> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val toggleBtn = ui.iconButton(
            context.getDrawable(if (matrixMode) R.drawable.ic_list else R.drawable.ic_grid)!!,
            context.s(if (matrixMode) S.SOL_MODE_LOOKUP else S.SOL_MODE_MATRIX),
        ) { onToggleMatrix(!matrixMode) }
        val sol = repo.reference.solubility
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        if (matrixMode) {
            val root = ui.page()
            root.addView(ui.header(context.s(S.SOLUBILITY_TITLE), action = toggleBtn, leadingAction = backBtn, maxLines = 1), fullWidth())
            root.addView(
                ui.makeText(context.s(S.SOL_LEGEND_SHORT), ui.tokens.dimensions.captionSp, c.muted).apply {
                    setPaddingRelative(context.dp(8), 0, context.dp(8), context.dp(3))
                    maxLines = 1
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        onShowDialog(
                            ui.dialog(
                                title = context.s(S.SOLUBILITY_TITLE),
                                message = "${context.s(S.SOL_LEGEND)}\n\n${context.s(S.SOL_TEMP_NOTE)}",
                                actions = listOf(MiniAction(context.s(S.CLOSE), MiniButtonStyle.SECONDARY) {}),
                                style = dialogStyle,
                                canceledOnTouchOutside = true,
                            ),
                        )
                    }
                },
                fullWidth(),
            )
            val statusBar = ui.makeText(context.s(S.SOL_TAP_HINT), ui.tokens.dimensions.captionSp, c.muted).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                setPaddingRelative(context.dp(8), context.dp(5), context.dp(8), context.dp(5))
                background = GradientDrawable().apply { setColor(c.surface) }
            }
            val matrix = SolubilityMatrixView(context, sol, ui.tokens) { cat, an, code ->
                statusBar.text = "$cat + $an → ${solLabel(context, code)}"
                statusBar.setTextColor(c.accent)
            }.apply {
                crownAxis = initialCrownAxis
                this.motionEnabled = motionEnabled
                restoreViewportState(savedViewport)
            }
            onMatrixCreated(matrix)
            val (controls, _) = buildCanvasControlsBar(
                context = context,
                ui = ui,
                narrow = isNarrowWatch(contentWidthDp),
                initialAxis = initialCrownAxis,
                onZoomOut = { matrix.zoomOut() },
                onZoomIn = { matrix.zoomIn() },
                onFit = { matrix.fitMatrix() },
                onAxisChanged = { next ->
                    matrix.crownAxis = next
                    onCrownAxisChanged(next)
                },
            )
            root.addView(FrameLayout(context).apply {
                addView(matrix, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            root.addView(statusBar, fullWidth())
            root.addView(controls, fullWidth())
            return root to null
        }

        val scaffold = ui.scrollPage(context.s(S.SOLUBILITY_TITLE), action = toggleBtn, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        body.addView(ui.chipStrip(listOf(
            ui.accentChip(context.s(S.SOL_PICK_CATION), byCation) { onToggleAxis(true) },
            ui.accentChip(context.s(S.SOL_PICK_ANION), !byCation) { onToggleAxis(false) },
        )), fullWidth())

        val axisList = if (byCation) sol.cations else sol.anions
        val safeIdx = selectedIonIdx.coerceIn(axisList.indices)
        body.addView(ui.chipStrip(axisList.mapIndexed { idx, ion ->
            ui.accentChip(ion.label, idx == safeIdx) { onSelectIon(idx) }
        }), fullWidth())

        if (byCation) {
            val cat = sol.cations[safeIdx]
            val rowVals = sol.matrix[cat.id].orEmpty()
            sol.anions.forEachIndexed { idx, an ->
                val code = rowVals.getOrElse(idx) { "N" }
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                body.addView(ui.itemRow(
                    "${cat.label} + ${an.label}",
                    "${cat.localizedName(isZh)} · ${an.localizedName(isZh)} — ${solLabel(context, code)}",
                    trailing = ui.badgeBox(solCodeShort(context, code), bg, fg, widthDp = 36, heightDp = 32),
                ) {}, fullWidth())
            }
        } else {
            val an = sol.anions[safeIdx]
            sol.cations.forEach { cat ->
                val code = sol.matrix[cat.id]?.getOrElse(safeIdx) { "N" } ?: "N"
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                body.addView(ui.itemRow(
                    "${cat.label} + ${an.label}",
                    "${cat.localizedName(isZh)} · ${an.localizedName(isZh)} — ${solLabel(context, code)}",
                    trailing = ui.badgeBox(solCodeShort(context, code), bg, fg, widthDp = 36, heightDp = 32),
                ) {}, fullWidth())
            }
        }
        body.addView(ui.makeText(context.s(S.SOL_TEMP_NOTE), ui.tokens.dimensions.captionSp, c.muted).apply {
            setPaddingRelative(context.dp(8), context.dp(4), context.dp(8), context.dp(4))
        }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    private fun solCodeShort(context: Context, code: String): String = context.s(
        when (code) {
            "S" -> S.SOL_CODE_S
            "SS" -> S.SOL_CODE_SS
            "I" -> S.SOL_CODE_I
            "D" -> S.SOL_CODE_D
            else -> S.SOL_CODE_N
        },
    )

    private fun solLabel(context: Context, code: String): String = context.s(
        when (code) {
            "S" -> S.SOL_LABEL_S
            "SS" -> S.SOL_LABEL_SS
            "I" -> S.SOL_LABEL_I
            "D" -> S.SOL_LABEL_D
            else -> S.SOL_LABEL_N
        },
    )

    fun buildCalculatorPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        initialFormula: String,
        onBack: () -> Unit,
        onFormulaChanged: (String) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val c = ui.tokens.colors
        val d = ui.tokens.dimensions
        val isLight = !ui.tokens.isDark
        var lastCopyText: String? = null
        var lastCopyLabel = initialFormula

        val copyBtn = ui.iconButton(context.getDrawable(R.drawable.ic_copy)!!, context.s(S.COPY)) {
            val txt = lastCopyText ?: return@iconButton
            copyToClipboard(context, lastCopyLabel, txt)
        }.apply { isEnabled = false }
        val scaffold = ui.scrollPage(context.s(S.CALC_TITLE), action = copyBtn, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val input = ui.textField(initialFormula, context.s(S.CALC_HINT), singleLine = true, inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        val resultBox = ui.column(d.spaceXs)

        fun evaluate(formula: String) {
            resultBox.removeAllViews()
            lastCopyText = null
            copyBtn.isEnabled = false
            if (formula.isBlank()) {
                resultBox.addView(ui.makeText(context.s(S.CALC_SYNTAX_HELP), d.captionSp, c.muted), fullWidth())
                return
            }
            MolarMassCalculator.calculate(formula, repo.atomicWeightsBySymbol).onSuccess { res ->
                val totalStr = String.format(Locale.US, "%.4f", res.totalMass)
                lastCopyLabel = formula
                lastCopyText = "$formula = $totalStr g/mol"
                copyBtn.isEnabled = true
                resultBox.addView(ui.card(paddingDp = 10).apply {
                    addView(ui.makeText(context.s(S.CALC_TOTAL), d.captionSp, c.muted), fullWidth())
                    addView(ui.makeText("$totalStr\u00A0${context.s(S.CALC_UNIT)}", 20, c.accent, bold = true), fullWidth())
                }, fullWidth())
                resultBox.addView(ui.sectionHeader(context.s(S.CALC_BREAKDOWN)), fullWidth())
                res.components.forEach { comp ->
                    val el = repo.elementsBySymbol[comp.symbol]
                    val name = if (el != null) "${comp.symbol} · ${el.localizedName(isZh)}" else comp.symbol
                    val massStr = String.format(Locale.US, "%.3f", comp.mass)
                    val pctStr = String.format(Locale.US, "%.2f%%", comp.percentage)
                    val style = if (el != null) ThemePalette.categoryStyle(el.category, isLight) else CategoryStyle(c.surface, c.onSurface, c.accent)
                    resultBox.addView(ui.itemRow(
                        "$name ($pctStr)",
                        context.s(S.CALC_COUNT_ATOMS, comp.count, massStr),
                        leading = ui.badgeBox(comp.symbol, style.fill, style.text, widthDp = 40, heightDp = 34),
                    ) {}, fullWidth())
                }
            }.onFailure { err ->
                resultBox.addView(ui.status(MiniStatus.ERROR, context.s(S.CALC_ERROR_INVALID, err.message ?: formula)), fullWidth())
            }
        }

        input.imeOptions = EditorInfo.IME_ACTION_DONE
        input.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val f = v.text.toString()
                onFormulaChanged(f); evaluate(f); hideIme(context, v); true
            } else false
        }
        body.addView(input, fullWidth())

        val quickTokens = arrayOf("(", ")", "[", "]", "·", "₂", "₃", "₄")
        val helperChips = ArrayList<View>(quickTokens.size + 1)
        for (sym in quickTokens) {
            helperChips.add(ui.pill(sym, c.surface, c.onSurface, description = context.s(S.CALC_INSERT_DESC, sym), minHeightDp = 34, horizontalPadDp = 10) {
                val editable = input.text
                val start = input.selectionStart.coerceAtLeast(0)
                val end = input.selectionEnd.coerceAtLeast(start)
                editable.replace(start, end, sym)
                onFormulaChanged(input.text.toString())
            })
        }
        helperChips.add(ui.pill("⌫", c.surface, c.accent, description = context.s(S.CALC_BACKSPACE), minHeightDp = 34, horizontalPadDp = 10) {
            val editable = input.text
            val start = input.selectionStart.coerceAtLeast(0)
            val end = input.selectionEnd.coerceAtLeast(start)
            if (end > start) editable.delete(start, end) else if (start > 0) editable.delete(start - 1, start)
            onFormulaChanged(input.text.toString())
        })
        body.addView(ui.chipStrip(helperChips), fullWidth())

        body.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            val calcBtn = ui.button(context.s(S.CALC_BUTTON), MiniButtonStyle.PRIMARY) {
                val f = input.text.toString()
                onFormulaChanged(f); evaluate(f); hideIme(context, input)
            }
            val clrBtn = ui.button(context.s(S.CALC_CLEAR), MiniButtonStyle.SECONDARY) {
                input.setText(""); onFormulaChanged(""); evaluate("")
            }
            addView(calcBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = context.dp(4) })
            addView(clrBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(4) })
        }, fullWidth())
        body.addView(resultBox, fullWidth())

        body.addView(ui.sectionHeader(context.s(S.CALC_PRESETS)), fullWidth())
        val presets = arrayOf("H₂O", "NaCl", "H₂SO₄", "Ca(OH)₂", "CuSO₄·5H₂O", "Al₂(SO₄)₃", "C₆H₁₂O₆", "K₃[Fe(CN)₆]")
        body.addView(ui.chipStrip(presets.map { p ->
            ui.pill(p, c.surface, c.accent) {
                input.setText(p); input.setSelection(p.length); onFormulaChanged(p); evaluate(p)
            }
        }), fullWidth())

        evaluate(initialFormula)
        return scaffold.page to scaffold.scroll
    }

    fun buildReferencePage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        onBack: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.REF_TITLE), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val ref = repo.reference

        body.addView(ui.sectionHeader(context.s(S.REF_REACTIVITY)), fullWidth())
        body.addView(ui.makeText(context.s(S.REF_REACTIVITY_SUB), ui.tokens.dimensions.captionSp, c.muted).apply {
            setPaddingRelative(context.dp(12), 0, context.dp(12), context.dp(2))
        }, fullWidth())
        ref.reactivity.forEach { item ->
            val (bg, fg) = ThemePalette.reactivityBadgeColors(item.tier, ui.tokens)
            body.addView(ui.itemRow("${item.symbol} · ${item.localizedName(isZh)}", item.localizedNote(isZh), leading = ui.badgeBox(item.symbol, bg, fg, widthDp = 42, heightDp = 34)) {}, fullWidth())
        }

        body.addView(ui.sectionHeader(context.s(S.REF_FLAMES)), fullWidth())
        ref.flameTests.forEach { fl ->
            val swatch = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(context.dp(18), context.dp(18))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(fl.colorInt) }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            body.addView(ui.itemRow("${fl.ion} · ${fl.localizedName(isZh)}", fl.localizedColor(isZh), leading = swatch) {}, fullWidth())
        }

        body.addView(ui.sectionHeader(context.s(S.REF_INDICATORS)), fullWidth())
        ref.indicators.forEach { ind ->
            body.addView(ui.card().apply {
                addView(ui.kvRow(ind.localizedName(isZh), ind.range, c.accent))
                addView(ui.makeText(context.s(S.REF_INDICATOR_FMT, ind.localizedAcid(isZh), ind.localizedBase(isZh)), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            }, fullWidth())
        }

        body.addView(ui.sectionHeader(context.s(S.REF_CONSTANTS)), fullWidth())
        ref.constants.forEach { ct ->
            body.addView(ui.itemRow("${ct.symbol}  ${ct.localizedName(isZh)}", ct.value) {
                copyToClipboard(context, ct.symbol, "${ct.symbol} = ${ct.value}")
            }, fullWidth())
        }
        return scaffold.page to scaffold.scroll
    }

    private fun settingsEntryRow(context: Context, ui: MiniUi, titleId: Int, summary: CharSequence, onClick: () -> Unit): View {
        val chevron = ImageView(context).apply {
            val size = context.dp(18)
            layoutParams = LinearLayout.LayoutParams(size, size)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_forward)
            imageTintList = ColorStateList.valueOf(ui.tokens.colors.muted)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        return ui.itemRow(title = context.s(titleId), subtitle = summary, trailing = chevron) {
            MiniHaptics.tap(chevron); onClick()
        }
    }

    fun buildSettingsHomePage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
        onOpenAppearance: () -> Unit,
        onOpenCrown: () -> Unit,
        onOpenLanguage: () -> Unit,
        onOpenTablePrefs: () -> Unit,
        onOpenAbout: () -> Unit,
        onResetDefaults: () -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.SETTINGS_TITLE), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val themeSummary = context.s(when (prefs.themeMode) {
            MiniThemeMode.DARK -> S.THEME_DARK
            MiniThemeMode.LIGHT -> S.THEME_LIGHT
            MiniThemeMode.SYSTEM -> S.THEME_SYSTEM
        })
        val crownSummary = if (!prefs.crownEnabled) {
            context.s(S.CROWN_SUMMARY_NATIVE)
        } else {
            val modeShort = context.s(when (prefs.crownMode) {
                CrownMode.STANDARD -> S.CROWN_MODE_STANDARD_SHORT
                CrownMode.VERTICAL_WHEEL -> S.CROWN_MODE_WHEEL_SHORT
                CrownMode.ROTARY_ENCODER -> S.CROWN_MODE_ROTARY_SHORT
            })
            context.s(S.CROWN_SUMMARY_CUSTOM, modeShort, prefs.crownDpPerUnit)
        }
        val langSummary = context.s(when (prefs.language) {
            AppLanguage.SYSTEM -> S.LANG_SYSTEM
            AppLanguage.ZH -> S.LANG_ZH
            AppLanguage.EN -> S.LANG_EN
        })
        val tableSummary = context.s(if (prefs.defaultGrid) S.DEFAULT_VIEW_GRID else S.DEFAULT_VIEW_LIST)
        val aboutSummary = context.s(S.ABOUT_VERSION_CODE, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        body.addView(settingsEntryRow(context, ui, S.SECTION_APPEARANCE, themeSummary, onOpenAppearance), fullWidth())
        body.addView(settingsEntryRow(context, ui, S.SECTION_CROWN, crownSummary, onOpenCrown), fullWidth())
        body.addView(settingsEntryRow(context, ui, S.SECTION_LANGUAGE, langSummary, onOpenLanguage), fullWidth())
        body.addView(settingsEntryRow(context, ui, S.SECTION_TABLE_PREFS, tableSummary, onOpenTablePrefs), fullWidth())
        body.addView(settingsEntryRow(context, ui, S.SECTION_ABOUT, aboutSummary, onOpenAbout), fullWidth())
        body.addView(ui.button(context.s(S.RESTORE_DEFAULTS), MiniButtonStyle.DANGER) {
            val style = if (prefs.fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD
            onShowDialog(ui.confirm(
                context.s(S.RESTORE_DEFAULTS), context.s(S.RESTORE_DEFAULTS_MSG),
                context.s(S.RESET), context.s(S.CANCEL), destructive = true, style = style,
            ) { prefs.resetDefaults(); onResetDefaults() })
        }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    fun buildAppearanceSettingsPage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
        onThemeOrStyleChanged: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.SECTION_APPEARANCE), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        val themes = arrayOf(MiniThemeMode.DARK, MiniThemeMode.LIGHT, MiniThemeMode.SYSTEM)
        body.addView(ui.radioGroup(
            listOf(context.s(S.THEME_DARK), context.s(S.THEME_LIGHT), context.s(S.THEME_SYSTEM)),
            themes.indexOf(prefs.themeMode).coerceAtLeast(0),
        ) { idx ->
            if (prefs.themeMode != themes[idx]) { prefs.themeMode = themes[idx]; onThemeOrStyleChanged() }
        }, fullWidth())
        body.addView(ui.motionSwitchRow(context.s(S.GRADIENT_BUTTONS), prefs.gradientPrimary && !isLight) {
            prefs.gradientPrimary = it; onThemeOrStyleChanged()
        }.apply { isEnabled = !isLight }, fullWidth())
        if (isLight) {
            body.addView(ui.makeText(context.s(S.GRADIENT_BUTTONS_DARK_ONLY), ui.tokens.dimensions.captionSp, c.muted).apply {
                setPaddingRelative(context.dp(12), 0, context.dp(12), 0)
            }, fullWidth())
        }
        body.addView(ui.motionSwitchRow(context.s(S.FULLSCREEN_DIALOGS), prefs.fullscreenDialogs) { prefs.fullscreenDialogs = it }, fullWidth())
        body.addView(ui.motionSwitchRow(context.s(S.MOTION_ENABLED), prefs.motionEnabled) { prefs.motionEnabled = it }, fullWidth())
        body.addView(ui.motionSwitchRow(context.s(S.HOME_SWIPE_PREVIEW), prefs.homeSwipePreview) { prefs.homeSwipePreview = it }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    fun buildCrownSettingsPage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
        onCrownChanged: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.SECTION_CROWN), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val crownModes = arrayOf(CrownMode.STANDARD, CrownMode.VERTICAL_WHEEL, CrownMode.ROTARY_ENCODER)
        val crownModeGroup = ui.radioGroup(
            listOf(context.s(S.CROWN_MODE_STANDARD), context.s(S.CROWN_MODE_WHEEL), context.s(S.CROWN_MODE_ROTARY)),
            crownModes.indexOf(prefs.crownMode).coerceAtLeast(0),
        ) { idx -> prefs.crownMode = crownModes[idx]; onCrownChanged() }.apply { isEnabled = prefs.crownEnabled }
        val crownSpeedRow = ui.seekRow(
            context.s(S.CROWN_SPEED), 1..10, prefs.crownDpPerUnit,
            { context.s(S.CROWN_SPEED_VALUE, it) },
        ) { prefs.crownDpPerUnit = it; onCrownChanged() }.apply { isEnabled = prefs.crownEnabled }

        body.addView(ui.motionSwitchRow(context.s(S.CROWN_ENABLED), prefs.crownEnabled) { enabled ->
            prefs.crownEnabled = enabled
            crownModeGroup.isEnabled = enabled
            crownSpeedRow.isEnabled = enabled
            onCrownChanged()
        }, fullWidth())
        body.addView(crownModeGroup, fullWidth())
        body.addView(crownSpeedRow, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    fun buildLanguageSettingsPage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
        onLanguageChanged: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.SECTION_LANGUAGE), leadingAction = backBtn, maxLines = 1)
        val langs = arrayOf(AppLanguage.SYSTEM, AppLanguage.ZH, AppLanguage.EN)
        scaffold.body.addView(ui.radioGroup(
            listOf(context.s(S.LANG_SYSTEM), context.s(S.LANG_ZH), context.s(S.LANG_EN)),
            langs.indexOf(prefs.language).coerceAtLeast(0),
        ) { idx -> if (prefs.language != langs[idx]) { prefs.language = langs[idx]; onLanguageChanged() } }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    fun buildTablePrefsPage(context: Context, ui: MiniUi, prefs: Prefs, onBack: () -> Unit): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.SECTION_TABLE_PREFS), leadingAction = backBtn, maxLines = 1)
        scaffold.body.addView(ui.radioGroup(
            listOf(context.s(S.DEFAULT_VIEW_GRID), context.s(S.DEFAULT_VIEW_LIST)),
            if (prefs.defaultGrid) 0 else 1,
        ) { idx -> prefs.defaultGrid = (idx == 0) }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    fun buildAboutPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        prefs: Prefs,
        onBack: () -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val scaffold = ui.scrollPage(context.s(S.ABOUT_TITLE), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val d = ui.tokens.dimensions
        val isLight = !ui.tokens.isDark

        body.addView(ui.card().apply {
            addView(ui.makeText(context.getString(R.string.app_name), 20, c.accent, bold = true), fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_VERSION_CODE, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), d.captionSp, c.muted), fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_PACKAGE, context.packageName), d.captionSp, c.muted), fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_DESC), d.bodySp, c.onSurface).apply { setLineSpacing(context.dp(2).toFloat(), 1f) }, fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_PRIVACY), d.captionSp, c.accent), fullWidth())
        }, fullWidth())

        body.addView(ui.button(context.s(S.CHECK_UPDATES), MiniButtonStyle.PRIMARY, useGradient = prefs.gradientPrimary && !isLight) {
            val url = S.UPDATES_URL
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                showNoBrowserDialog(context, ui, prefs, url, onShowDialog)
            } catch (_: SecurityException) {
                showNoBrowserDialog(context, ui, prefs, url, onShowDialog)
            }
        }, fullWidth())

        body.addView(ui.sectionHeader(context.s(S.ABOUT_CREDITS_HEADER)), fullWidth())
        body.addView(ui.card().apply {
            addView(ui.makeText(context.s(S.ABOUT_MINIUI), d.bodySp, c.onSurface), fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_LICENSE), d.captionSp, c.muted), fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_ORIGIN), d.bodySp, c.onSurface).apply { setLineSpacing(context.dp(2).toFloat(), 1f) }, fullWidth())
            addView(ui.makeText(context.s(S.ABOUT_DATA_NOTE, repo.equations.size, repo.ions.size, repo.organicGroups.size), d.captionSp, c.muted).apply {
                setLineSpacing(context.dp(2).toFloat(), 1f)
            }, fullWidth())
        }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    private fun showNoBrowserDialog(context: Context, ui: MiniUi, prefs: Prefs, url: String, onShowDialog: (Dialog) -> Unit) {
        val style = if (prefs.fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD
        onShowDialog(ui.dialog(
            title = context.s(S.CHECK_UPDATES),
            message = context.s(S.UPDATES_NO_HANDLER, url),
            actions = listOf(
                MiniAction(context.s(S.COPY_ADDRESS), MiniButtonStyle.PRIMARY) {
                    copyToClipboard(context, context.s(S.CHECK_UPDATES), url)
                },
                MiniAction(context.s(S.CLOSE), MiniButtonStyle.SECONDARY) {},
            ),
            style = style,
        ))
    }
}
