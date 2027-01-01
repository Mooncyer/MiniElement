package com.mooncyer.minielement.ui

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.mooncyer.minielement.R
import com.mooncyer.minielement.data.ChemistryRepository
import com.mooncyer.minielement.data.ElementCategory
import com.mooncyer.minielement.data.ElementItem
import com.mooncyer.minielement.data.MatterState
import mini.ui.MiniAction
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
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
        fun axisTextLong(a: CrownAxis) = context.getString(
            when (a) {
                CrownAxis.Y -> R.string.crown_axis_y
                CrownAxis.X -> R.string.crown_axis_x
                CrownAxis.ZOOM -> R.string.crown_axis_zoom
            }
        )
        fun axisTextShort(a: CrownAxis) = when (a) {
            CrownAxis.Y -> "↕ ${context.getString(R.string.crown_axis_y_short)}"
            CrownAxis.X -> "↔ ${context.getString(R.string.crown_axis_x_short)}"
            CrownAxis.ZOOM -> "± ${context.getString(R.string.crown_axis_zoom_short)}"
        }

        lateinit var axisPill: TextView
        fun cycleAxis() {
            axis = when (axis) {
                CrownAxis.Y -> CrownAxis.X
                CrownAxis.X -> CrownAxis.ZOOM
                CrownAxis.ZOOM -> CrownAxis.Y
            }
            table.crownAxis = axis
            axisPill.text = if (narrow) axisTextShort(axis) else axisTextLong(axis)
            axisPill.contentDescription = axisTextLong(axis)
            onCrownAxisChanged(axis)
        }

        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val headerAction: View = if (narrow) {
            // Option A: Keep full title legible on 189dp watches; group secondary actions into a single overflow menu.
            ui.iconButton(context.getDrawable(R.drawable.ic_more)!!, context.getString(R.string.more_actions)) {
                showGridActionsDialog(
                    context = context,
                    ui = ui,
                    currentFilter = initialFilter,
                    currentAxis = axis,
                    style = dialogStyle,
                    onOpenFilter = {
                        showFilterDialog(context, ui, initialFilter, dialogStyle, onFilterChanged, onShowDialog)
                    },
                    onSwitchToList = onSwitchToList,
                    onFit = { table.fitTable() },
                    onPickAxis = { next ->
                        axis = next
                        table.crownAxis = next
                        axisPill.text = if (narrow) axisTextShort(next) else axisTextLong(next)
                        axisPill.contentDescription = axisTextLong(next)
                        onCrownAxisChanged(next)
                    },
                    onShowDialog = onShowDialog,
                )
            }
        } else {
            val listBtn = ui.iconButton(context.getDrawable(R.drawable.ic_list)!!, context.getString(R.string.switch_to_list), onSwitchToList)
            val filterBtn = ui.iconButton(context.getDrawable(R.drawable.ic_filter)!!, context.getString(R.string.filter)) {
                showFilterDialog(context, ui, initialFilter, dialogStyle, onFilterChanged, onShowDialog)
            }
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(filterBtn)
                addView(listBtn)
            }
        }
        root.addView(ui.header(context.getString(R.string.table_title), action = headerAction, leadingAction = backBtn, maxLines = 1), fullWidth())

        if (initialFilter != TableFilter.ALL) {
            val fLabel = filterTitle(context, initialFilter)
            val clearRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(context.dp(6), 0, context.dp(6), context.dp(2))
                addView(
                    ui.pill(
                        label = "${context.getString(R.string.hint_filter_active, fLabel)}  ×",
                        fillColor = c.surface,
                        textColor = c.accent,
                        description = context.getString(R.string.clear_filter),
                        minHeightDp = 32,
                    ) { onFilterChanged(TableFilter.ALL) },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            }
            root.addView(clearRow, fullWidth())
        }

        val frame = FrameLayout(context).apply {
            addView(table, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        root.addView(frame, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        // Compact non-clipping bottom bar: strictly fits inside 189dp watches without horizontal scrolling.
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

            addCtrl(compactIconBtn(context, ui, R.drawable.ic_zoom_out, R.string.zoom_out, btnSizeDp) { table.zoomOut() }, addGap = false, fixedSizeDp = btnSizeDp)
            addCtrl(compactIconBtn(context, ui, R.drawable.ic_zoom_in, R.string.zoom_in, btnSizeDp) { table.zoomIn() }, addGap = true, fixedSizeDp = btnSizeDp)
            addCtrl(compactIconBtn(context, ui, R.drawable.ic_fit, R.string.zoom_fit, btnSizeDp) { table.fitTable() }, addGap = true, fixedSizeDp = btnSizeDp)
            addCtrl(axisPill, addGap = true, weight = if (narrow) 1f else 0f)
        }
        root.addView(controls, fullWidth())
        return root
    }

    private fun compactIconBtn(
        context: Context,
        ui: MiniUi,
        drawableRes: Int,
        descRes: Int,
        sizeDp: Int,
        onClick: () -> Unit,
    ): ImageButton {
        val c = ui.tokens.colors
        val sizePx = context.dp(sizeDp)
        val iconPx = context.dp(20)
        val pad = ((sizePx - iconPx) / 2).coerceAtLeast(0)
        val radius = sizePx / 2f
        val base = GradientDrawable().apply {
            cornerRadius = radius
            setColor(c.surface)
        }
        val mask = GradientDrawable().apply {
            cornerRadius = radius
            setColor(Color.WHITE)
        }
        val desc = context.getString(descRes)
        return ImageButton(context).apply {
            minimumWidth = 0
            minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            setPadding(pad, pad, pad, pad)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = desc
            if (Build.VERSION.SDK_INT >= 26) tooltipText = desc
            setImageResource(drawableRes)
            imageTintList = ColorStateList.valueOf(c.onSurface)
            backgroundTintList = null
            background = RippleDrawable(ColorStateList.valueOf(c.neutralRipple), base, mask).mutate()
            stateListAnimator = null
            elevation = 0f
            isFocusable = true
            setOnClickListener { onClick() }
        }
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
            context.getString(R.string.filter)
        } else {
            "${context.getString(R.string.filter)} · ${filterTitle(context, currentFilter)}"
        }
        val col = ui.column(ui.tokens.dimensions.spaceXs).apply {
            addView(ui.itemRow(filterLabel, leading = ui.tintedIcon(R.drawable.ic_filter, ui.tokens.colors.accent)) {
                ref[0]?.dismiss()
                onOpenFilter()
            }, fullWidth())
            addView(ui.itemRow(context.getString(R.string.switch_to_list), leading = ui.tintedIcon(R.drawable.ic_list, ui.tokens.colors.accent)) {
                ref[0]?.dismiss()
                onSwitchToList()
            }, fullWidth())
            addView(ui.itemRow(context.getString(R.string.zoom_fit), leading = ui.tintedIcon(R.drawable.ic_fit, ui.tokens.colors.accent)) {
                ref[0]?.dismiss()
                onFit()
            }, fullWidth())
            addView(ui.sectionHeader(context.getString(R.string.crown_axis_title)), fullWidth())
            listOf(
                CrownAxis.Y to R.string.crown_axis_y,
                CrownAxis.X to R.string.crown_axis_x,
                CrownAxis.ZOOM to R.string.crown_axis_zoom,
            ).forEach { (axis, labelRes) ->
                addView(ui.selectionRow(context.getString(labelRes), axis == currentAxis) {
                    ref[0]?.dismiss()
                    onPickAxis(axis)
                }, fullWidth())
            }
        }
        val dialog = ui.dialog(
            title = context.getString(R.string.table_title),
            content = col,
            actions = listOf(MiniAction(context.getString(R.string.close), MiniButtonStyle.SECONDARY) {}),
            style = style,
            canceledOnTouchOutside = true,
        )
        ref[0] = dialog
        onShowDialog(dialog)
    }

    /** Single-tap-to-apply filter dialog (avoids burying OK/Cancel beneath 11 watch radio items). */
    private fun showFilterDialog(
        context: Context,
        ui: MiniUi,
        current: TableFilter,
        style: MiniConfirmStyle,
        onSelect: (TableFilter) -> Unit,
        onShowDialog: (Dialog) -> Unit,
    ) {
        val ref = arrayOfNulls<Dialog>(1)
        val col = ui.column(ui.tokens.dimensions.spaceXs)
        for (opt in TableFilter.entries) {
            col.addView(
                ui.selectionRow(filterTitle(context, opt), opt == current) {
                    ref[0]?.dismiss()
                    if (opt != current) onSelect(opt)
                },
                fullWidth(),
            )
        }
        val dialog = ui.dialog(
            title = context.getString(R.string.filter),
            content = col,
            actions = listOf(MiniAction(context.getString(R.string.close), MiniButtonStyle.SECONDARY) {}),
            style = style,
            canceledOnTouchOutside = true,
        )
        ref[0] = dialog
        onShowDialog(dialog)
    }

    internal fun filterTitle(context: Context, filter: TableFilter): String = context.getString(
        when (filter) {
            TableFilter.ALL -> R.string.filter_all
            TableFilter.RADIOACTIVE -> R.string.filter_radioactive
            TableFilter.ALKALI_METAL -> R.string.cat_alkali_metal
            TableFilter.ALKALINE_EARTH -> R.string.cat_alkaline_earth
            TableFilter.TRANSITION_METAL -> R.string.cat_transition_metal
            TableFilter.POST_TRANSITION -> R.string.cat_post_transition
            TableFilter.METALLOID -> R.string.cat_metalloid
            TableFilter.NONMETAL -> R.string.cat_nonmetal
            TableFilter.NOBLE_GAS -> R.string.cat_noble_gas
            TableFilter.LANTHANIDE -> R.string.cat_lanthanide
            TableFilter.ACTINIDE -> R.string.cat_actinide
        }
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
        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val gridBtn = ui.iconButton(context.getDrawable(R.drawable.ic_grid)!!, context.getString(R.string.switch_to_grid), onSwitchToGrid)
        val scaffold = ui.scrollPage(context.getString(R.string.elements_list_title), action = gridBtn, leadingAction = backBtn, maxLines = 1)
        val isLight = !ui.tokens.isDark
        val c = ui.tokens.colors

        val modeLabels = listOf(
            BrowseMode.ALL to R.string.browse_all,
            BrowseMode.CATEGORY to R.string.browse_category,
            BrowseMode.PERIOD to R.string.browse_period,
            BrowseMode.GROUP to R.string.browse_group,
            BrowseMode.BLOCK to R.string.browse_block,
            BrowseMode.STATE to R.string.browse_state,
        )
        val chips = modeLabels.map { (mode, res) ->
            val active = mode == browseMode
            ui.pill(
                context.getString(res),
                fillColor = if (active) c.accent else c.surface,
                textColor = if (active) c.onAccent else c.onSurface,
                selected = active,
            ) {
                if (mode != browseMode) onBrowseModeChanged(mode)
            }
        }
        scaffold.body.addView(ui.chipStrip(chips), fullWidth())

        val groups: List<Pair<String, List<ElementItem>>> = when (browseMode) {
            BrowseMode.ALL -> listOf("" to repo.elements)
            BrowseMode.CATEGORY -> ElementCategory.entries.map { cat ->
                context.getString(ThemePalette.categoryNameRes(cat)) to repo.elements.filter { it.category == cat }
            }
            BrowseMode.PERIOD -> (1..7).map { p ->
                context.getString(R.string.period_label, p) to repo.elements.filter { it.period == p }
            }
            BrowseMode.GROUP -> (1..18).map { g ->
                context.getString(R.string.group_label, g.toString()) to repo.elements.filter { it.group == g }
            }
            BrowseMode.BLOCK -> listOf("s", "p", "d", "f").map { b ->
                context.getString(R.string.block_label, b) to repo.elements.filter { it.block == b }
            }
            BrowseMode.STATE -> listOf(MatterState.GAS, MatterState.LIQUID, MatterState.SOLID, MatterState.PREDICTED_SOLID).map { st ->
                context.getString(ThemePalette.stateNameRes(st)) to repo.elements.filter { it.state == st }
            }
        }

        val cfg = context.resources.configuration
        val cols = adaptiveColumns(contentWidthDp, cfg.fontScale, cfg.isScreenRound, maxCols = 3)

        for ((header, items) in groups) {
            if (items.isEmpty()) continue
            if (header.isNotEmpty()) {
                scaffold.body.addView(ui.sectionHeader("$header (${items.size})"), fullWidth())
            }
            val rowViews = items.map { el -> elementRow(context, ui, el, isZh, isLight, onElementClick) }
            if (cols <= 1) {
                rowViews.forEach { scaffold.body.addView(it, fullWidth()) }
            } else {
                ui.addResponsiveGrid(scaffold.body, rowViews, cols, gapDp = 6)
            }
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
        val subtitle = "${el.mass} · ${context.getString(ThemePalette.stateNameRes(el.state))}$radMark"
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
        val catStyle = ThemePalette.categoryStyle(element.category, isLight)

        val backBtn = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.back), onBack)
        val copyBtn = ui.iconButton(context.getDrawable(R.drawable.ic_copy)!!, context.getString(R.string.copy_element_info)) {
            val summary = buildString {
                append("${element.z} ${element.symbol} · ${element.zh} (${element.en})\n")
                append("${context.getString(R.string.prop_atomic_mass)}: ${element.mass}\n")
                append("${context.getString(R.string.prop_config_short)}: ${element.configShort}\n")
                append("${context.getString(R.string.prop_shells)}: ${element.shells.joinToString(", ")}\n")
                append("${context.getString(R.string.prop_oxidation)}: ${element.oxidationStates}\n")
                append(element.localizedSummary(isZh))
            }
            copyToClipboard(context, element.symbol, summary)
        }
        val scaffold = ui.scrollPage("${element.z} · ${element.symbol}", action = copyBtn, leadingAction = backBtn, maxLines = 1)
        val body = scaffold.body

        // Hero card
        val hero = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val p = context.dp(12)
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                cornerRadius = context.dp(ui.tokens.dimensions.radius).toFloat()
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
            addView(symView, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                marginEnd = context.dp(10)
            })
            val infoCol = ui.column(2).apply {
                val primaryName = if (isZh) "${element.zh}  ${element.pinyin}" else element.en
                val secondaryName = if (isZh) element.en else "${element.zh} (${element.pinyin})"
                addView(ui.makeText(primaryName, 17, catStyle.text, bold = true), fullWidth())
                addView(ui.makeText(secondaryName, ui.tokens.dimensions.captionSp, catStyle.text).apply { alpha = 0.88f }, fullWidth())
                val catText = context.getString(ThemePalette.categoryNameRes(element.category))
                val stateText = context.getString(ThemePalette.stateNameRes(element.state))
                addView(ui.makeText("$catText · $stateText", ui.tokens.dimensions.captionSp, catStyle.text).apply { alpha = 0.82f }, fullWidth())
            }
            addView(infoCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        body.addView(hero, fullWidth())

        // Prev / Next element quick navigation
        val navRow = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            lateinit var prev: View
            prev = ui.iconButton(context.getDrawable(R.drawable.ic_back)!!, context.getString(R.string.prev_element)) {
                prev.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onNavigateElement(element.z - 1)
            }.apply { isEnabled = element.z > 1 }
            lateinit var next: View
            next = ui.iconButton(context.getDrawable(R.drawable.ic_forward)!!, context.getString(R.string.next_element)) {
                next.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onNavigateElement(element.z + 1)
            }.apply { isEnabled = element.z < 118 }
            addView(prev)
            addView(
                ui.makeText(context.getString(R.string.element_counter, element.z), ui.tokens.dimensions.captionSp, c.muted, bold = true).apply {
                    gravity = Gravity.CENTER
                },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
            )
            addView(next)
        }
        body.addView(navRow, fullWidth())

        // Overview summary
        body.addView(ui.sectionHeader(context.getString(R.string.section_overview)), fullWidth())
        body.addView(ui.card().apply {
            addView(ui.makeText(element.localizedSummary(isZh), ui.tokens.dimensions.bodySp, c.onSurface).apply {
                setLineSpacing(context.dp(3).toFloat(), 1f)
            }, fullWidth())
        }, fullWidth())

        // Bohr electron shells diagram
        body.addView(ui.sectionHeader(context.getString(R.string.section_shells)), fullWidth())
        val shellStr = element.shells.joinToString(" · ")
        body.addView(ui.card(paddingDp = 10).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(
                BohrAtomView(context, element.symbol, element.shells, ui.tokens, catStyle.badge).apply {
                    contentDescription = context.getString(R.string.shells_diagram_desc, element.localizedName(isZh), shellStr)
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL },
            )
            addView(ui.makeText(element.configShort, ui.tokens.dimensions.bodySp, c.accent, bold = true).apply {
                gravity = Gravity.CENTER
            }, fullWidth())
            addView(ui.makeText(shellStr, ui.tokens.dimensions.captionSp, c.muted).apply {
                gravity = Gravity.CENTER
            }, fullWidth())
            addView(ui.makeText(element.configFull, ui.tokens.dimensions.captionSp, c.muted).apply {
                gravity = Gravity.CENTER
            }, fullWidth())
        }, fullWidth())

        val cfg = context.resources.configuration
        val cols = if (!cfg.isScreenRound && cfg.fontScale <= 1.3f && contentWidthDp >= MIN_TWO_COLUMN_KV_WIDTH_DP) 2 else 1

        val atomicCard = ui.card().apply {
            addView(ui.kvRow(context.getString(R.string.prop_atomic_number), element.z.toString()))
            addView(ui.kvRow(context.getString(R.string.prop_atomic_mass), element.mass))
            addView(ui.kvRow(context.getString(R.string.prop_protons), element.z.toString()))
            addView(ui.kvRow(context.getString(R.string.prop_neutrons), element.neutrons.toString()))
            addView(ui.kvRow(context.getString(R.string.prop_electrons), element.z.toString()))
            addView(ui.kvRow(context.getString(R.string.prop_period_group), "${element.period} / ${element.groupLabel}"))
            addView(ui.kvRow(context.getString(R.string.prop_block), "${element.block}-block"))
            addView(ui.kvRow(context.getString(R.string.prop_oxidation), element.oxidationStates))
            addView(ui.kvRow(
                context.getString(R.string.prop_radioactive),
                context.getString(if (element.radioactive) R.string.yes_radioactive else R.string.no_stable),
                if (element.radioactive) c.danger else c.onSurface,
            ))
            if (element.radioactive) {
                addView(ui.kvRow(context.getString(R.string.prop_halflife), element.halfLife))
            }
            addView(ui.kvRow(context.getString(R.string.prop_discovered), element.discovered))
        }

        val physCard = ui.card().apply {
            addView(ui.kvRow(context.getString(R.string.prop_state), context.getString(ThemePalette.stateNameRes(element.state))))
            addView(ui.kvRow(context.getString(R.string.prop_density), element.density))
            addView(ui.kvRow(context.getString(R.string.prop_melting), element.meltingPoint))
            addView(ui.kvRow(context.getString(R.string.prop_boiling), element.boilingPoint))
            addView(ui.kvRow(context.getString(R.string.prop_electronegativity), element.electronegativity))
            addView(ui.kvRow(context.getString(R.string.prop_ionization), if (element.ionizationEv == "—") "—" else "${element.ionizationEv} eV"))
            addView(ui.kvRow(context.getString(R.string.prop_atomic_radius), if (element.atomicRadiusPm == "—") "—" else "${element.atomicRadiusPm} pm"))
            addView(ui.kvRow(context.getString(R.string.prop_covalent_radius), if (element.covalentRadiusPm == "—") "—" else "${element.covalentRadiusPm} pm"))
            addView(ui.kvRow(context.getString(R.string.prop_magnetism), context.getString(ThemePalette.magnetismNameRes(element.magnetism))))
            addView(ui.kvRow(context.getString(R.string.prop_conductivity), context.getString(ThemePalette.conductivityNameRes(element.conductivity))))
            addView(ui.kvStacked(context.getString(R.string.prop_appearance), element.localizedColor(isZh)))
        }

        if (cols >= 2) {
            body.addView(ui.sectionHeader(context.getString(R.string.section_atomic) + " · " + context.getString(R.string.section_physical)), fullWidth())
            ui.addResponsiveGrid(body, listOf(atomicCard, physCard), 2)
        } else {
            body.addView(ui.sectionHeader(context.getString(R.string.section_atomic)), fullWidth())
            body.addView(atomicCard, fullWidth())
            body.addView(ui.sectionHeader(context.getString(R.string.section_physical)), fullWidth())
            body.addView(physCard, fullWidth())
        }

        val relatedEqs = repo.equationsForElement(element.symbol)
        if (relatedEqs.isNotEmpty()) {
            body.addView(ui.sectionHeader(context.getString(R.string.section_related)), fullWidth())
            body.addView(
                ui.button(
                    context.getString(R.string.related_equations, element.symbol, relatedEqs.size),
                    MiniButtonStyle.PRIMARY,
                    useGradient = gradientPrimary && !isLight,
                ) { onOpenEquationsForElement(element.symbol) },
                fullWidth(),
            )
        }
        return scaffold.page to scaffold.scroll
    }
}
