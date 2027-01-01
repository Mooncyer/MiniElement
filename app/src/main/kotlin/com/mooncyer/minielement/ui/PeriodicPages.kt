package com.mooncyer.minielement.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.mooncyer.minielement.R
import com.mooncyer.minielement.S
import com.mooncyer.minielement.data.ChemistryRepository
import com.mooncyer.minielement.data.ElementCategory
import com.mooncyer.minielement.data.ElementItem
import com.mooncyer.minielement.data.MatterState
import com.mooncyer.minielement.s
import mini.ui.MiniAction
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniHaptics
import mini.ui.MiniUi

enum class BrowseMode { ALL, CATEGORY, PERIOD, GROUP, BLOCK, STATE }

internal object PeriodicPages {

    fun buildGridPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        initialFilter: TableFilter,
        initialCrownAxis: CrownAxis,
        savedViewport: FloatArray?,
        dialogStyle: MiniConfirmStyle,
        motionEnabled: Boolean,
        contentWidthDp: Float,
        onBack: () -> Unit,
        onSwitchToList: () -> Unit,
        onElementClick: (ElementItem) -> Unit,
        onFilterChanged: (TableFilter) -> Unit,
        onCrownAxisChanged: (CrownAxis) -> Unit,
        onShowDialog: (Dialog) -> Unit,
        onTableCreated: (PeriodicTableView) -> Unit,
    ): View {
        val root = ui.page()
        val c = ui.tokens.colors
        val narrow = isNarrowWatch(contentWidthDp)

        val table = PeriodicTableView(context, repo.elements, ui.tokens, isZh, onElementClick).apply {
            id = R.id.periodic_canvas
            activeFilter = initialFilter
            crownAxis = initialCrownAxis
            this.motionEnabled = motionEnabled
            restoreViewportState(savedViewport)
        }
        onTableCreated(table)

        var axis = initialCrownAxis
        lateinit var setAxis: (CrownAxis) -> Unit
        val (controls, applyAxis) = buildCanvasControlsBar(
            context = context,
            ui = ui,
            narrow = narrow,
            initialAxis = axis,
            onZoomOut = { table.zoomOut() },
            onZoomIn = { table.zoomIn() },
            onFit = { table.fitTable() },
            onAxisChanged = { next ->
                axis = next
                table.crownAxis = next
                onCrownAxisChanged(next)
            },
        )
        setAxis = applyAxis

        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val headerAction: View = if (narrow) {
            ui.iconButton(context.getDrawable(R.drawable.ic_more)!!, context.s(S.MORE_ACTIONS)) {
                showGridActionsDialog(
                    context = context,
                    ui = ui,
                    currentFilter = initialFilter,
                    currentAxis = axis,
                    style = dialogStyle,
                    onOpenFilter = { showFilterDialog(context, ui, initialFilter, dialogStyle, onFilterChanged, onShowDialog) },
                    onSwitchToList = onSwitchToList,
                    onFit = { table.fitTable() },
                    onPickAxis = setAxis,
                    onShowDialog = onShowDialog,
                )
            }
        } else {
            val listBtn = ui.iconButton(context.getDrawable(R.drawable.ic_list)!!, context.s(S.SWITCH_TO_LIST), onSwitchToList)
            val filterBtn = ui.iconButton(context.getDrawable(R.drawable.ic_filter)!!, context.s(S.FILTER)) {
                showFilterDialog(context, ui, initialFilter, dialogStyle, onFilterChanged, onShowDialog)
            }
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(filterBtn)
                addView(listBtn)
            }
        }
        root.addView(ui.header(context.s(S.TABLE_TITLE), action = headerAction, leadingAction = backBtn, maxLines = 1), fullWidth())

        if (initialFilter != TableFilter.ALL) {
            val fLabel = filterTitle(context, initialFilter)
            val clearRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(context.dp(6), 0, context.dp(6), context.dp(2))
                addView(
                    ui.pill(
                        label = "${context.s(S.HINT_FILTER_ACTIVE, fLabel)}  ×",
                        fillColor = c.surface,
                        textColor = c.accent,
                        description = context.s(S.CLEAR_FILTER),
                        minHeightDp = 32,
                    ) { onFilterChanged(TableFilter.ALL) },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            }
            root.addView(clearRow, fullWidth())
        }

        root.addView(FrameLayout(context).apply {
            addView(table, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        root.addView(controls, fullWidth())
        return root
    }

    private fun showGridActionsDialog(
        context: Context,
        ui: MiniUi,
        currentFilter: TableFilter,
        currentAxis: CrownAxis,
        style: MiniConfirmStyle,
        onOpenFilter: () -> Unit,
        onSwitchToList: () -> Unit,
        onFit: () -> Unit,
        onPickAxis: (CrownAxis) -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ) {
        val ref = arrayOfNulls<Dialog>(1)
        val filterLabel = if (currentFilter == TableFilter.ALL) {
            context.s(S.FILTER)
        } else {
            "${context.s(S.FILTER)} · ${filterTitle(context, currentFilter)}"
        }
        val c = ui.tokens.colors
        val col = ui.column(ui.tokens.dimensions.spaceXs).apply {
            addView(ui.itemRow(filterLabel, leading = ui.tintedIcon(R.drawable.ic_filter, c.accent)) {
                ref[0]?.dismiss(); onOpenFilter()
            }, fullWidth())
            addView(ui.itemRow(context.s(S.SWITCH_TO_LIST), leading = ui.tintedIcon(R.drawable.ic_list, c.accent)) {
                ref[0]?.dismiss(); onSwitchToList()
            }, fullWidth())
            addView(ui.itemRow(context.s(S.ZOOM_FIT), leading = ui.tintedIcon(R.drawable.ic_fit, c.accent)) {
                ref[0]?.dismiss(); onFit()
            }, fullWidth())
            addView(ui.sectionHeader(context.s(S.CROWN_AXIS_TITLE)), fullWidth())
            for (ax in CrownAxis.entries) {
                addView(ui.selectionRow(crownAxisText(context, ax, false), ax == currentAxis) {
                    ref[0]?.dismiss(); onPickAxis(ax)
                }, fullWidth())
            }
        }
        val dialog = ui.dialog(
            title = context.s(S.TABLE_TITLE),
            content = col,
            actions = listOf(MiniAction(context.s(S.CLOSE), MiniButtonStyle.SECONDARY) {}),
            style = style,
            canceledOnTouchOutside = true,
        )
        ref[0] = dialog
        onShowDialog(dialog)
    }

    private fun showFilterDialog(
        context: Context,
        ui: MiniUi,
        current: TableFilter,
        style: MiniConfirmStyle,
        onSelect: (TableFilter) -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ) {
        val options = TableFilter.entries.map { it.name to filterTitle(context, it) }
        ui.showSingleChoiceDialog(context.s(S.FILTER), options, current.name, style, onShowDialog) { key ->
            onSelect(TableFilter.valueOf(key))
        }
    }

    internal fun filterTitle(context: Context, filter: TableFilter): String = context.s(
        when (filter) {
            TableFilter.ALL -> S.FILTER_ALL
            TableFilter.RADIOACTIVE -> S.FILTER_RADIOACTIVE
            TableFilter.ALKALI_METAL -> S.CAT_ALKALI_METAL
            TableFilter.ALKALINE_EARTH -> S.CAT_ALKALINE_EARTH
            TableFilter.TRANSITION_METAL -> S.CAT_TRANSITION_METAL
            TableFilter.POST_TRANSITION -> S.CAT_POST_TRANSITION
            TableFilter.METALLOID -> S.CAT_METALLOID
            TableFilter.NONMETAL -> S.CAT_NONMETAL
            TableFilter.NOBLE_GAS -> S.CAT_NOBLE_GAS
            TableFilter.LANTHANIDE -> S.CAT_LANTHANIDE
            TableFilter.ACTINIDE -> S.CAT_ACTINIDE
        },
    )

    fun buildListPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        isZh: Boolean,
        browseMode: BrowseMode,
        contentWidthDp: Float,
        onBack: () -> Unit,
        onSwitchToGrid: () -> Unit,
        onBrowseModeChanged: (BrowseMode) -> Unit,
        onElementClick: (ElementItem) -> Unit,
    ): Pair<View, ScrollView> {
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val gridBtn = ui.iconButton(context.getDrawable(R.drawable.ic_grid)!!, context.s(S.SWITCH_TO_GRID), onSwitchToGrid)
        val scaffold = ui.scrollPage(context.s(S.ELEMENTS_LIST_TITLE), action = gridBtn, leadingAction = backBtn, maxLines = 1)
        val isLight = !ui.tokens.isDark

        val modeRes = intArrayOf(
            S.BROWSE_ALL, S.BROWSE_CATEGORY, S.BROWSE_PERIOD,
            S.BROWSE_GROUP, S.BROWSE_BLOCK, S.BROWSE_STATE,
        )
        val chips = BrowseMode.entries.mapIndexed { idx, mode ->
            ui.accentChip(context.s(modeRes[idx]), mode == browseMode) {
                if (mode != browseMode) onBrowseModeChanged(mode)
            }
        }
        scaffold.body.addView(ui.chipStrip(chips), fullWidth())

        val groups: List<Pair<String, List<ElementItem>>> = when (browseMode) {
            BrowseMode.ALL -> listOf("" to repo.elements)
            BrowseMode.CATEGORY -> ElementCategory.entries.map { cat ->
                context.s(ThemePalette.categoryNameRes(cat)) to repo.elements.filter { it.category == cat }
            }
            BrowseMode.PERIOD -> (1..7).map { p ->
                context.s(S.PERIOD_LABEL, p) to repo.elements.filter { it.period == p }
            }
            BrowseMode.GROUP -> (1..18).map { g ->
                context.s(S.GROUP_LABEL, g.toString()) to repo.elements.filter { it.group == g }
            }
            BrowseMode.BLOCK -> arrayOf("s", "p", "d", "f").map { b ->
                context.s(S.BLOCK_LABEL, b) to repo.elements.filter { it.block == b }
            }
            BrowseMode.STATE -> MatterState.entries.map { st ->
                context.s(ThemePalette.stateNameRes(st)) to repo.elements.filter { it.state == st }
            }
        }

        val cfg = context.resources.configuration
        val cols = adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3)
        for ((header, items) in groups) {
            if (items.isEmpty()) continue
            if (header.isNotEmpty()) scaffold.body.addView(ui.sectionHeader("$header (${items.size})"), fullWidth())
            val rowViews = items.map { el -> elementRow(context, ui, el, isZh, isLight, onElementClick) }
            ui.addGridOrList(scaffold.body, rowViews, cols, gapDp = 6)
        }
        return scaffold.page to scaffold.scroll
    }

    internal fun elementRow(
        context: Context,
        ui: MiniUi,
        el: ElementItem,
        isZh: Boolean,
        isLight: Boolean,
        onElementClick: (ElementItem) -> Unit,
    ): View {
        val style = ThemePalette.categoryStyle(el.category, isLight)
        val badge = ui.badgeBox(el.symbol, style.fill, style.text, widthDp = 42, heightDp = 38)
        val title = if (isZh) "${el.z} ${el.zh} (${el.pinyin})" else "${el.z} ${el.en}"
        val radMark = if (el.radioactive) " ☢" else ""
        val subtitle = "${el.mass} · ${context.s(ThemePalette.stateNameRes(el.state))}$radMark"
        return ui.itemRow(title, subtitle, leading = badge) { onElementClick(el) }
    }

    fun buildDetailPage(
        context: Context,
        ui: MiniUi,
        repo: ChemistryRepository,
        element: ElementItem,
        isZh: Boolean,
        gradientPrimary: Boolean,
        contentWidthDp: Float,
        onBack: () -> Unit,
        onNavigateElement: (Int) -> Unit,
        onOpenEquationsForElement: (String) -> Unit,
    ): Pair<View, ScrollView> {
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors
        val d = ui.tokens.dimensions
        val catStyle = ThemePalette.categoryStyle(element.category, isLight)

        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.BACK), onBack)
        val copyBtn = ui.iconButton(context.getDrawable(R.drawable.ic_copy)!!, context.s(S.COPY_ELEMENT_INFO)) {
            val summary = buildString {
                append("${element.z} ${element.symbol} · ${element.zh} (${element.en})\n")
                append("${context.s(S.PROP_ATOMIC_MASS)}: ${element.mass}\n")
                append("${context.s(S.PROP_CONFIG_SHORT)}: ${element.configShort}\n")
                append("${context.s(S.PROP_SHELLS)}: ${element.shells.joinToString(", ")}\n")
                append("${context.s(S.PROP_OXIDATION)}: ${element.oxidationStates}\n")
                append(element.localizedSummary(isZh))
            }
            copyToClipboard(context, element.symbol, summary)
        }
        val scaffold = ui.scrollPage("${element.z} · ${element.symbol}", action = copyBtn, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        val hero = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val p = context.dp(12)
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                cornerRadius = context.dp(d.radius).toFloat()
                setColor(catStyle.fill)
            }
            val symView = TextView(context).apply {
                text = element.symbol
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                setTextColor(catStyle.text)
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                minWidth = context.dp(46)
            }
            addView(symView, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = context.dp(10) })
            val infoCol = ui.column(2).apply {
                val primaryName = if (isZh) "${element.zh}  ${element.pinyin}" else element.en
                val secondaryName = if (isZh) element.en else "${element.zh} (${element.pinyin})"
                addView(ui.makeText(primaryName, 17, catStyle.text, bold = true), fullWidth())
                addView(ui.makeText(secondaryName, d.captionSp, catStyle.text).apply { alpha = 0.88f }, fullWidth())
                val catText = context.s(ThemePalette.categoryNameRes(element.category))
                val stateText = context.s(ThemePalette.stateNameRes(element.state))
                addView(ui.makeText("$catText · $stateText", d.captionSp, catStyle.text).apply { alpha = 0.82f }, fullWidth())
            }
            addView(infoCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        body.addView(hero, fullWidth())

        val navRow = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            lateinit var prev: View
            prev = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.s(S.PREV_ELEMENT)) {
                MiniHaptics.tap(prev); onNavigateElement(element.z - 1)
            }.apply { isEnabled = element.z > 1 }
            lateinit var next: View
            next = ui.iconButton(context.getDrawable(R.drawable.ic_forward)!!, context.s(S.NEXT_ELEMENT)) {
                MiniHaptics.tap(next); onNavigateElement(element.z + 1)
            }.apply { isEnabled = element.z < 118 }
            addView(prev)
            addView(
                ui.makeText(context.s(S.ELEMENT_COUNTER, element.z), d.captionSp, c.muted, bold = true).apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
            )
            addView(next)
        }
        body.addView(navRow, fullWidth())

        body.addView(ui.sectionHeader(context.s(S.SECTION_OVERVIEW)), fullWidth())
        body.addView(ui.card().apply {
            addView(ui.makeText(element.localizedSummary(isZh), d.bodySp, c.onSurface).apply {
                setLineSpacing(context.dp(3).toFloat(), 1f)
            }, fullWidth())
        }, fullWidth())

        body.addView(ui.sectionHeader(context.s(S.SECTION_SHELLS)), fullWidth())
        val shellStr = element.shells.joinToString(" · ")
        body.addView(ui.card(paddingDp = 10).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(
                BohrAtomView(context, element.symbol, element.shells, ui.tokens, catStyle.badge).apply {
                    contentDescription = context.s(S.SHELLS_DIAGRAM_DESC, element.localizedName(isZh), shellStr)
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL },
            )
            addView(ui.makeText(element.configShort, d.bodySp, c.accent, bold = true).apply { gravity = Gravity.CENTER }, fullWidth())
            addView(ui.makeText(shellStr, d.captionSp, c.muted).apply { gravity = Gravity.CENTER }, fullWidth())
            addView(ui.makeText(element.configFull, d.captionSp, c.muted).apply { gravity = Gravity.CENTER }, fullWidth())
        }, fullWidth())

        val cfg = context.resources.configuration
        val cols = if (!cfg.isScreenRound && cfg.fontScale <= 1.3f && contentWidthDp >= MIN_TWO_COLUMN_KV_WIDTH_DP) 2 else 1

        val atomicCard = ui.card().apply {
            addView(ui.kvRow(context.s(S.PROP_ATOMIC_NUMBER), element.z.toString()))
            addView(ui.kvRow(context.s(S.PROP_ATOMIC_MASS), element.mass))
            addView(ui.kvRow(context.s(S.PROP_PROTONS), element.z.toString()))
            addView(ui.kvRow(context.s(S.PROP_NEUTRONS), element.neutrons.toString()))
            addView(ui.kvRow(context.s(S.PROP_ELECTRONS), element.z.toString()))
            addView(ui.kvRow(context.s(S.PROP_PERIOD_GROUP), "${element.period} / ${element.groupLabel}"))
            addView(ui.kvRow(context.s(S.PROP_BLOCK), "${element.block}-block"))
            addView(ui.kvRow(context.s(S.PROP_OXIDATION), element.oxidationStates))
            addView(ui.kvRow(
                context.s(S.PROP_RADIOACTIVE),
                context.s(if (element.radioactive) S.YES_RADIOACTIVE else S.NO_STABLE),
                if (element.radioactive) c.danger else c.onSurface,
            ))
            if (element.radioactive) addView(ui.kvRow(context.s(S.PROP_HALFLIFE), element.halfLife))
            addView(ui.kvRow(context.s(S.PROP_DISCOVERED), element.discovered))
        }

        val physCard = ui.card().apply {
            addView(ui.kvRow(context.s(S.PROP_STATE), context.s(ThemePalette.stateNameRes(element.state))))
            addView(ui.kvRow(context.s(S.PROP_DENSITY), element.density))
            addView(ui.kvRow(context.s(S.PROP_MELTING), element.meltingPoint))
            addView(ui.kvRow(context.s(S.PROP_BOILING), element.boilingPoint))
            addView(ui.kvRow(context.s(S.PROP_ELECTRONEGATIVITY), element.electronegativity))
            addView(ui.kvRow(context.s(S.PROP_IONIZATION), if (element.ionizationEv == "—") "—" else "${element.ionizationEv} eV"))
            addView(ui.kvRow(context.s(S.PROP_ATOMIC_RADIUS), if (element.atomicRadiusPm == "—") "—" else "${element.atomicRadiusPm} pm"))
            addView(ui.kvRow(context.s(S.PROP_COVALENT_RADIUS), if (element.covalentRadiusPm == "—") "—" else "${element.covalentRadiusPm} pm"))
            addView(ui.kvRow(context.s(S.PROP_MAGNETISM), context.s(ThemePalette.magnetismNameRes(element.magnetism))))
            addView(ui.kvRow(context.s(S.PROP_CONDUCTIVITY), context.s(ThemePalette.conductivityNameRes(element.conductivity))))
            addView(ui.kvStacked(context.s(S.PROP_APPEARANCE), element.localizedColor(isZh)))
        }

        if (cols >= 2) {
            body.addView(ui.sectionHeader("${context.s(S.SECTION_ATOMIC)} · ${context.s(S.SECTION_PHYSICAL)}"), fullWidth())
            ui.addGridOrList(body, listOf(atomicCard, physCard), 2)
        } else {
            body.addView(ui.sectionHeader(context.s(S.SECTION_ATOMIC)), fullWidth())
            body.addView(atomicCard, fullWidth())
            body.addView(ui.sectionHeader(context.s(S.SECTION_PHYSICAL)), fullWidth())
            body.addView(physCard, fullWidth())
        }

        val relatedEqs = repo.equationsForElement(element.symbol)
        if (relatedEqs.isNotEmpty()) {
            body.addView(ui.sectionHeader(context.s(S.SECTION_RELATED)), fullWidth())
            body.addView(
                ui.button(
                    context.s(S.RELATED_EQUATIONS, element.symbol, relatedEqs.size),
                    MiniButtonStyle.PRIMARY,
                    useGradient = gradientPrimary && !isLight,
                ) { onOpenEquationsForElement(element.symbol) },
                fullWidth(),
            )
        }
        return scaffold.page to scaffold.scroll
    }
}
