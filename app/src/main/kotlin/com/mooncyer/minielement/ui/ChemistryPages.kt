package com.mooncyer.minielement.ui

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import android.widget.Toast
import com.mooncyer.minielement.BuildConfig
import com.mooncyer.minielement.R
import com.mooncyer.minielement.data.ChemistryRepository
import com.mooncyer.minielement.data.ElementItem
import com.mooncyer.minielement.data.EquationItem
import com.mooncyer.minielement.data.IonTestItem
import com.mooncyer.minielement.data.MolarMassCalculator
import com.mooncyer.minielement.data.OrganicGroupItem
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
        // Per spec §3.1: place a second inline header icon only on wide rectangular screens.
        val inlineNav = !cfg.isScreenRound && !isNarrowWatch(contentWidthDp) && cfg.fontScale <= 1.3f

        val settingsBtn = ui.iconButton(context.getDrawable(R.drawable.ic_settings)!!, context.getString(R.string.nav_settings), onOpenSettings).apply {
            id = R.id.nav_settings
        }
        val headerAction = if (inlineNav) {
            val searchBtn = ui.iconButton(context.getDrawable(R.drawable.ic_search)!!, context.getString(R.string.search_title), onOpenSearch).apply {
                id = R.id.nav_search
            }
            LinearLayout(context).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                addView(searchBtn)
                addView(settingsBtn)
            }
        } else {
            settingsBtn
        }

        val scaffold = ui.scrollPage(
            context.getString(R.string.app_name),
            action = headerAction,
            maxLines = 1,
            onTitleClick = onExitApp,
        )
        val body = scaffold.body

        // Single primary CTA per MiniUI guideline (ice-blue gradient only in Dark mode).
        body.addView(
            ui.button(
                context.getString(R.string.open_periodic_table),
                MiniButtonStyle.PRIMARY,
                useGradient = prefs.gradientPrimary && !isLight,
                onClick = onOpenTable,
            ),
            fullWidth(),
        )
        body.addView(
            ui.makeText(context.getString(R.string.nav_periodic_sub), ui.tokens.dimensions.captionSp, c.muted).apply {
                gravity = Gravity.CENTER
                setPaddingRelative(context.dp(4), 0, context.dp(4), context.dp(2))
            },
            fullWidth(),
        )

        if (!inlineNav) {
            body.addView(
                ui.itemRow(
                    context.getString(R.string.nav_search),
                    context.getString(R.string.nav_search_sub),
                    leading = ui.tintedIcon(R.drawable.ic_search, c.accent),
                    onClick = onOpenSearch,
                ),
                fullWidth(),
            )
        }

        body.addView(ui.sectionHeader(context.getString(R.string.home_section_tools)), fullWidth())

        val tools = listOf(
            ui.itemRow(
                context.getString(R.string.nav_equations),
                context.getString(R.string.nav_equations_sub, repo.equations.size),
                leading = ui.tintedIcon(R.drawable.ic_equation, c.accent),
                onClick = onOpenEquations,
            ),
            ui.itemRow(
                context.getString(R.string.nav_ions),
                context.getString(R.string.nav_ions_sub, repo.ions.size),
                leading = ui.tintedIcon(R.drawable.ic_ion, c.accent),
                onClick = onOpenIons,
            ),
            ui.itemRow(
                context.getString(R.string.nav_organic),
                context.getString(R.string.nav_organic_sub, repo.organicGroups.size),
                leading = ui.tintedIcon(R.drawable.ic_organic, c.accent),
                onClick = onOpenOrganic,
            ),
            ui.itemRow(
                context.getString(R.string.nav_solubility),
                context.getString(R.string.nav_solubility_sub),
                leading = ui.tintedIcon(R.drawable.ic_solubility, c.accent),
                onClick = onOpenSolubility,
            ),
            ui.itemRow(
                context.getString(R.string.nav_calculator),
                context.getString(R.string.nav_calculator_sub),
                leading = ui.tintedIcon(R.drawable.ic_calc, c.accent),
                onClick = onOpenCalculator,
            ),
            ui.itemRow(
                context.getString(R.string.nav_reference),
                context.getString(R.string.nav_reference_sub),
                leading = ui.tintedIcon(R.drawable.ic_reference, c.accent),
                onClick = onOpenReference,
            ),
            ui.itemRow(
                context.getString(R.string.nav_about),
                context.getString(R.string.about_version, BuildConfig.VERSION_NAME),
                leading = ui.tintedIcon(R.drawable.ic_info, c.muted),
                onClick = onOpenAbout,
            ),
        )
        val cols = adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3)
        if (cols <= 1) {
            tools.forEach { body.addView(it, fullWidth()) }
        } else {
            ui.addResponsiveGrid(body, tools, cols, gapDp = 6)
        }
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.search_title), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        val input = ui.textField(
            initialText = initialQuery,
            hint = context.getString(R.string.search_hint),
            singleLine = true,
            inputType = InputType.TYPE_CLASS_TEXT,
        ).apply {
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                    hideIme(context, v)
                    true
                } else {
                    false
                }
            }
        }
        val clearBtn = ui.iconButton(context.getDrawable(R.drawable.ic_close)!!, context.getString(R.string.clear_search)) {
            input.setText("")
            input.requestFocus()
        }.apply {
            visibility = if (initialQuery.isNotEmpty()) View.VISIBLE else View.GONE
        }
        val inputRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(input, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(clearBtn, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                marginStart = context.dp(4)
            })
        }

        val resultsBox = ui.column(ui.tokens.dimensions.spaceXs)
        body.addView(inputRow, fullWidth())
        body.addView(resultsBox, fullWidth())

        val cap = 30
        fun populate(query: String) {
            clearBtn.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
            resultsBox.removeAllViews()
            if (query.isBlank()) {
                resultsBox.addView(
                    ui.status(MiniStatus.EMPTY, context.getString(R.string.search_title), context.getString(R.string.search_tip)),
                    fullWidth(),
                )
                return
            }
            val res = repo.search(query)
            if (res.isEmpty) {
                resultsBox.addView(ui.status(MiniStatus.EMPTY, context.getString(R.string.no_results)), fullWidth())
                return
            }
            if (res.elements.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.getString(R.string.search_section_elements)} (${res.elements.size})"), fullWidth())
                res.elements.take(cap).forEach { el ->
                    resultsBox.addView(PeriodicPages.elementRow(context, ui, el, isZh, isLight, onOpenElement), fullWidth())
                }
                if (res.elements.size > cap) {
                    resultsBox.addView(ui.makeText(context.getString(R.string.search_truncated, cap, res.elements.size), ui.tokens.dimensions.captionSp, c.muted).apply {
                        setPaddingRelative(context.dp(12), 0, context.dp(12), context.dp(2))
                    }, fullWidth())
                }
            }
            if (res.equations.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.getString(R.string.search_section_equations)} (${res.equations.size})"), fullWidth())
                res.equations.take(cap).forEach { eq ->
                    resultsBox.addView(ui.row(eq.localizedTitle(isZh), "${eq.equation}\n${eq.localizedTextbook(isZh)}") { onOpenEquation(eq) }, fullWidth())
                }
                if (res.equations.size > cap) {
                    resultsBox.addView(ui.makeText(context.getString(R.string.search_truncated, cap, res.equations.size), ui.tokens.dimensions.captionSp, c.muted).apply {
                        setPaddingRelative(context.dp(12), 0, context.dp(12), context.dp(2))
                    }, fullWidth())
                }
            }
            if (res.ions.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.getString(R.string.search_section_ions)} (${res.ions.size})"), fullWidth())
                res.ions.forEach { ion ->
                    resultsBox.addView(ui.row("${ion.ion}  ${ion.localizedName(isZh)}", context.getString(R.string.ion_methods_count, ion.methods.size)) { onOpenIon(ion) }, fullWidth())
                }
            }
            if (res.organic.isNotEmpty()) {
                resultsBox.addView(ui.sectionHeader("${context.getString(R.string.search_section_organic)} (${res.organic.size})"), fullWidth())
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
                onQueryChanged(q)
                populate(q)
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val organicFilterItem = organicGroupFilter?.let { repo.organicGroupsById[it] }
        val title = when {
            elementSymbolFilter != null -> "${context.getString(R.string.equations_title)} · $elementSymbolFilter"
            organicFilterItem != null -> "${context.getString(R.string.equations_title)} · ${organicFilterItem.formula}"
            else -> context.getString(R.string.equations_title)
        }
        val scaffold = ui.scrollPage(title, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val narrow = isNarrowWatch(contentWidthDp)

        if (elementSymbolFilter != null || organicGroupFilter != null) {
            body.addView(
                ui.pill(context.getString(R.string.eq_all_groups) + "  ×", c.surface, c.accent, onClick = onClearFilter),
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
            )
        } else {
            val domains = listOf(
                "all" to R.string.eq_domain_all,
                "junior" to R.string.eq_domain_junior,
                "inorganic" to R.string.eq_domain_inorganic,
                "principle" to R.string.eq_domain_principle,
                "organic" to R.string.eq_domain_organic,
            )
            val domainChips = domains.map { (key, res) ->
                val active = selectedDomain == key
                ui.pill(
                    context.getString(res),
                    if (active) c.accent else c.surface,
                    if (active) c.onAccent else c.onSurface,
                    selected = active,
                ) { onDomainSelected(key) }
            }
            body.addView(ui.chipStrip(domainChips), fullWidth())

            val subOptions = ArrayList<Pair<String, String>>()
            subOptions.add("all" to context.getString(R.string.eq_all_groups))
            if (selectedDomain == "all") {
                for ((tbZh, tbEn) in repo.equationTextbooks) {
                    val shortLabel = if (isZh) tbZh.removePrefix("人教版") else tbEn.removePrefix("PEP ")
                    subOptions.add("tb:$tbZh" to shortLabel)
                }
            } else {
                for ((gid, gzh, gen) in repo.equationGroupsForDomain(selectedDomain)) {
                    subOptions.add(gid to if (isZh) gzh else gen)
                }
            }

            if (narrow) {
                // Save ~36dp vertically on 248dp watches by collapsing the secondary filter into a single-tap menu pill.
                val currentLabel = subOptions.firstOrNull { it.first == selectedGroup }?.second
                    ?: context.getString(R.string.eq_all_groups)
                val pillText = context.getString(
                    if (selectedDomain == "all") R.string.eq_filter_textbook else R.string.eq_filter_group,
                    currentLabel,
                )
                val dlgTitle = context.getString(
                    if (selectedDomain == "all") R.string.eq_select_textbook else R.string.eq_select_group,
                )
                body.addView(
                    ui.pill(
                        pillText,
                        if (selectedGroup == "all") c.surface else c.surface,
                        c.accent,
                        selected = selectedGroup != "all",
                    ) {
                        val ref = arrayOfNulls<Dialog>(1)
                        val listCol = ui.column(ui.tokens.dimensions.spaceXs)
                        for ((key, lbl) in subOptions) {
                            listCol.addView(ui.selectionRow(lbl, key == selectedGroup) {
                                ref[0]?.dismiss()
                                if (key != selectedGroup) onGroupSelected(key)
                            }, fullWidth())
                        }
                        val dlg = ui.dialog(
                            title = dlgTitle,
                            content = listCol,
                            actions = listOf(MiniAction(context.getString(R.string.close), MiniButtonStyle.SECONDARY) {}),
                            style = dialogStyle,
                            canceledOnTouchOutside = true,
                        )
                        ref[0] = dlg
                        onShowDialog(dlg)
                    },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            } else {
                val subChips = subOptions.map { (key, lbl) ->
                    val active = selectedGroup == key
                    ui.pill(
                        lbl,
                        if (active) c.accent else c.surface,
                        if (active) c.onAccent else c.onSurface,
                        selected = active,
                    ) { onGroupSelected(key) }
                }
                body.addView(ui.chipStrip(subChips), fullWidth())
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
            body.addView(ui.status(MiniStatus.EMPTY, context.getString(R.string.no_results)), fullWidth())
            return scaffold.page to scaffold.scroll
        }
        body.addView(ui.sectionHeader(context.getString(R.string.eq_count, items.size)), fullWidth())
        val cfg = context.resources.configuration
        val cols = adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 2)
        val rows = items.map { eq ->
            ui.row(eq.localizedTitle(isZh), "${eq.equation}\n${eq.localizedTextbook(isZh)}") { onEquationClick(eq) }
        }
        if (cols <= 1) rows.forEach { body.addView(it, fullWidth()) } else ui.addResponsiveGrid(body, rows, cols, 6)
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val copyBtn = ui.iconButton(context.getDrawable(R.drawable.ic_copy)!!, context.getString(R.string.eq_copy)) {
            val txt = buildString {
                append(eq.localizedTitle(isZh)).append('\n').append(eq.equation)
                if (eq.ionicEquation.isNotEmpty()) append('\n').append(eq.ionicEquation)
            }
            copyToClipboard(context, eq.localizedTitle(isZh), txt)
        }
        val scaffold = ui.scrollPage(eq.localizedTitle(isZh), action = copyBtn, leadingAction = backBtn)
        val body = scaffold.body
        val c = ui.tokens.colors
        val isLight = !ui.tokens.isDark

        body.addView(ui.card().apply {
            addView(ui.makeText(context.getString(R.string.eq_molecular), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            addView(ui.makeText(eq.equation, 16, c.accent, bold = true).apply { setLineSpacing(context.dp(2).toFloat(), 1f) }, fullWidth())
        }, fullWidth())

        body.addView(ui.card().apply {
            addView(ui.makeText(context.getString(R.string.eq_ionic), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            if (eq.ionicEquation.isNotEmpty()) {
                addView(ui.makeText(eq.ionicEquation, ui.tokens.dimensions.bodySp, c.onSurface, bold = true).apply {
                    setLineSpacing(context.dp(2).toFloat(), 1f)
                }, fullWidth())
            } else {
                addView(ui.makeText(context.getString(R.string.eq_ionic_na), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            }
        }, fullWidth())

        body.addView(ui.card().apply {
            val tb = eq.localizedTextbook(isZh)
            if (tb.isNotEmpty()) {
                addView(ui.kvRow(context.getString(R.string.eq_textbook), tb, c.accent))
            }
            addView(ui.kvRow(context.getString(R.string.eq_category), eq.localizedGroup(isZh)))
            addView(ui.kvRow(context.getString(R.string.eq_conditions), eq.localizedConditions(isZh)))
            addView(ui.kvRow(context.getString(R.string.eq_type), eq.localizedType(isZh)))
            addView(ui.kvStacked(context.getString(R.string.eq_phenomenon), eq.localizedPhenomenon(isZh)))
        }, fullWidth())

        val linkedOrganic = eq.organicGroups.mapNotNull { repo.organicGroupsById[it] }
        if (linkedOrganic.isNotEmpty()) {
            val (bg, fg) = ThemePalette.organicBadgeColors(isLight)
            body.addView(ui.sectionHeader(context.getString(R.string.eq_related_organic)), fullWidth())
            body.addView(
                ui.chipStrip(linkedOrganic.map { og ->
                    ui.pill("${og.localizedName(isZh)} ${og.formula}", bg, fg) { onOpenOrganic(og) }
                }),
                fullWidth(),
            )
        }

        val linkedElements = eq.elements.mapNotNull { repo.elementsBySymbol[it] }
        if (linkedElements.isNotEmpty()) {
            body.addView(ui.sectionHeader(context.getString(R.string.eq_related_elements)), fullWidth())
            body.addView(
                ui.chipStrip(linkedElements.map { el ->
                    val style = ThemePalette.categoryStyle(el.category, isLight)
                    ui.pill("${el.symbol} ${el.localizedName(isZh)}", style.fill, style.text) { onOpenElement(el) }
                }),
                fullWidth(),
            )
        }
        return scaffold.page to scaffold.scroll
    }

    fun buildIonsListPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        filterTab: Int, // 0 all, 1 cations, 2 anions
        contentWidthDp: Float,
        onBack: () -> Unit,
        onTabChanged: (Int) -> Unit,
        onIonClick: (IonTestItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.ions_title), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val isLight = !ui.tokens.isDark

        val chips = listOf(0 to R.string.filter_all, 1 to R.string.ions_cations, 2 to R.string.ions_anions).map { (tab, res) ->
            val active = tab == filterTab
            ui.pill(
                context.getString(res),
                if (active) c.accent else c.surface,
                if (active) c.onAccent else c.onSurface,
                selected = active,
            ) { onTabChanged(tab) }
        }
        body.addView(ui.chipStrip(chips), fullWidth())

        val items = when (filterTab) {
            1 -> repo.ions.filter { it.isCation }
            2 -> repo.ions.filter { !it.isCation }
            else -> repo.ions
        }
        val rows = items.map { ion ->
            val (bg, fg) = ThemePalette.ionBadgeColors(ion.isCation, isLight)
            ui.itemRow(
                ion.localizedName(isZh),
                context.getString(R.string.ion_methods_count, ion.methods.size),
                leading = ui.badgeBox(ion.ion, bg, fg, widthDp = 48, heightDp = 36),
            ) { onIonClick(ion) }
        }
        val cfg = context.resources.configuration
        val cols = adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3)
        if (cols <= 1) rows.forEach { body.addView(it, fullWidth()) } else ui.addResponsiveGrid(body, rows, cols, 6)
        return scaffold.page to scaffold.scroll
    }

    fun buildIonDetailPage(
        context: Context,
        ui: MiniUi,
        ion: IonTestItem,
        isZh: Boolean,
        onBack: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage("${ion.ion}  ${ion.localizedName(isZh)}", leadingAction = backBtn)
        val body = scaffold.body
        val c = ui.tokens.colors

        val flame = ion.localizedFlame(isZh)
        if (flame != "无" && flame != "None") {
            body.addView(ui.card().apply {
                addView(ui.kvRow(context.getString(R.string.ion_flame), flame, c.accent))
            }, fullWidth())
        }
        ion.methods.forEachIndexed { idx, method ->
            body.addView(ui.sectionHeader("${idx + 1}. ${method.localizedTitle(isZh)}"), fullWidth())
            body.addView(ui.card().apply {
                addView(ui.kvStacked(context.getString(R.string.ion_reagent), method.localizedReagent(isZh)))
                addView(ui.kvStacked(context.getString(R.string.ion_observation), method.localizedObservation(isZh)))
                if (method.equation.isNotEmpty()) {
                    addView(ui.kvStacked(context.getString(R.string.ion_equation), method.equation, c.accent))
                }
                val note = method.localizedNote(isZh)
                if (note.isNotEmpty()) {
                    addView(ui.kvStacked(context.getString(R.string.ion_note), note, c.muted))
                }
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.organic_title), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val isLight = !ui.tokens.isDark
        val (bg, fg) = ThemePalette.organicBadgeColors(isLight)
        val rows = repo.organicGroups.map { g ->
            val eqCount = repo.equationsForOrganicGroup(g.id).size
            ui.itemRow(
                g.localizedName(isZh),
                "${g.formula} · ${context.getString(R.string.eq_count, eqCount)}",
                leading = ui.badgeBox(g.formula, bg, fg, widthDp = 56, heightDp = 36),
            ) { onGroupClick(g) }
        }
        val cfg = context.resources.configuration
        val cols = adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3)
        if (cols <= 1) rows.forEach { body.addView(it, fullWidth()) } else ui.addResponsiveGrid(body, rows, cols, 6)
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(org.localizedName(isZh), leadingAction = backBtn)
        val body = scaffold.body
        val c = ui.tokens.colors

        body.addView(ui.card().apply {
            addView(ui.makeText(org.formula, 22, c.accent, bold = true).apply { gravity = Gravity.CENTER }, fullWidth())
            addView(ui.makeText(org.structure, ui.tokens.dimensions.bodySp, c.muted).apply { gravity = Gravity.CENTER }, fullWidth())
        }, fullWidth())

        body.addView(ui.card().apply {
            addView(ui.kvRow(context.getString(R.string.org_mass), org.groupMass))
            addView(ui.kvRow(context.getString(R.string.org_polarity), org.localizedPolarity(isZh)))
            addView(ui.kvStacked(context.getString(R.string.org_example), org.example))
            addView(ui.kvStacked(context.getString(R.string.org_solubility), org.localizedSolubility(isZh)))
            addView(ui.kvStacked(context.getString(R.string.org_reactions), org.localizedReactions(isZh)))
            addView(ui.kvStacked(context.getString(R.string.org_test), org.localizedTest(isZh), c.accent))
            addView(ui.kvStacked(context.getString(R.string.org_uses), org.localizedUses(isZh)))
            addView(ui.kvStacked(context.getString(R.string.org_hazards), org.localizedHazards(isZh), c.danger))
        }, fullWidth())

        val relatedEqs = repo.equationsForOrganicGroup(org.id)
        if (relatedEqs.isNotEmpty()) {
            body.addView(ui.sectionHeader(context.getString(R.string.section_related)), fullWidth())
            body.addView(
                ui.button(
                    context.getString(R.string.org_related_equations, relatedEqs.size),
                    MiniButtonStyle.SECONDARY,
                ) { onOpenEquationsForOrganic(org.id) },
                fullWidth(),
            )
            relatedEqs.take(3).forEach { eq ->
                body.addView(
                    ui.row(eq.localizedTitle(isZh), "${eq.equation}\n${eq.localizedTextbook(isZh)}") {
                        onOpenEquation(eq)
                    },
                    fullWidth(),
                )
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val toggleBtn = ui.iconButton(
            context.getDrawable(if (matrixMode) R.drawable.ic_list else R.drawable.ic_grid)!!,
            context.getString(if (matrixMode) R.string.sol_mode_lookup else R.string.sol_mode_matrix),
        ) { onToggleMatrix(!matrixMode) }
        val sol = repo.reference.solubility
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        if (matrixMode) {
            val root = ui.page()
            root.addView(ui.header(context.getString(R.string.solubility_title), action = toggleBtn, leadingAction = backBtn, maxLines = 1), fullWidth())
            root.addView(
                ui.makeText(context.getString(R.string.sol_legend_short), ui.tokens.dimensions.captionSp, c.muted).apply {
                    setPaddingRelative(context.dp(8), 0, context.dp(8), context.dp(3))
                    maxLines = 1
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        val dlg = ui.dialog(
                            title = context.getString(R.string.solubility_title),
                            message = "${context.getString(R.string.sol_legend)}\n\n${context.getString(R.string.sol_temp_note)}",
                            actions = listOf(MiniAction(context.getString(R.string.close), MiniButtonStyle.SECONDARY) {}),
                            style = dialogStyle,
                            canceledOnTouchOutside = true,
                        )
                        onShowDialog(dlg)
                    }
                },
                fullWidth(),
            )
            // Inline live status bar replaces Toast (which gets clipped on small watch screens).
            val statusBar = ui.makeText(context.getString(R.string.sol_tap_hint), ui.tokens.dimensions.captionSp, c.muted, bold = false).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                setPaddingRelative(context.dp(8), context.dp(5), context.dp(8), context.dp(5))
                background = GradientDrawable().apply {
                    setColor(c.surface)
                }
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
            root.addView(FrameLayout(context).apply {
                addView(matrix, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            root.addView(statusBar, fullWidth())

            val narrow = isNarrowWatch(contentWidthDp)
            var axis = initialCrownAxis
            fun axisTextLong(a: CrownAxis) = context.getString(
                when (a) {
                    CrownAxis.Y -> R.string.crown_axis_y
                    CrownAxis.X -> R.string.crown_axis_x
                    CrownAxis.ZOOM -> R.string.crown_axis_zoom
                },
            )
            fun axisTextShort(a: CrownAxis) = when (a) {
                CrownAxis.Y -> "↕ ${context.getString(R.string.crown_axis_y_short)}"
                CrownAxis.X -> "↔ ${context.getString(R.string.crown_axis_x_short)}"
                CrownAxis.ZOOM -> "± ${context.getString(R.string.crown_axis_zoom_short)}"
            }
            lateinit var axisPill: android.widget.TextView
            fun cycleAxis() {
                axis = when (axis) {
                    CrownAxis.Y -> CrownAxis.X
                    CrownAxis.X -> CrownAxis.ZOOM
                    CrownAxis.ZOOM -> CrownAxis.Y
                }
                matrix.crownAxis = axis
                axisPill.text = if (narrow) axisTextShort(axis) else axisTextLong(axis)
                axisPill.contentDescription = axisTextLong(axis)
                onCrownAxisChanged(axis)
            }
            axisPill = ui.pill(
                label = if (narrow) axisTextShort(axis) else axisTextLong(axis),
                fillColor = c.surface,
                textColor = c.accent,
                description = axisTextLong(axis),
                minHeightDp = if (narrow) 34 else 36,
                horizontalPadDp = if (narrow) 10 else 12,
                onClick = ::cycleAxis,
            )
            val btnSizeDp = if (narrow) 34 else 36
            val gapDp = if (narrow) 4 else 6
            val controls = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                val vPad = context.dp(3)
                val hPad = context.dp(4)
                setPaddingRelative(hPad, vPad, hPad, vPad)
                fun addCtrl(view: View, addGap: Boolean, fixedSizeDp: Int = 0, weight: Float = 0f) {
                    val lp = when {
                        fixedSizeDp > 0 -> LinearLayout.LayoutParams(context.dp(fixedSizeDp), context.dp(fixedSizeDp))
                        weight > 0f -> LinearLayout.LayoutParams(0, WRAP_CONTENT, weight)
                        else -> LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
                    }
                    if (addGap) lp.marginStart = context.dp(gapDp)
                    addView(view, lp)
                }
                addCtrl(PeriodicPages.compactIconBtn(context, ui, R.drawable.ic_zoom_out, R.string.zoom_out, btnSizeDp) { matrix.zoomOut() }, addGap = false, fixedSizeDp = btnSizeDp)
                addCtrl(PeriodicPages.compactIconBtn(context, ui, R.drawable.ic_zoom_in, R.string.zoom_in, btnSizeDp) { matrix.zoomIn() }, addGap = true, fixedSizeDp = btnSizeDp)
                addCtrl(PeriodicPages.compactIconBtn(context, ui, R.drawable.ic_fit, R.string.zoom_fit, btnSizeDp) { matrix.fitMatrix() }, addGap = true, fixedSizeDp = btnSizeDp)
                addCtrl(axisPill, addGap = true, weight = if (narrow) 1f else 0f)
            }
            root.addView(controls, fullWidth())
            return root to null
        }

        val scaffold = ui.scrollPage(context.getString(R.string.solubility_title), action = toggleBtn, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        body.addView(
            ui.chipStrip(
                listOf(
                    ui.pill(context.getString(R.string.sol_pick_cation), if (byCation) c.accent else c.surface, if (byCation) c.onAccent else c.onSurface, selected = byCation) { onToggleAxis(true) },
                    ui.pill(context.getString(R.string.sol_pick_anion), if (!byCation) c.accent else c.surface, if (!byCation) c.onAccent else c.onSurface, selected = !byCation) { onToggleAxis(false) },
                )
            ),
            fullWidth(),
        )

        val axisList = if (byCation) sol.cations else sol.anions
        val safeIdx = selectedIonIdx.coerceIn(axisList.indices)
        body.addView(
            ui.chipStrip(axisList.mapIndexed { idx, ion ->
                val active = idx == safeIdx
                ui.pill(ion.label, if (active) c.accent else c.surface, if (active) c.onAccent else c.onSurface, selected = active) {
                    onSelectIon(idx)
                }
            }),
            fullWidth(),
        )

        if (byCation) {
            val cat = sol.cations[safeIdx]
            val rowVals = sol.matrix[cat.id].orEmpty()
            sol.anions.forEachIndexed { idx, an ->
                val code = rowVals.getOrElse(idx) { "N" }
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                body.addView(
                    ui.itemRow(
                        "${cat.label} + ${an.label}",
                        "${cat.localizedName(isZh)} · ${an.localizedName(isZh)} — ${solLabel(context, code)}",
                        trailing = ui.badgeBox(solCodeShort(context, code), bg, fg, widthDp = 36, heightDp = 32),
                    ) {},
                    fullWidth(),
                )
            }
        } else {
            val an = sol.anions[safeIdx]
            sol.cations.forEach { cat ->
                val code = sol.matrix[cat.id]?.getOrElse(safeIdx) { "N" } ?: "N"
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                body.addView(
                    ui.itemRow(
                        "${cat.label} + ${an.label}",
                        "${cat.localizedName(isZh)} · ${an.localizedName(isZh)} — ${solLabel(context, code)}",
                        trailing = ui.badgeBox(solCodeShort(context, code), bg, fg, widthDp = 36, heightDp = 32),
                    ) {},
                    fullWidth(),
                )
            }
        }
        body.addView(ui.makeText(context.getString(R.string.sol_temp_note), ui.tokens.dimensions.captionSp, c.muted).apply {
            setPaddingRelative(context.dp(8), context.dp(4), context.dp(8), context.dp(4))
        }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    private fun solCodeShort(context: Context, code: String): String = context.getString(
        when (code) {
            "S" -> R.string.sol_code_s
            "SS" -> R.string.sol_code_ss
            "I" -> R.string.sol_code_i
            "D" -> R.string.sol_code_d
            else -> R.string.sol_code_n
        }
    )

    private fun solLabel(context: Context, code: String): String = context.getString(
        when (code) {
            "S" -> R.string.sol_label_s
            "SS" -> R.string.sol_label_ss
            "I" -> R.string.sol_label_i
            "D" -> R.string.sol_label_d
            else -> R.string.sol_label_n
        }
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val c = ui.tokens.colors
        val isLight = !ui.tokens.isDark
        var lastCopyText: String? = null
        var lastCopyLabel = initialFormula

        val copyBtn = ui.iconButton(context.getDrawable(R.drawable.ic_copy)!!, context.getString(R.string.copy)) {
            val txt = lastCopyText ?: return@iconButton
            copyToClipboard(context, lastCopyLabel, txt)
        }.apply { isEnabled = false }

        val scaffold = ui.scrollPage(context.getString(R.string.calc_title), action = copyBtn, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val input = ui.textField(
            initialText = initialFormula,
            hint = context.getString(R.string.calc_hint),
            singleLine = true,
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
        )
        val resultBox = ui.column(ui.tokens.dimensions.spaceXs)

        fun evaluate(formula: String) {
            resultBox.removeAllViews()
            lastCopyText = null
            copyBtn.isEnabled = false
            if (formula.isBlank()) {
                resultBox.addView(ui.makeText(context.getString(R.string.calc_syntax_help), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
                return
            }
            val parsed = MolarMassCalculator.calculate(formula, repo.atomicWeightsBySymbol)
            parsed.onSuccess { res ->
                val totalStr = String.format(Locale.US, "%.4f", res.totalMass)
                lastCopyLabel = formula
                lastCopyText = "$formula = $totalStr g/mol"
                copyBtn.isEnabled = true
                resultBox.addView(ui.card(paddingDp = 10).apply {
                    addView(ui.makeText(context.getString(R.string.calc_total), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
                    addView(ui.makeText("$totalStr\u00A0${context.getString(R.string.calc_unit)}", 20, c.accent, bold = true), fullWidth())
                }, fullWidth())
                resultBox.addView(ui.sectionHeader(context.getString(R.string.calc_breakdown)), fullWidth())
                res.components.forEach { comp ->
                    val el = repo.elementsBySymbol[comp.symbol]
                    val name = if (el != null) "${comp.symbol} · ${el.localizedName(isZh)}" else comp.symbol
                    val massStr = String.format(Locale.US, "%.3f", comp.mass)
                    val pctStr = String.format(Locale.US, "%.2f%%", comp.percentage)
                    val style = if (el != null) ThemePalette.categoryStyle(el.category, isLight) else CategoryStyle(c.surface, c.onSurface, c.accent)
                    resultBox.addView(
                        ui.itemRow(
                            "$name ($pctStr)",
                            context.getString(R.string.calc_count_atoms, comp.count, massStr),
                            leading = ui.badgeBox(comp.symbol, style.fill, style.text, widthDp = 40, heightDp = 34),
                        ) {},
                        fullWidth(),
                    )
                }
            }.onFailure { err ->
                resultBox.addView(
                    ui.status(MiniStatus.ERROR, context.getString(R.string.calc_error_invalid, err.message ?: formula)),
                    fullWidth(),
                )
            }
        }

        input.imeOptions = EditorInfo.IME_ACTION_DONE
        input.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val f = v.text.toString()
                onFormulaChanged(f)
                evaluate(f)
                hideIme(context, v)
                true
            } else {
                false
            }
        }

        body.addView(input, fullWidth())

        // Watch IME helper strip: quick-insert chemical symbols & backspace (spec §3.4).
        val quickTokens = listOf("(", ")", "[", "]", "·", "₂", "₃", "₄")
        val helperChips = ArrayList<View>(quickTokens.size + 1)
        quickTokens.forEach { sym ->
            helperChips.add(
                ui.pill(
                    sym,
                    c.surface,
                    c.onSurface,
                    description = context.getString(R.string.calc_insert_desc, sym),
                    minHeightDp = 34,
                    horizontalPadDp = 10,
                ) {
                    val editable = input.text
                    val start = input.selectionStart.coerceAtLeast(0)
                    val end = input.selectionEnd.coerceAtLeast(start)
                    editable.replace(start, end, sym)
                    val f = input.text.toString()
                    onFormulaChanged(f)
                }
            )
        }
        helperChips.add(
            ui.pill(
                "⌫",
                c.surface,
                c.accent,
                description = context.getString(R.string.calc_backspace),
                minHeightDp = 34,
                horizontalPadDp = 10,
            ) {
                val editable = input.text
                val start = input.selectionStart.coerceAtLeast(0)
                val end = input.selectionEnd.coerceAtLeast(start)
                if (end > start) {
                    editable.delete(start, end)
                } else if (start > 0) {
                    editable.delete(start - 1, start)
                }
                onFormulaChanged(input.text.toString())
            }
        )
        body.addView(ui.chipStrip(helperChips), fullWidth())

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            val calcBtn = ui.button(context.getString(R.string.calc_button), MiniButtonStyle.PRIMARY) {
                val f = input.text.toString()
                onFormulaChanged(f)
                evaluate(f)
                hideIme(context, input)
            }
            val clrBtn = ui.button(context.getString(R.string.calc_clear), MiniButtonStyle.SECONDARY) {
                input.setText("")
                onFormulaChanged("")
                evaluate("")
            }
            addView(calcBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = context.dp(4) })
            addView(clrBtn, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(4) })
        }
        body.addView(btnRow, fullWidth())
        body.addView(resultBox, fullWidth())

        body.addView(ui.sectionHeader(context.getString(R.string.calc_presets)), fullWidth())
        val presets = listOf("H₂O", "NaCl", "H₂SO₄", "Ca(OH)₂", "CuSO₄·5H₂O", "Al₂(SO₄)₃", "C₆H₁₂O₆", "K₃[Fe(CN)₆]")
        body.addView(
            ui.chipStrip(presets.map { p ->
                ui.pill(p, c.surface, c.accent) {
                    input.setText(p)
                    input.setSelection(p.length)
                    onFormulaChanged(p)
                    evaluate(p)
                }
            }),
            fullWidth(),
        )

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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.ref_title), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val ref = repo.reference

        body.addView(ui.sectionHeader(context.getString(R.string.ref_reactivity)), fullWidth())
        body.addView(ui.makeText(context.getString(R.string.ref_reactivity_sub), ui.tokens.dimensions.captionSp, c.muted).apply {
            setPaddingRelative(context.dp(12), 0, context.dp(12), context.dp(2))
        }, fullWidth())
        ref.reactivity.forEach { item ->
            val (bg, fg) = ThemePalette.reactivityBadgeColors(item.tier, ui.tokens)
            body.addView(
                ui.itemRow(
                    "${item.symbol} · ${item.localizedName(isZh)}",
                    item.localizedNote(isZh),
                    leading = ui.badgeBox(item.symbol, bg, fg, widthDp = 42, heightDp = 34),
                ) {},
                fullWidth(),
            )
        }

        body.addView(ui.sectionHeader(context.getString(R.string.ref_flames)), fullWidth())
        ref.flameTests.forEach { fl ->
            val swatch = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(context.dp(18), context.dp(18))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(fl.colorInt)
                }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            body.addView(ui.itemRow("${fl.ion} · ${fl.localizedName(isZh)}", fl.localizedColor(isZh), leading = swatch) {}, fullWidth())
        }

        body.addView(ui.sectionHeader(context.getString(R.string.ref_indicators)), fullWidth())
        ref.indicators.forEach { ind ->
            body.addView(ui.card().apply {
                addView(ui.kvRow(ind.localizedName(isZh), ind.range, c.accent))
                addView(ui.makeText(
                    context.getString(R.string.ref_indicator_fmt, ind.localizedAcid(isZh), ind.localizedBase(isZh)),
                    ui.tokens.dimensions.captionSp, c.muted,
                ), fullWidth())
            }, fullWidth())
        }

        body.addView(ui.sectionHeader(context.getString(R.string.ref_constants)), fullWidth())
        ref.constants.forEach { ct ->
            body.addView(ui.itemRow("${ct.symbol}  ${ct.localizedName(isZh)}", ct.value) {
                copyToClipboard(context, ct.symbol, "${ct.symbol} = ${ct.value}")
            }, fullWidth())
        }
        return scaffold.page to scaffold.scroll
    }

    private fun settingsEntryRow(
        context: Context,
        ui: MiniUi,
        titleRes: Int,
        summary: CharSequence,
        onClick: () -> Unit,
    ): View {
        val chevron = ImageView(context).apply {
            val size = context.dp(18)
            layoutParams = LinearLayout.LayoutParams(size, size)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_forward)
            imageTintList = android.content.res.ColorStateList.valueOf(ui.tokens.colors.muted)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        return ui.itemRow(
            title = context.getString(titleRes),
            subtitle = summary,
            trailing = chevron,
            onClick = {
                MiniHaptics.tap(chevron)
                onClick()
            },
        )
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.settings_title), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val themeSummary = context.getString(
            when (prefs.themeMode) {
                MiniThemeMode.DARK -> R.string.theme_dark
                MiniThemeMode.LIGHT -> R.string.theme_light
                MiniThemeMode.SYSTEM -> R.string.theme_system
            },
        )
        val crownSummary = if (!prefs.crownEnabled) {
            context.getString(R.string.crown_summary_native)
        } else {
            val modeShort = context.getString(
                when (prefs.crownMode) {
                    CrownMode.STANDARD -> R.string.crown_mode_standard_short
                    CrownMode.VERTICAL_WHEEL -> R.string.crown_mode_wheel_short
                    CrownMode.ROTARY_ENCODER -> R.string.crown_mode_rotary_short
                },
            )
            context.getString(R.string.crown_summary_custom, modeShort, prefs.crownDpPerUnit)
        }
        val langSummary = context.getString(
            when (prefs.language) {
                AppLanguage.SYSTEM -> R.string.lang_system
                AppLanguage.ZH -> R.string.lang_zh
                AppLanguage.EN -> R.string.lang_en
            },
        )
        val tableSummary = context.getString(if (prefs.defaultGrid) R.string.default_view_grid else R.string.default_view_list)
        val aboutSummary = context.getString(R.string.about_version_code, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)

        body.addView(settingsEntryRow(context, ui, R.string.section_appearance, themeSummary, onOpenAppearance), fullWidth())
        body.addView(settingsEntryRow(context, ui, R.string.section_crown, crownSummary, onOpenCrown), fullWidth())
        body.addView(settingsEntryRow(context, ui, R.string.section_language, langSummary, onOpenLanguage), fullWidth())
        body.addView(settingsEntryRow(context, ui, R.string.section_table_prefs, tableSummary, onOpenTablePrefs), fullWidth())
        body.addView(settingsEntryRow(context, ui, R.string.section_about, aboutSummary, onOpenAbout), fullWidth())
        body.addView(
            ui.button(context.getString(R.string.restore_defaults), MiniButtonStyle.DANGER) {
                val style = if (prefs.fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD
                val dlg = ui.confirm(
                    context.getString(R.string.restore_defaults),
                    context.getString(R.string.restore_defaults_msg),
                    context.getString(R.string.reset),
                    context.getString(R.string.cancel),
                    destructive = true,
                    style = style,
                ) {
                    prefs.resetDefaults()
                    onResetDefaults()
                }
                onShowDialog(dlg)
            },
            fullWidth(),
        )
        return scaffold.page to scaffold.scroll
    }

    fun buildAppearanceSettingsPage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
        onThemeOrStyleChanged: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.section_appearance), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        val themes = listOf(MiniThemeMode.DARK, MiniThemeMode.LIGHT, MiniThemeMode.SYSTEM)
        body.addView(
            ui.radioGroup(
                listOf(context.getString(R.string.theme_dark), context.getString(R.string.theme_light), context.getString(R.string.theme_system)),
                themes.indexOf(prefs.themeMode).coerceAtLeast(0),
            ) { idx ->
                if (prefs.themeMode != themes[idx]) {
                    prefs.themeMode = themes[idx]
                    onThemeOrStyleChanged()
                }
            },
            fullWidth(),
        )
        body.addView(
            ui.motionSwitchRow(context.getString(R.string.gradient_buttons), prefs.gradientPrimary && !isLight) {
                prefs.gradientPrimary = it
                onThemeOrStyleChanged()
            }.apply { isEnabled = !isLight },
            fullWidth(),
        )
        if (isLight) {
            body.addView(
                ui.makeText(context.getString(R.string.gradient_buttons_dark_only), ui.tokens.dimensions.captionSp, c.muted).apply {
                    setPaddingRelative(context.dp(12), 0, context.dp(12), 0)
                },
                fullWidth(),
            )
        }
        body.addView(
            ui.motionSwitchRow(context.getString(R.string.fullscreen_dialogs), prefs.fullscreenDialogs) {
                prefs.fullscreenDialogs = it
            },
            fullWidth(),
        )
        body.addView(
            ui.motionSwitchRow(context.getString(R.string.motion_enabled), prefs.motionEnabled) {
                prefs.motionEnabled = it
            },
            fullWidth(),
        )
        body.addView(
            ui.motionSwitchRow(context.getString(R.string.home_swipe_preview), prefs.homeSwipePreview) {
                prefs.homeSwipePreview = it
            },
            fullWidth(),
        )
        return scaffold.page to scaffold.scroll
    }

    fun buildCrownSettingsPage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
        onCrownChanged: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.section_crown), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val crownModes = listOf(CrownMode.STANDARD, CrownMode.VERTICAL_WHEEL, CrownMode.ROTARY_ENCODER)
        val crownModeGroup = ui.radioGroup(
            listOf(
                context.getString(R.string.crown_mode_standard),
                context.getString(R.string.crown_mode_wheel),
                context.getString(R.string.crown_mode_rotary),
            ),
            crownModes.indexOf(prefs.crownMode).coerceAtLeast(0),
        ) { idx ->
            prefs.crownMode = crownModes[idx]
            onCrownChanged()
        }.apply { isEnabled = prefs.crownEnabled }
        val crownSpeedRow = ui.seekRow(
            context.getString(R.string.crown_speed),
            1..10,
            prefs.crownDpPerUnit,
            { context.getString(R.string.crown_speed_value, it) },
        ) {
            prefs.crownDpPerUnit = it
            onCrownChanged()
        }.apply { isEnabled = prefs.crownEnabled }

        body.addView(
            ui.motionSwitchRow(context.getString(R.string.crown_enabled), prefs.crownEnabled) { enabled ->
                prefs.crownEnabled = enabled
                crownModeGroup.isEnabled = enabled
                crownSpeedRow.isEnabled = enabled
                onCrownChanged()
            },
            fullWidth(),
        )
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.section_language), leadingAction = backBtn, maxLines = 1)
        val langs = listOf(AppLanguage.SYSTEM, AppLanguage.ZH, AppLanguage.EN)
        scaffold.body.addView(
            ui.radioGroup(
                listOf(context.getString(R.string.lang_system), context.getString(R.string.lang_zh), context.getString(R.string.lang_en)),
                langs.indexOf(prefs.language).coerceAtLeast(0),
            ) { idx ->
                if (prefs.language != langs[idx]) {
                    prefs.language = langs[idx]
                    onLanguageChanged()
                }
            },
            fullWidth(),
        )
        return scaffold.page to scaffold.scroll
    }

    fun buildTablePrefsPage(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        onBack: () -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.section_table_prefs), leadingAction = backBtn, maxLines = 1)
        scaffold.body.addView(
            ui.radioGroup(
                listOf(context.getString(R.string.default_view_grid), context.getString(R.string.default_view_list)),
                if (prefs.defaultGrid) 0 else 1,
            ) { idx ->
                prefs.defaultGrid = (idx == 0)
            },
            fullWidth(),
        )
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val scaffold = ui.scrollPage(context.getString(R.string.about_title), leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body
        val c = ui.tokens.colors
        val isLight = !ui.tokens.isDark

        body.addView(ui.card().apply {
            addView(ui.makeText(context.getString(R.string.app_name), 20, c.accent, bold = true), fullWidth())
            addView(ui.makeText(context.getString(R.string.about_version_code, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            addView(ui.makeText(context.getString(R.string.about_package, context.packageName), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            addView(ui.makeText(context.getString(R.string.about_desc), ui.tokens.dimensions.bodySp, c.onSurface).apply {
                setLineSpacing(context.dp(2).toFloat(), 1f)
            }, fullWidth())
            addView(ui.makeText(context.getString(R.string.about_privacy), ui.tokens.dimensions.captionSp, c.accent), fullWidth())
        }, fullWidth())

        body.addView(
            ui.button(
                context.getString(R.string.check_updates),
                MiniButtonStyle.PRIMARY,
                useGradient = prefs.gradientPrimary && !isLight,
            ) {
                val url = context.getString(R.string.updates_url)
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    showNoBrowserDialog(context, ui, prefs, url, onShowDialog)
                } catch (_: SecurityException) {
                    showNoBrowserDialog(context, ui, prefs, url, onShowDialog)
                }
            },
            fullWidth(),
        )

        body.addView(ui.sectionHeader(context.getString(R.string.about_credits_header)), fullWidth())
        body.addView(ui.card().apply {
            addView(ui.makeText(context.getString(R.string.about_miniui), ui.tokens.dimensions.bodySp, c.onSurface), fullWidth())
            addView(ui.makeText(context.getString(R.string.about_license), ui.tokens.dimensions.captionSp, c.muted), fullWidth())
            addView(ui.makeText(context.getString(R.string.about_origin), ui.tokens.dimensions.bodySp, c.onSurface).apply {
                setLineSpacing(context.dp(2).toFloat(), 1f)
            }, fullWidth())
            addView(ui.makeText(
                context.getString(R.string.about_data_note, repo.equations.size, repo.ions.size, repo.organicGroups.size),
                ui.tokens.dimensions.captionSp,
                c.muted,
            ).apply {
                setLineSpacing(context.dp(2).toFloat(), 1f)
            }, fullWidth())
        }, fullWidth())
        return scaffold.page to scaffold.scroll
    }

    private fun showNoBrowserDialog(
        context: Context,
        ui: MiniUi,
        prefs: Prefs,
        url: String,
        onShowDialog: (Dialog) -> Unit,
    ) {
        val style = if (prefs.fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD
        val dlg = ui.dialog(
            title = context.getString(R.string.check_updates),
            message = context.getString(R.string.updates_no_handler, url),
            actions = listOf(
                MiniAction(context.getString(R.string.copy_address), MiniButtonStyle.PRIMARY) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.check_updates), url))
                    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                },
                MiniAction(context.getString(R.string.close), MiniButtonStyle.SECONDARY) {},
            ),
            style = style,
        )
        onShowDialog(dlg)
    }
}
