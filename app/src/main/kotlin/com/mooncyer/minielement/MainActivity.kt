package com.mooncyer.minielement

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import com.mooncyer.minielement.data.ChemistryRepository
import com.mooncyer.minielement.ui.BrowseMode
import com.mooncyer.minielement.ui.ChemistryPages
import com.mooncyer.minielement.ui.CrownAxis
import com.mooncyer.minielement.ui.PeriodicPages
import com.mooncyer.minielement.ui.PeriodicTableView
import com.mooncyer.minielement.ui.Prefs
import com.mooncyer.minielement.ui.SolubilityMatrixView
import com.mooncyer.minielement.ui.TableFilter
import com.mooncyer.minielement.ui.ThemePalette
import mini.ui.CrownDispatcher
import mini.ui.MiniBackDispatcher
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniDialogHost
import mini.ui.MiniDialogSwipe
import mini.ui.MiniHomeExit
import mini.ui.MiniScrollState
import mini.ui.MiniStatus
import mini.ui.MiniSwipeBackCallbacks
import mini.ui.MiniSwipeBackLayout
import mini.ui.MiniThemeHelper
import mini.ui.MiniTokens
import mini.ui.MiniTransitions
import mini.ui.MiniUi
import mini.ui.MiniWindowBars
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private enum class Page {
        HOME, PERIODIC_GRID, PERIODIC_LIST, ELEMENT_DETAIL, SEARCH,
        EQUATIONS_LIST, EQUATION_DETAIL, IONS_LIST, ION_DETAIL,
        ORGANIC_LIST, ORGANIC_DETAIL, SOLUBILITY, CALCULATOR, REFERENCE,
        SETTINGS, SETTINGS_APPEARANCE, SETTINGS_CROWN, SETTINGS_LANGUAGE, SETTINGS_TABLE_PREFS, ABOUT,
    }

    private enum class Transition { NONE, PUSH, POP, FADE, FADE_PREV, SWAP }

    private val backStack = ArrayList<Page>()
    private val scrollPositions = IntArray(Page.entries.size)
    private var loaderExecutor: ExecutorService? = null

    private lateinit var prefs: Prefs
    private lateinit var rootContainer: MiniSwipeBackLayout
    private lateinit var crown: CrownDispatcher
    private val dialogHost = MiniDialogHost { syncCrownTarget() }
    private var backDispatcherField: MiniBackDispatcher? = null
    private val backDispatcher: MiniBackDispatcher
        get() = backDispatcherField ?: MiniBackDispatcher(this, onBackInvoked = { navigateBack() }).also { backDispatcherField = it }

    private var repo: ChemistryRepository? = null
    private var loadError: String? = null

    private var currentPage: Page = Page.HOME
    private var currentView: View? = null
    private var currentScroll: ScrollView? = null
    private var currentTable: PeriodicTableView? = null
    private var currentMatrix: SolubilityMatrixView? = null
    private val backPreviewViews = HashMap<Page, View>()
    private var cachedSettingsView: View? = null
    private var cachedSettingsScroll: ScrollView? = null
    private var cachedSettingsDark = true
    private var cachedSettingsMotion = true

    private var selectedElementZ = 1
    private var tableFilter = TableFilter.ALL
    private var crownAxis = CrownAxis.Y
    private var savedTableViewport: FloatArray? = null
    private var solCrownAxis = CrownAxis.Y
    private var savedMatrixViewport: FloatArray? = null
    private var browseMode = BrowseMode.ALL
    private var searchQuery = ""
    private var selectedEqDomain = "all"
    private var selectedEqGroup = "all"
    private var eqElementFilter: String? = null
    private var eqOrganicFilter: String? = null
    private var selectedEqId = "na1"
    private var ionFilterTab = 0
    private var selectedIonId = "fe_2plus"
    private var selectedOrganicId = "carboxyl"
    private var solMatrixMode = false
    private var solByCation = true
    private var solSelectedIdx = 0
    private var calcFormula = "CuSO₄·5H₂O"

    private val isDark get() = MiniThemeHelper.resolveDark(prefs.themeMode, resources.configuration)
    private val tokens: MiniTokens get() = ThemePalette.tokens(!isDark)
    private val isZh get() = Str.isZh(this)

    private fun themedUiContext(): Context = MiniThemeHelper.wrapWidgetContext(this, isDark)

    private fun <E : Enum<E>> parseEnum(name: String?, values: Array<E>, fallback: E): E {
        if (name == null) return fallback
        for (v in values) if (v.name == name) return v
        return fallback
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(MiniThemeHelper.wrapLocaleContext(newBase, Prefs.readLanguage(newBase).tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        crown = CrownDispatcher.fromDp(prefs.crownMode, this, prefs.crownDpPerUnit.toFloat())

        if (savedInstanceState != null) {
            currentPage = parseEnum(savedInstanceState.getString("page"), Page.values(), Page.HOME)
            savedInstanceState.getStringArray("stack")?.forEach { name ->
                for (p in Page.values()) if (p.name == name) { backStack.add(p); break }
            }
            savedInstanceState.getIntArray("scroll")?.takeIf { it.size == scrollPositions.size }?.copyInto(scrollPositions)
            selectedElementZ = savedInstanceState.getInt("z", 1).coerceIn(1, 118)
            tableFilter = parseEnum(savedInstanceState.getString("filter"), TableFilter.values(), TableFilter.ALL)
            crownAxis = parseEnum(savedInstanceState.getString("axis"), CrownAxis.values(), CrownAxis.Y)
            savedTableViewport = savedInstanceState.getFloatArray("viewport")
            solCrownAxis = parseEnum(savedInstanceState.getString("sol_axis"), CrownAxis.values(), CrownAxis.Y)
            savedMatrixViewport = savedInstanceState.getFloatArray("sol_viewport")
            browseMode = parseEnum(savedInstanceState.getString("browse"), BrowseMode.values(), BrowseMode.ALL)
            searchQuery = savedInstanceState.getString("search", "")
            selectedEqDomain = savedInstanceState.getString("eq_domain", "all")
            selectedEqGroup = savedInstanceState.getString("eq_group", "all")
            eqElementFilter = savedInstanceState.getString("eq_el")
            eqOrganicFilter = savedInstanceState.getString("eq_org")
            selectedEqId = savedInstanceState.getString("eq_id", "na1")
            ionFilterTab = savedInstanceState.getInt("ion_tab", 0)
            selectedIonId = savedInstanceState.getString("ion_id", "fe_2plus")
            selectedOrganicId = savedInstanceState.getString("org_id", "carboxyl")
            solMatrixMode = savedInstanceState.getBoolean("sol_matrix", false)
            solByCation = savedInstanceState.getBoolean("sol_by_cat", true)
            solSelectedIdx = savedInstanceState.getInt("sol_idx", 0)
            calcFormula = savedInstanceState.getString("calc_formula", "CuSO₄·5H₂O")
        }

        rootContainer = MiniSwipeBackLayout(this, tokens).apply {
            setBackgroundColor(Color.TRANSPARENT)
            fullScreenSwipeEnabled = true
            hapticFeedbackEnabledOnCommit = true
            callbacks = object : MiniSwipeBackCallbacks {
                override fun canSwipeBack(): Boolean =
                    backStack.isNotEmpty() && !dialogHost.isShowing &&
                        currentPage != Page.PERIODIC_GRID && !(currentPage == Page.SOLUBILITY && solMatrixMode)

                override fun resolveBackPreview(): View? = resolveParentPreview()
                override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) = navigateBack(dragOffsetX)

                override fun canSwipeToHome(): Boolean =
                    backStack.isEmpty() && !dialogHost.isShowing && prefs.homeSwipePreview

                override fun onSwipeToHomeCommitted(dragOffsetX: Float) =
                    MiniHomeExit.finishWithoutTransition(this@MainActivity, removeTask = true)

                override fun canSwipeForward(): Boolean =
                    backStack.isEmpty() && currentPage == Page.HOME && !dialogHost.isShowing

                override fun resolveForwardPreview(): View? = obtainSettingsPreview()?.first

                override fun onSwipeForwardCommitted(dragOffsetX: Float, previewView: View?, outgoingView: View?) {
                    if (backStack.isNotEmpty() || currentPage != Page.HOME) return
                    saveTransientState()
                    val outgoing = outgoingView ?: rootContainer.findTopContentView(excluding = previewView)
                    if (outgoing != null && outgoing !== previewView) backPreviewViews[Page.HOME] = outgoing
                    backStack.add(Page.HOME)
                    currentPage = Page.SETTINGS
                    val reused = obtainSettingsPreview()?.takeIf { it.first === previewView }
                    if (reused != null) {
                        val (nextView, nextScroll) = reused
                        currentTable = null
                        currentMatrix = null
                        currentView = nextView
                        currentScroll = nextScroll
                        if (prefs.motionEnabled) MiniTransitions.pushHorizontal(rootContainer, outgoing, nextView, tokens)
                        else attachSole(nextView)
                        finishRender()
                    } else {
                        render(Transition.PUSH)
                    }
                }

                override fun isControlProtected(view: View, rawX: Float, rawY: Float): Boolean =
                    view is PeriodicTableView || view is SolubilityMatrixView
            }
        }
        setContentView(rootContainer)
        MiniWindowBars.configure(window, isDark)
        MiniWindowBars.updateAppearance(window, isDark)
        loadRepository()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveTransientState()
        outState.putString("page", currentPage.name)
        outState.putStringArray("stack", Array(backStack.size) { backStack[it].name })
        outState.putIntArray("scroll", scrollPositions.copyOf())
        outState.putInt("z", selectedElementZ)
        outState.putString("filter", tableFilter.name)
        outState.putString("axis", crownAxis.name)
        savedTableViewport?.let { outState.putFloatArray("viewport", it) }
        outState.putString("sol_axis", solCrownAxis.name)
        savedMatrixViewport?.let { outState.putFloatArray("sol_viewport", it) }
        outState.putString("browse", browseMode.name)
        outState.putString("search", searchQuery)
        outState.putString("eq_domain", selectedEqDomain)
        outState.putString("eq_group", selectedEqGroup)
        outState.putString("eq_el", eqElementFilter)
        outState.putString("eq_org", eqOrganicFilter)
        outState.putString("eq_id", selectedEqId)
        outState.putInt("ion_tab", ionFilterTab)
        outState.putString("ion_id", selectedIonId)
        outState.putString("org_id", selectedOrganicId)
        outState.putBoolean("sol_matrix", solMatrixMode)
        outState.putBoolean("sol_by_cat", solByCation)
        outState.putInt("sol_idx", solSelectedIdx)
        outState.putString("calc_formula", calcFormula)
        super.onSaveInstanceState(outState)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        rebuildCrownConfig()
        if (repo != null) rerender()
    }

    override fun onStop() {
        currentTable?.stopTransientMotion()
        currentMatrix?.stopTransientMotion()
        if (::rootContainer.isInitialized) rootContainer.cancelActiveDrag()
        clearOffscreenPreviews()
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW) {
            clearOffscreenPreviews()
            ChemistryRepository.clearCache()
        }
    }

    override fun onDestroy() {
        dialogHost.release()
        currentTable?.stopTransientMotion()
        currentMatrix?.stopTransientMotion()
        if (::rootContainer.isInitialized) {
            rootContainer.cancelActiveDrag()
            cancelContainerChildren()
        }
        backPreviewViews.clear()
        cachedSettingsView = null
        cachedSettingsScroll = null
        currentView = null
        currentScroll = null
        backDispatcherField?.unregister()
        crown.target = null
        shutdownLoader()
        super.onDestroy()
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        (prefs.crownEnabled && !dialogHost.isShowing && crown.dispatch(event)) || super.dispatchGenericMotionEvent(event)

    @Deprecated("Fallback for API < 33; API 33+ uses OnBackInvokedDispatcher.")
    override fun onBackPressed() {
        if (!backDispatcher.handleLegacyBack(backStack.isNotEmpty())) {
            MiniHomeExit.finishWithoutTransition(this, removeTask = true)
        }
    }

    private fun shutdownLoader() {
        loaderExecutor?.shutdownNow()
        loaderExecutor = null
    }

    private fun loadRepository() {
        loadError = null
        val ui = MiniUi(themedUiContext(), tokens)
        val loadingPage = ui.page().apply {
            addView(ui.status(MiniStatus.LOADING, s(S.LOADING)), FrameLayout.LayoutParams(-1, -1))
        }
        rootContainer.removeAllViews()
        rootContainer.addView(loadingPage)

        shutdownLoader()
        val executor = Executors.newSingleThreadExecutor().also { loaderExecutor = it }
        executor.execute {
            var loaded: ChemistryRepository? = null
            var error: Throwable? = null
            try {
                loaded = ChemistryRepository.load(assets)
            } catch (t: Throwable) {
                error = t
            }
            runOnUiThread {
                shutdownLoader()
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (loaded != null) {
                    repo = loaded
                    render(Transition.NONE)
                } else {
                    loadError = error?.message ?: error?.javaClass?.simpleName
                    showLoadError()
                }
            }
        }
    }

    private fun showLoadError() {
        val ui = MiniUi(themedUiContext(), tokens)
        val retryBtn = ui.button(s(S.RETRY), MiniButtonStyle.PRIMARY) { loadRepository() }
        rootContainer.removeAllViews()
        rootContainer.addView(ui.page().apply { addView(ui.status(MiniStatus.ERROR, s(S.LOAD_ERROR), loadError, retryBtn)) })
    }

    private fun rebuildCrownConfig() {
        val targetMode = prefs.crownMode
        val nextPx = (prefs.crownDpPerUnit * resources.displayMetrics.density).coerceAtLeast(1f)
        if (crown.mode != targetMode) crown = CrownDispatcher(targetMode, nextPx)
        else if (crown.pixelsPerUnit != nextPx) crown.pixelsPerUnit = nextPx
        syncCrownTarget()
    }

    private fun syncCrownTarget() {
        if (!prefs.crownEnabled || dialogHost.isShowing) {
            crown.target = null; crown.reset(); return
        }
        crown.target = currentTable ?: currentMatrix ?: currentScroll
    }

    private fun saveTransientState() {
        currentScroll?.let { scrollPositions[currentPage.ordinal] = it.scrollY }
        currentTable?.let { savedTableViewport = it.viewportState() }
        currentMatrix?.let { savedMatrixViewport = it.viewportState() }
    }

    private fun clearOffscreenPreviews() {
        val iter = backPreviewViews.iterator()
        while (iter.hasNext()) if (iter.next().value !== currentView) iter.remove()
        if (cachedSettingsView !== currentView) {
            cachedSettingsView = null; cachedSettingsScroll = null
        }
    }

    private fun invalidateSettingsPreview() {
        if (cachedSettingsView !== currentView) {
            cachedSettingsView = null; cachedSettingsScroll = null
        }
        backPreviewViews.remove(Page.SETTINGS)
    }

    private fun makeHomePage(uiCtx: Context, ui: MiniUi, data: ChemistryRepository): Pair<View, ScrollView> =
        ChemistryPages.buildHomePage(
            context = uiCtx, ui = ui, repo = data, prefs = prefs, contentWidthDp = initialContentWidthDp(),
            onOpenTable = { navigateTo(if (prefs.defaultGrid) Page.PERIODIC_GRID else Page.PERIODIC_LIST) },
            onOpenSearch = { navigateTo(Page.SEARCH) },
            onOpenEquations = { eqElementFilter = null; eqOrganicFilter = null; navigateTo(Page.EQUATIONS_LIST) },
            onOpenIons = { navigateTo(Page.IONS_LIST) },
            onOpenOrganic = { navigateTo(Page.ORGANIC_LIST) },
            onOpenSolubility = { navigateTo(Page.SOLUBILITY) },
            onOpenCalculator = { navigateTo(Page.CALCULATOR) },
            onOpenReference = { navigateTo(Page.REFERENCE) },
            onOpenSettings = { navigateTo(Page.SETTINGS) },
            onOpenAbout = { navigateTo(Page.ABOUT) },
            onExitApp = { MiniHomeExit.finishWithoutTransition(this, removeTask = true) },
        )

    private fun obtainSettingsPreview(): Pair<View, ScrollView>? {
        if (repo == null) return null
        val existing = cachedSettingsView
        val existingScroll = cachedSettingsScroll
        if (existing != null && existingScroll != null && cachedSettingsDark == isDark && cachedSettingsMotion == prefs.motionEnabled && existing !== currentView) {
            return existing to existingScroll
        }
        val uiCtx = themedUiContext()
        val built = ChemistryPages.buildSettingsHomePage(
            context = uiCtx, ui = MiniUi(uiCtx, tokens), prefs = prefs,
            onBack = { navigateBack() },
            onOpenAppearance = { navigateTo(Page.SETTINGS_APPEARANCE) },
            onOpenCrown = { navigateTo(Page.SETTINGS_CROWN) },
            onOpenLanguage = { navigateTo(Page.SETTINGS_LANGUAGE) },
            onOpenTablePrefs = { navigateTo(Page.SETTINGS_TABLE_PREFS) },
            onOpenAbout = { navigateTo(Page.ABOUT) },
            onResetDefaults = { recreate() },
            onShowDialog = ::trackDialog,
        )
        val scroll = built.second.apply { id = R.id.page_scroll; isSaveEnabled = false }
        cachedSettingsView = built.first
        cachedSettingsScroll = scroll
        cachedSettingsDark = isDark
        cachedSettingsMotion = prefs.motionEnabled
        return built.first to scroll
    }

    private fun resolveParentPreview(): View? {
        val parent = backStack.lastOrNull() ?: return null
        backPreviewViews[parent]?.takeIf { it !== currentView }?.let { return it }
        return when (parent) {
            Page.SETTINGS -> obtainSettingsPreview()?.first
            Page.HOME -> repo?.let { data ->
                val uiCtx = themedUiContext()
                makeHomePage(uiCtx, MiniUi(uiCtx, tokens), data).first.also { backPreviewViews[Page.HOME] = it }
            }
            else -> null
        }?.takeIf { it !== currentView }
    }

    private fun navigateTo(next: Page, resetScroll: Boolean = false) {
        if (next == currentPage) return
        saveTransientState()
        if (resetScroll) scrollPositions[next.ordinal] = 0
        currentView?.let { backPreviewViews[currentPage] = it }
        backStack.add(currentPage)
        currentPage = next
        render(Transition.PUSH)
    }

    private fun replacePage(next: Page, transition: Transition = Transition.FADE, resetScroll: Boolean = false) {
        saveTransientState()
        if (resetScroll) scrollPositions[next.ordinal] = 0
        currentPage = next
        render(transition)
    }

    private fun navigateBack(dragOffsetX: Float = 0f) {
        if (backStack.isEmpty()) {
            MiniHomeExit.finishWithoutTransition(this, removeTask = true)
            return
        }
        saveTransientState()
        val leaving = currentPage
        backPreviewViews.remove(leaving)
        currentPage = backStack.removeAt(backStack.lastIndex)
        if (currentPage == Page.SETTINGS && (leaving == Page.SETTINGS_APPEARANCE || leaving == Page.SETTINGS_CROWN || leaving == Page.SETTINGS_TABLE_PREFS)) {
            invalidateSettingsPreview()
        }
        render(Transition.POP, dragOffsetX)
    }

    private fun rerender() {
        saveTransientState()
        backPreviewViews.clear()
        cachedSettingsView = null
        cachedSettingsScroll = null
        render(Transition.NONE)
    }

    private fun initialContentWidthDp(): Float {
        val cfg = resources.configuration
        val d = tokens.dimensions
        val shortSideDp = minOf(cfg.screenWidthDp, cfg.screenHeightDp)
        val gutterDp = if (cfg.isScreenRound) maxOf(d.pageMargin, (shortSideDp * (d.roundHorizontalPercent / 100f)).roundToInt()) else 0
        return (cfg.screenWidthDp - gutterDp * 2).coerceAtLeast(0).toFloat()
    }

    private fun cancelContainerChildren() {
        for (i in 0 until rootContainer.childCount) MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
    }

    private fun attachSole(view: View) {
        cancelContainerChildren()
        rootContainer.removeAllViews()
        rootContainer.addView(view, FrameLayout.LayoutParams(-1, -1))
    }

    private fun finishRender() {
        MiniWindowBars.updateAppearance(window, isDark)
        backDispatcher.sync(backStack.isNotEmpty())
        syncCrownTarget()
        currentScroll?.let { sv -> MiniScrollState.restore(sv, scrollPositions[currentPage.ordinal]) { currentScroll === sv } }
    }

    private fun render(transition: Transition, dragOffsetX: Float = 0f) {
        val data = repo ?: return
        crown.target = null
        rootContainer.tokens = tokens
        rootContainer.cancelActiveDrag()
        MiniWindowBars.configure(window, isDark)
        rootContainer.setBackgroundColor(Color.TRANSPARENT)

        val uiCtx = themedUiContext()
        val ui = MiniUi(uiCtx, tokens)
        val widthDp = initialContentWidthDp()
        val dialogStyle = if (prefs.fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD

        currentTable = null
        currentMatrix = null
        currentScroll = null

        val openElement: (Int) -> Unit = { z -> selectedElementZ = z; navigateTo(Page.ELEMENT_DETAIL, resetScroll = true) }
        val openEq: (String) -> Unit = { id -> selectedEqId = id; navigateTo(Page.EQUATION_DETAIL, resetScroll = true) }
        val openOrg: (String) -> Unit = { id -> selectedOrganicId = id; navigateTo(Page.ORGANIC_DETAIL, resetScroll = true) }

        val pair: Pair<View, ScrollView?> = when (currentPage) {
            Page.HOME -> makeHomePage(uiCtx, ui, data)
            Page.PERIODIC_GRID -> PeriodicPages.buildGridPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, initialFilter = tableFilter,
                initialCrownAxis = crownAxis, savedViewport = savedTableViewport, dialogStyle = dialogStyle,
                motionEnabled = prefs.motionEnabled, contentWidthDp = widthDp,
                onBack = { navigateBack() },
                onSwitchToList = { replacePage(Page.PERIODIC_LIST, Transition.FADE) },
                onElementClick = { openElement(it.z) },
                onFilterChanged = { tableFilter = it; replacePage(Page.PERIODIC_GRID, Transition.SWAP) },
                onCrownAxisChanged = { crownAxis = it },
                onShowDialog = ::trackDialog,
                onTableCreated = { currentTable = it },
            ) to null
            Page.PERIODIC_LIST -> PeriodicPages.buildListPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, browseMode = browseMode, contentWidthDp = widthDp,
                onBack = { navigateBack() },
                onSwitchToGrid = { replacePage(Page.PERIODIC_GRID, Transition.FADE) },
                onBrowseModeChanged = { browseMode = it; replacePage(Page.PERIODIC_LIST, Transition.SWAP, resetScroll = true) },
                onElementClick = { openElement(it.z) },
            )
            Page.ELEMENT_DETAIL -> {
                val el = data.elementsByNumber[selectedElementZ] ?: data.elements.first()
                PeriodicPages.buildDetailPage(
                    context = uiCtx, ui = ui, repo = data, element = el, isZh = isZh,
                    gradientPrimary = prefs.gradientPrimary, contentWidthDp = widthDp,
                    onBack = { navigateBack() },
                    onNavigateElement = { nextZ ->
                        val targetZ = nextZ.coerceIn(1, 118)
                        val trans = if (targetZ < selectedElementZ) Transition.FADE_PREV else Transition.FADE
                        selectedElementZ = targetZ
                        replacePage(Page.ELEMENT_DETAIL, trans, resetScroll = true)
                    },
                    onOpenEquationsForElement = { sym ->
                        eqElementFilter = sym; eqOrganicFilter = null
                        navigateTo(Page.EQUATIONS_LIST, resetScroll = true)
                    },
                )
            }
            Page.SEARCH -> ChemistryPages.buildSearchPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, initialQuery = searchQuery,
                onBack = { navigateBack() },
                onQueryChanged = { searchQuery = it },
                onOpenElement = { openElement(it.z) },
                onOpenEquation = { openEq(it.id) },
                onOpenIon = { selectedIonId = it.id; navigateTo(Page.ION_DETAIL, resetScroll = true) },
                onOpenOrganic = { openOrg(it.id) },
            )
            Page.EQUATIONS_LIST -> ChemistryPages.buildEquationsListPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, selectedDomain = selectedEqDomain,
                selectedGroup = selectedEqGroup, elementSymbolFilter = eqElementFilter, organicGroupFilter = eqOrganicFilter,
                contentWidthDp = widthDp, dialogStyle = dialogStyle,
                onBack = { navigateBack() },
                onDomainSelected = { selectedEqDomain = it; selectedEqGroup = "all"; replacePage(Page.EQUATIONS_LIST, Transition.SWAP, resetScroll = true) },
                onGroupSelected = { selectedEqGroup = it; replacePage(Page.EQUATIONS_LIST, Transition.SWAP, resetScroll = true) },
                onClearFilter = { eqElementFilter = null; eqOrganicFilter = null; replacePage(Page.EQUATIONS_LIST, Transition.SWAP, resetScroll = true) },
                onEquationClick = { openEq(it.id) },
                onShowDialog = ::trackDialog,
            )
            Page.EQUATION_DETAIL -> ChemistryPages.buildEquationDetailPage(
                context = uiCtx, ui = ui, repo = data, eq = data.equations.firstOrNull { it.id == selectedEqId } ?: data.equations.first(),
                isZh = isZh, onBack = { navigateBack() }, onOpenElement = { openElement(it.z) }, onOpenOrganic = { openOrg(it.id) },
            )
            Page.IONS_LIST -> ChemistryPages.buildIonsListPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, filterTab = ionFilterTab, contentWidthDp = widthDp,
                onBack = { navigateBack() },
                onTabChanged = { ionFilterTab = it; replacePage(Page.IONS_LIST, Transition.SWAP, resetScroll = true) },
                onIonClick = { selectedIonId = it.id; navigateTo(Page.ION_DETAIL, resetScroll = true) },
            )
            Page.ION_DETAIL -> ChemistryPages.buildIonDetailPage(uiCtx, ui, data.ions.firstOrNull { it.id == selectedIonId } ?: data.ions.first(), isZh) { navigateBack() }
            Page.ORGANIC_LIST -> ChemistryPages.buildOrganicListPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, contentWidthDp = widthDp,
                onBack = { navigateBack() }, onGroupClick = { openOrg(it.id) },
            )
            Page.ORGANIC_DETAIL -> ChemistryPages.buildOrganicDetailPage(
                context = uiCtx, ui = ui, repo = data, org = data.organicGroups.firstOrNull { it.id == selectedOrganicId } ?: data.organicGroups.first(),
                isZh = isZh, onBack = { navigateBack() },
                onOpenEquationsForOrganic = { orgId ->
                    eqElementFilter = null; eqOrganicFilter = orgId
                    navigateTo(Page.EQUATIONS_LIST, resetScroll = true)
                },
                onOpenEquation = { openEq(it.id) },
            )
            Page.SOLUBILITY -> ChemistryPages.buildSolubilityPage(
                context = uiCtx, ui = ui, repo = data, isZh = isZh, matrixMode = solMatrixMode,
                byCation = solByCation, selectedIonIdx = solSelectedIdx, initialCrownAxis = solCrownAxis,
                savedViewport = savedMatrixViewport, motionEnabled = prefs.motionEnabled, contentWidthDp = widthDp,
                dialogStyle = dialogStyle,
                onBack = { navigateBack() },
                onToggleMatrix = { solMatrixMode = it; replacePage(Page.SOLUBILITY, Transition.SWAP) },
                onToggleAxis = { solByCation = it; solSelectedIdx = 0; replacePage(Page.SOLUBILITY, Transition.SWAP) },
                onSelectIon = { solSelectedIdx = it; replacePage(Page.SOLUBILITY, Transition.SWAP) },
                onCrownAxisChanged = { solCrownAxis = it },
                onMatrixCreated = { currentMatrix = it },
                onShowDialog = ::trackDialog,
            )
            Page.CALCULATOR -> ChemistryPages.buildCalculatorPage(uiCtx, ui, data, isZh, calcFormula, { navigateBack() }) { calcFormula = it }
            Page.REFERENCE -> ChemistryPages.buildReferencePage(uiCtx, ui, data, isZh) { navigateBack() }
            Page.SETTINGS -> ChemistryPages.buildSettingsHomePage(
                context = uiCtx, ui = ui, prefs = prefs, onBack = { navigateBack() },
                onOpenAppearance = { navigateTo(Page.SETTINGS_APPEARANCE) },
                onOpenCrown = { navigateTo(Page.SETTINGS_CROWN) },
                onOpenLanguage = { navigateTo(Page.SETTINGS_LANGUAGE) },
                onOpenTablePrefs = { navigateTo(Page.SETTINGS_TABLE_PREFS) },
                onOpenAbout = { navigateTo(Page.ABOUT) },
                onResetDefaults = { recreate() },
                onShowDialog = ::trackDialog,
            )
            Page.SETTINGS_APPEARANCE -> ChemistryPages.buildAppearanceSettingsPage(uiCtx, ui, prefs, { navigateBack() }, ::rerender)
            Page.SETTINGS_CROWN -> ChemistryPages.buildCrownSettingsPage(uiCtx, ui, prefs, { navigateBack() }) {
                invalidateSettingsPreview(); rebuildCrownConfig()
            }
            Page.SETTINGS_LANGUAGE -> ChemistryPages.buildLanguageSettingsPage(uiCtx, ui, prefs, { navigateBack() }) { recreate() }
            Page.SETTINGS_TABLE_PREFS -> ChemistryPages.buildTablePrefsPage(uiCtx, ui, prefs) { navigateBack() }
            Page.ABOUT -> ChemistryPages.buildAboutPage(uiCtx, ui, data, prefs, { navigateBack() }, ::trackDialog)
        }

        val nextView = pair.first
        currentScroll = pair.second?.apply { id = R.id.page_scroll; isSaveEnabled = false }
        if (currentPage == Page.SETTINGS && currentScroll != null) {
            cachedSettingsView = nextView
            cachedSettingsScroll = currentScroll
            cachedSettingsDark = isDark
            cachedSettingsMotion = prefs.motionEnabled
        }
        val prevView = currentView
        currentView = nextView

        when (if (prefs.motionEnabled) transition else Transition.NONE) {
            Transition.NONE -> attachSole(nextView)
            Transition.PUSH -> MiniTransitions.pushHorizontal(rootContainer, prevView, nextView, tokens)
            Transition.POP -> if (prevView != null) MiniTransitions.popHorizontal(rootContainer, prevView, nextView, dragOffsetX = dragOffsetX, tokens = tokens) else attachSole(nextView)
            Transition.FADE -> { attachSole(nextView); MiniTransitions.enterFadeSlide(nextView, tokens) }
            Transition.FADE_PREV -> { attachSole(nextView); MiniTransitions.enterFadeSlide(nextView, tokens, fromRight = false) }
            Transition.SWAP -> MiniTransitions.swapContent(rootContainer, nextView, tokens)
        }
        finishRender()
    }

    private fun trackDialog(dialog: Dialog) {
        MiniDialogSwipe.attach(dialog, tokens)
        dialogHost.show(dialog)
    }
}
