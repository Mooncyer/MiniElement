package com.mooncyer.minielement

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsetsController
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import android.widget.SeekBar
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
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
import mini.ui.CrownMode
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniStatus
import mini.ui.MiniTokens
import mini.ui.MiniTransitions
import mini.ui.MiniUi
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private enum class Page {
        HOME,
        PERIODIC_GRID,
        PERIODIC_LIST,
        ELEMENT_DETAIL,
        SEARCH,
        EQUATIONS_LIST,
        EQUATION_DETAIL,
        IONS_LIST,
        ION_DETAIL,
        ORGANIC_LIST,
        ORGANIC_DETAIL,
        SOLUBILITY,
        CALCULATOR,
        REFERENCE,
        SETTINGS,
        ABOUT,
    }

    private enum class Transition { NONE, PUSH, POP, FADE, FADE_PREV, SWAP }

    private val backStack = ArrayDeque<Page>()
    private val scrollPositions = IntArray(Page.entries.size)
    private val loaderExecutor = Executors.newSingleThreadExecutor()

    private lateinit var prefs: Prefs
    private lateinit var rootContainer: FrameLayout
    private var repo: ChemistryRepository? = null
    private var loadError: String? = null

    private var currentPage: Page = Page.HOME
    private var currentView: View? = null
    private var currentScroll: ScrollView? = null
    private var currentTable: PeriodicTableView? = null
    private var currentMatrix: SolubilityMatrixView? = null
    private var activeDialog: Dialog? = null

    private var backCallback: OnBackInvokedCallback? = null
    private var backCallbackRegistered = false

    // Crown fractional remainder scoped per target view to avoid losing slow dial steps.
    private var crownTargetRef: WeakReference<View>? = null
    private var crownRemainder = 0.0
    private var crownPixelsPerUnit = 4f

    // Left-edge swipe-to-go-back state (watch-friendly navigation without hardware back button).
    private var touchSlopPx = 0
    private var edgeBackZonePx = 0f
    private var edgeBackMinDragPx = 0f
    private var edgeBackTriggerPx = 0f
    private var edgeBackVelocityPx = 0f
    private var edgeBackTracking = false
    private var edgeBackActive = false
    private var edgeBackStartX = 0f
    private var edgeBackStartY = 0f
    private var velocityTracker: VelocityTracker? = null
    private val hitRect = Rect()

    // View state preserved across navigation, theme switches, and configuration changes
    private var selectedElementZ = 1
    private var tableFilter = TableFilter.ALL
    private var crownAxis = CrownAxis.Y
    private var savedTableViewport: FloatArray? = null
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

    private val isLight get() = prefs.themeMode.isLight(this)
    private val tokens: MiniTokens get() = ThemePalette.tokens(isLight)
    private val isZh: Boolean
        get() {
            val loc = if (Build.VERSION.SDK_INT >= 24) {
                resources.configuration.locales[0]
            } else {
                @Suppress("DEPRECATION")
                resources.configuration.locale
            }
            return loc?.language?.startsWith("zh", ignoreCase = true) == true
        }

    private fun themedUiContext(): Context {
        val themeRes = if (isLight) R.style.MiniElementTheme_LightWidgets else R.style.MiniElementTheme_DarkWidgets
        return ContextThemeWrapper(this, themeRes)
    }

    override fun attachBaseContext(newBase: Context) {
        val lang = Prefs.readLanguage(newBase)
        val tag = lang.tag
        if (tag == null) {
            super.attachBaseContext(newBase)
            return
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val d = resources.displayMetrics.density
        touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop
        edgeBackZonePx = 24f * d
        edgeBackMinDragPx = maxOf(touchSlopPx.toFloat(), 18f * d)
        edgeBackTriggerPx = 56f * d
        edgeBackVelocityPx = 420f * d
        rebuildCrownConfig()

        if (savedInstanceState != null) {
            currentPage = savedInstanceState.getString("page")?.let { runCatching { Page.valueOf(it) }.getOrNull() } ?: Page.HOME
            savedInstanceState.getStringArray("stack")?.forEach { name ->
                runCatching { Page.valueOf(name) }.getOrNull()?.let { backStack.addLast(it) }
            }
            savedInstanceState.getIntArray("scroll")?.takeIf { it.size == scrollPositions.size }?.copyInto(scrollPositions)
            selectedElementZ = savedInstanceState.getInt("z", 1).coerceIn(1, 118)
            tableFilter = savedInstanceState.getString("filter")?.let { runCatching { TableFilter.valueOf(it) }.getOrNull() } ?: TableFilter.ALL
            crownAxis = savedInstanceState.getString("axis")?.let { runCatching { CrownAxis.valueOf(it) }.getOrNull() } ?: CrownAxis.Y
            savedTableViewport = savedInstanceState.getFloatArray("viewport")
            browseMode = savedInstanceState.getString("browse")?.let { runCatching { BrowseMode.valueOf(it) }.getOrNull() } ?: BrowseMode.ALL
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

        rootContainer = FrameLayout(this).apply { setBackgroundColor(tokens.colors.background) }
        setContentView(rootContainer)
        configureSystemBars()
        updateSystemBarAppearance()
        loadRepository()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveTransientState()
        outState.putString("page", currentPage.name)
        outState.putStringArray("stack", backStack.map { it.name }.toTypedArray())
        outState.putIntArray("scroll", scrollPositions.copyOf())
        outState.putInt("z", selectedElementZ)
        outState.putString("filter", tableFilter.name)
        outState.putString("axis", crownAxis.name)
        savedTableViewport?.let { outState.putFloatArray("viewport", it) }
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
        if (repo != null) {
            rerender()
        }
    }

    override fun onDestroy() {
        releaseVelocityTracker()
        activeDialog?.setOnDismissListener(null)
        activeDialog?.dismiss()
        activeDialog = null
        if (::rootContainer.isInitialized) {
            for (i in 0 until rootContainer.childCount) {
                MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
            }
        }
        unregisterBackCallback()
        setCrownTarget(null)
        loaderExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (handleEdgeBack(ev)) return true
        return super.dispatchTouchEvent(ev)
    }

    private fun handleEdgeBack(ev: MotionEvent): Boolean {
        val canEdgeBack = backStack.isNotEmpty() &&
            activeDialog == null &&
            currentPage != Page.PERIODIC_GRID &&
            !(currentPage == Page.SOLUBILITY && solMatrixMode)
        if (!canEdgeBack) {
            if (edgeBackTracking || edgeBackActive) resetEdgeBack()
            return false
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetEdgeBack()
                if (ev.x <= edgeBackZonePx && !isTouchProtectedControl(rootContainer, ev.rawX, ev.rawY)) {
                    edgeBackTracking = true
                    edgeBackStartX = ev.x
                    edgeBackStartY = ev.y
                    velocityTracker = VelocityTracker.obtain().apply { addMovement(ev) }
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!edgeBackTracking) return false
                velocityTracker?.addMovement(ev)
                val dx = ev.x - edgeBackStartX
                val dy = ev.y - edgeBackStartY
                if (!edgeBackActive) {
                    if (abs(dy) > edgeBackMinDragPx && abs(dy) >= abs(dx)) {
                        resetEdgeBack()
                        return false
                    }
                    if (dx > edgeBackMinDragPx && dx > abs(dy) * 1.25f) {
                        edgeBackActive = true
                        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                        currentView?.translationX = dx.coerceAtLeast(0f)
                        return true
                    }
                    return false
                }
                currentView?.translationX = dx.coerceAtLeast(0f)
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!edgeBackTracking) return false
                val dx = ev.x - edgeBackStartX
                val active = edgeBackActive
                velocityTracker?.addMovement(ev)
                velocityTracker?.computeCurrentVelocity(1000)
                val vx = velocityTracker?.xVelocity ?: 0f
                resetEdgeBack()
                if (active) {
                    val threshold = minOf(edgeBackTriggerPx, rootContainer.width * 0.30f)
                    val shouldBack = (dx >= threshold && vx >= -edgeBackVelocityPx * 0.3f) ||
                        (vx >= edgeBackVelocityPx && dx >= edgeBackMinDragPx)
                    if (shouldBack) {
                        rootContainer.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        navigateBack()
                    } else {
                        currentView?.let { v ->
                            MiniTransitions.settle(
                                v,
                                horizontal = true,
                                target = 0f,
                                durationMs = if (prefs.motionEnabled) tokens.motion.pageExitMs.toLong() else 0L,
                            )
                        }
                    }
                    return true
                }
                return false
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                if (edgeBackActive) {
                    currentView?.let { v ->
                        MiniTransitions.settle(
                            v,
                            horizontal = true,
                            target = 0f,
                            durationMs = if (prefs.motionEnabled) tokens.motion.pageExitMs.toLong() else 0L,
                        )
                    }
                }
                resetEdgeBack()
                return false
            }
        }
        return false
    }

    private fun resetEdgeBack() {
        edgeBackTracking = false
        edgeBackActive = false
        releaseVelocityTracker()
    }

    private fun releaseVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun isTouchProtectedControl(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isShown) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        hitRect.set(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
        if (!hitRect.contains(rawX.roundToInt(), rawY.roundToInt())) return false
        if (view is SeekBar || view is HorizontalScrollView) return true
        if (view is EditText && view.hasSelection()) return true
        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0) {
                if (isTouchProtectedControl(view.getChildAt(i), rawX, rawY)) return true
            }
        }
        return false
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        dispatchCrownEvent(event) || super.dispatchGenericMotionEvent(event)

    /**
     * Boundary-aware crown dispatcher following smartwatch spec §4.1:
     * - Never treats AXIS_HSCROLL as a fallback for vertical scroll containers.
     * - Reads AXIS_SCROLL only for SOURCE_ROTARY_ENCODER.
     * - Returns false at scroll/zoom limits so platform handling is not silently swallowed.
     */
    private fun dispatchCrownEvent(event: MotionEvent): Boolean {
        if (!prefs.crownEnabled || activeDialog != null) return false
        if (event.actionMasked != MotionEvent.ACTION_SCROLL) return false
        val target = crownTargetRef?.get() ?: return false
        if (!target.isAttachedToWindow || !target.isShown) return false

        val delta = when (prefs.crownMode) {
            CrownMode.STANDARD -> {
                if (Build.VERSION.SDK_INT < 26 || !event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
                    return false
                }
                event.getAxisValue(MotionEvent.AXIS_SCROLL)
            }
            CrownMode.OPPO -> {
                val v = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                when {
                    v.isFinite() && v != 0f -> v
                    event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER) -> {
                        val s = event.getAxisValue(MotionEvent.AXIS_SCROLL)
                        if (s.isFinite() && s != 0f) s else 0f
                    }
                    else -> 0f
                }
            }
        }
        if (!delta.isFinite() || delta == 0f) return false

        val exact = (crownRemainder + (-delta.toDouble()) * crownPixelsPerUnit)
            .coerceIn(-Int.MAX_VALUE.toDouble(), Int.MAX_VALUE.toDouble())
        val pixels = exact.roundToInt()
        val direction = if ((if (pixels != 0) pixels else exact.toFloat().roundToInt()) >= 0) {
            if (exact >= 0.0) 1 else -1
        } else {
            -1
        }

        val canConsume = when (target) {
            is PeriodicTableView -> target.canHandleCrown(direction)
            is SolubilityMatrixView -> target.canHandleCrown(direction)
            else -> target.canScrollVertically(direction)
        }
        if (!canConsume) {
            crownRemainder = 0.0
            return false
        }
        if (pixels == 0) {
            crownRemainder = exact
            return true
        }
        crownRemainder = exact - pixels
        target.scrollBy(0, pixels)
        return true
    }

    @Deprecated("Fallback for API < 33; API 33+ uses OnBackInvokedDispatcher.")
    override fun onBackPressed() {
        if (backStack.isEmpty()) finish() else navigateBack()
    }

    private fun loadRepository() {
        loadError = null
        val ui = MiniUi(themedUiContext(), tokens)
        val loadingPage = ui.page().apply {
            addView(
                ui.status(MiniStatus.LOADING, getString(R.string.loading)),
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
            )
        }
        rootContainer.removeAllViews()
        rootContainer.addView(loadingPage)

        loaderExecutor.execute {
            val result = runCatching { ChemistryRepository.load(assets) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.onSuccess { loaded ->
                    repo = loaded
                    render(Transition.NONE)
                }.onFailure { err ->
                    loadError = err.message ?: err.javaClass.simpleName
                    showLoadError()
                }
            }
        }
    }

    private fun showLoadError() {
        val ui = MiniUi(themedUiContext(), tokens)
        val retryBtn = ui.button(getString(R.string.retry), MiniButtonStyle.PRIMARY) { loadRepository() }
        val errorPage = ui.page().apply {
            addView(ui.status(MiniStatus.ERROR, getString(R.string.load_error), loadError, retryBtn))
        }
        rootContainer.removeAllViews()
        rootContainer.addView(errorPage)
    }

    private fun rebuildCrownConfig() {
        val nextPx = (prefs.crownDpPerUnit * resources.displayMetrics.density).coerceAtLeast(1f)
        if (nextPx != crownPixelsPerUnit) {
            crownPixelsPerUnit = nextPx
            crownRemainder = 0.0
        }
        syncCrownTarget()
    }

    private fun setCrownTarget(view: View?) {
        if (crownTargetRef?.get() !== view) {
            crownRemainder = 0.0
        }
        crownTargetRef = view?.let(::WeakReference)
    }

    private fun syncCrownTarget() {
        if (!prefs.crownEnabled || activeDialog != null) {
            setCrownTarget(null)
            return
        }
        setCrownTarget(currentTable ?: currentMatrix ?: currentScroll)
    }

    private fun saveTransientState() {
        currentScroll?.let { scrollPositions[currentPage.ordinal] = it.scrollY }
        currentTable?.let { savedTableViewport = it.viewportState() }
    }

    private fun navigateTo(next: Page, transition: Transition = Transition.PUSH) {
        if (next == currentPage) return
        saveTransientState()
        backStack.addLast(currentPage)
        currentPage = next
        render(transition)
    }

    private fun replacePage(next: Page, transition: Transition = Transition.FADE) {
        saveTransientState()
        currentPage = next
        render(transition)
    }

    private fun navigateBack() {
        if (backStack.isEmpty()) {
            finish()
            return
        }
        saveTransientState()
        currentPage = backStack.removeLast()
        render(Transition.POP)
    }

    private fun rerender() {
        saveTransientState()
        render(Transition.NONE)
    }

    private fun initialContentWidthDp(): Float {
        val cfg = resources.configuration
        val d = tokens.dimensions
        val shortSideDp = minOf(cfg.screenWidthDp, cfg.screenHeightDp)
        val gutterDp = if (cfg.isScreenRound) {
            maxOf(d.pageMargin, (shortSideDp * (d.roundHorizontalPercent / 100f)).roundToInt())
        } else 0
        return (cfg.screenWidthDp - gutterDp * 2).coerceAtLeast(0).toFloat()
    }

    private fun render(transition: Transition) {
        val data = repo ?: return
        setCrownTarget(null)
        configureSystemBars()
        rootContainer.setBackgroundColor(tokens.colors.background)

        val uiCtx = themedUiContext()
        val ui = MiniUi(uiCtx, tokens)
        val widthDp = initialContentWidthDp()
        val dialogStyle = if (prefs.fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD

        currentTable = null
        currentMatrix = null
        currentScroll = null

        val pair: Pair<View, ScrollView?> = when (currentPage) {
            Page.HOME -> ChemistryPages.buildHomePage(
                context = uiCtx,
                ui = ui,
                repo = data,
                prefs = prefs,
                contentWidthDp = widthDp,
                onOpenTable = { navigateTo(if (prefs.defaultGrid) Page.PERIODIC_GRID else Page.PERIODIC_LIST) },
                onOpenSearch = { navigateTo(Page.SEARCH) },
                onOpenEquations = {
                    eqElementFilter = null
                    eqOrganicFilter = null
                    navigateTo(Page.EQUATIONS_LIST)
                },
                onOpenIons = { navigateTo(Page.IONS_LIST) },
                onOpenOrganic = { navigateTo(Page.ORGANIC_LIST) },
                onOpenSolubility = { navigateTo(Page.SOLUBILITY) },
                onOpenCalculator = { navigateTo(Page.CALCULATOR) },
                onOpenReference = { navigateTo(Page.REFERENCE) },
                onOpenSettings = { navigateTo(Page.SETTINGS) },
                onOpenAbout = { navigateTo(Page.ABOUT) },
            )
            Page.PERIODIC_GRID -> {
                val view = PeriodicPages.buildGridPage(
                    context = uiCtx,
                    ui = ui,
                    repo = data,
                    isZh = isZh,
                    initialFilter = tableFilter,
                    initialCrownAxis = crownAxis,
                    savedViewport = savedTableViewport,
                    dialogStyle = dialogStyle,
                    motionEnabled = prefs.motionEnabled,
                    contentWidthDp = widthDp,
                    onBack = ::navigateBack,
                    onSwitchToList = { replacePage(Page.PERIODIC_LIST, Transition.FADE) },
                    onElementClick = { el ->
                        selectedElementZ = el.z
                        scrollPositions[Page.ELEMENT_DETAIL.ordinal] = 0
                        navigateTo(Page.ELEMENT_DETAIL)
                    },
                    onFilterChanged = { next ->
                        tableFilter = next
                        replacePage(Page.PERIODIC_GRID, Transition.SWAP)
                    },
                    onCrownAxisChanged = { next -> crownAxis = next },
                    onShowDialog = ::trackDialog,
                    onTableCreated = { currentTable = it },
                )
                view to null
            }
            Page.PERIODIC_LIST -> PeriodicPages.buildListPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                browseMode = browseMode,
                contentWidthDp = widthDp,
                onBack = ::navigateBack,
                onSwitchToGrid = { replacePage(Page.PERIODIC_GRID, Transition.FADE) },
                onBrowseModeChanged = { next ->
                    browseMode = next
                    scrollPositions[Page.PERIODIC_LIST.ordinal] = 0
                    replacePage(Page.PERIODIC_LIST, Transition.SWAP)
                },
                onElementClick = { el ->
                    selectedElementZ = el.z
                    scrollPositions[Page.ELEMENT_DETAIL.ordinal] = 0
                    navigateTo(Page.ELEMENT_DETAIL)
                },
            )
            Page.ELEMENT_DETAIL -> {
                val el = data.elementsByNumber[selectedElementZ] ?: data.elements.first()
                PeriodicPages.buildDetailPage(
                    context = uiCtx,
                    ui = ui,
                    repo = data,
                    element = el,
                    isZh = isZh,
                    gradientPrimary = prefs.gradientPrimary,
                    contentWidthDp = widthDp,
                    onBack = ::navigateBack,
                    onNavigateElement = { nextZ ->
                        val targetZ = nextZ.coerceIn(1, 118)
                        val trans = if (targetZ < selectedElementZ) Transition.FADE_PREV else Transition.FADE
                        selectedElementZ = targetZ
                        scrollPositions[Page.ELEMENT_DETAIL.ordinal] = 0
                        replacePage(Page.ELEMENT_DETAIL, trans)
                    },
                    onOpenEquationsForElement = { sym ->
                        eqElementFilter = sym
                        eqOrganicFilter = null
                        scrollPositions[Page.EQUATIONS_LIST.ordinal] = 0
                        navigateTo(Page.EQUATIONS_LIST)
                    },
                )
            }
            Page.SEARCH -> ChemistryPages.buildSearchPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                initialQuery = searchQuery,
                onBack = ::navigateBack,
                onQueryChanged = { searchQuery = it },
                onOpenElement = { el ->
                    selectedElementZ = el.z
                    scrollPositions[Page.ELEMENT_DETAIL.ordinal] = 0
                    navigateTo(Page.ELEMENT_DETAIL)
                },
                onOpenEquation = { eq ->
                    selectedEqId = eq.id
                    scrollPositions[Page.EQUATION_DETAIL.ordinal] = 0
                    navigateTo(Page.EQUATION_DETAIL)
                },
                onOpenIon = { ion ->
                    selectedIonId = ion.id
                    scrollPositions[Page.ION_DETAIL.ordinal] = 0
                    navigateTo(Page.ION_DETAIL)
                },
                onOpenOrganic = { org ->
                    selectedOrganicId = org.id
                    scrollPositions[Page.ORGANIC_DETAIL.ordinal] = 0
                    navigateTo(Page.ORGANIC_DETAIL)
                },
            )
            Page.EQUATIONS_LIST -> ChemistryPages.buildEquationsListPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                selectedDomain = selectedEqDomain,
                selectedGroup = selectedEqGroup,
                elementSymbolFilter = eqElementFilter,
                organicGroupFilter = eqOrganicFilter,
                contentWidthDp = widthDp,
                dialogStyle = dialogStyle,
                onBack = ::navigateBack,
                onDomainSelected = { d ->
                    selectedEqDomain = d
                    selectedEqGroup = "all"
                    scrollPositions[Page.EQUATIONS_LIST.ordinal] = 0
                    replacePage(Page.EQUATIONS_LIST, Transition.SWAP)
                },
                onGroupSelected = { g ->
                    selectedEqGroup = g
                    scrollPositions[Page.EQUATIONS_LIST.ordinal] = 0
                    replacePage(Page.EQUATIONS_LIST, Transition.SWAP)
                },
                onClearFilter = {
                    eqElementFilter = null
                    eqOrganicFilter = null
                    scrollPositions[Page.EQUATIONS_LIST.ordinal] = 0
                    replacePage(Page.EQUATIONS_LIST, Transition.SWAP)
                },
                onEquationClick = { eq ->
                    selectedEqId = eq.id
                    scrollPositions[Page.EQUATION_DETAIL.ordinal] = 0
                    navigateTo(Page.EQUATION_DETAIL)
                },
                onShowDialog = ::trackDialog,
            )
            Page.EQUATION_DETAIL -> {
                val eq = data.equations.firstOrNull { it.id == selectedEqId } ?: data.equations.first()
                ChemistryPages.buildEquationDetailPage(
                    context = uiCtx,
                    ui = ui,
                    repo = data,
                    eq = eq,
                    isZh = isZh,
                    onBack = ::navigateBack,
                    onOpenElement = { el ->
                        selectedElementZ = el.z
                        scrollPositions[Page.ELEMENT_DETAIL.ordinal] = 0
                        navigateTo(Page.ELEMENT_DETAIL)
                    },
                    onOpenOrganic = { org ->
                        selectedOrganicId = org.id
                        scrollPositions[Page.ORGANIC_DETAIL.ordinal] = 0
                        navigateTo(Page.ORGANIC_DETAIL)
                    },
                )
            }
            Page.IONS_LIST -> ChemistryPages.buildIonsListPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                filterTab = ionFilterTab,
                contentWidthDp = widthDp,
                onBack = ::navigateBack,
                onTabChanged = { tab ->
                    ionFilterTab = tab
                    scrollPositions[Page.IONS_LIST.ordinal] = 0
                    replacePage(Page.IONS_LIST, Transition.SWAP)
                },
                onIonClick = { ion ->
                    selectedIonId = ion.id
                    scrollPositions[Page.ION_DETAIL.ordinal] = 0
                    navigateTo(Page.ION_DETAIL)
                },
            )
            Page.ION_DETAIL -> {
                val ion = data.ions.firstOrNull { it.id == selectedIonId } ?: data.ions.first()
                ChemistryPages.buildIonDetailPage(uiCtx, ui, ion, isZh, ::navigateBack)
            }
            Page.ORGANIC_LIST -> ChemistryPages.buildOrganicListPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                contentWidthDp = widthDp,
                onBack = ::navigateBack,
                onGroupClick = { org ->
                    selectedOrganicId = org.id
                    scrollPositions[Page.ORGANIC_DETAIL.ordinal] = 0
                    navigateTo(Page.ORGANIC_DETAIL)
                },
            )
            Page.ORGANIC_DETAIL -> {
                val org = data.organicGroups.firstOrNull { it.id == selectedOrganicId } ?: data.organicGroups.first()
                ChemistryPages.buildOrganicDetailPage(
                    context = uiCtx,
                    ui = ui,
                    repo = data,
                    org = org,
                    isZh = isZh,
                    onBack = ::navigateBack,
                    onOpenEquationsForOrganic = { orgId ->
                        eqElementFilter = null
                        eqOrganicFilter = orgId
                        scrollPositions[Page.EQUATIONS_LIST.ordinal] = 0
                        navigateTo(Page.EQUATIONS_LIST)
                    },
                    onOpenEquation = { eq ->
                        selectedEqId = eq.id
                        scrollPositions[Page.EQUATION_DETAIL.ordinal] = 0
                        navigateTo(Page.EQUATION_DETAIL)
                    },
                )
            }
            Page.SOLUBILITY -> ChemistryPages.buildSolubilityPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                matrixMode = solMatrixMode,
                byCation = solByCation,
                selectedIonIdx = solSelectedIdx,
                dialogStyle = dialogStyle,
                onBack = ::navigateBack,
                onToggleMatrix = { m ->
                    solMatrixMode = m
                    replacePage(Page.SOLUBILITY, Transition.SWAP)
                },
                onToggleAxis = { byCat ->
                    solByCation = byCat
                    solSelectedIdx = 0
                    replacePage(Page.SOLUBILITY, Transition.SWAP)
                },
                onSelectIon = { idx ->
                    solSelectedIdx = idx
                    replacePage(Page.SOLUBILITY, Transition.SWAP)
                },
                onMatrixCreated = { currentMatrix = it },
                onShowDialog = ::trackDialog,
            )
            Page.CALCULATOR -> ChemistryPages.buildCalculatorPage(
                context = uiCtx,
                ui = ui,
                repo = data,
                isZh = isZh,
                initialFormula = calcFormula,
                onBack = ::navigateBack,
                onFormulaChanged = { calcFormula = it },
            )
            Page.REFERENCE -> ChemistryPages.buildReferencePage(uiCtx, ui, data, isZh, ::navigateBack)
            Page.SETTINGS -> ChemistryPages.buildSettingsPage(
                context = uiCtx,
                ui = ui,
                prefs = prefs,
                onBack = ::navigateBack,
                onThemeOrStyleChanged = ::rerender,
                onLanguageChanged = { recreate() },
                onCrownChanged = ::rebuildCrownConfig,
                onShowDialog = ::trackDialog,
            )
            Page.ABOUT -> ChemistryPages.buildAboutPage(uiCtx, ui, data, prefs, ::navigateBack, ::trackDialog)
        }

        val nextView = pair.first
        currentScroll = pair.second?.apply {
            id = R.id.page_scroll
            isSaveEnabled = false
        }
        val prevView = currentView
        currentView = nextView

        val effective = if (prefs.motionEnabled) transition else Transition.NONE
        when (effective) {
            Transition.NONE -> {
                for (i in 0 until rootContainer.childCount) {
                    MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
                }
                rootContainer.removeAllViews()
                rootContainer.addView(
                    nextView,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
                )
            }
            Transition.PUSH -> MiniTransitions.pushHorizontal(rootContainer, prevView, nextView, tokens)
            Transition.POP -> {
                if (prevView != null) {
                    MiniTransitions.popHorizontal(rootContainer, prevView, nextView, tokens = tokens)
                } else {
                    rootContainer.removeAllViews()
                    rootContainer.addView(
                        nextView,
                        FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
                    )
                }
            }
            Transition.FADE -> {
                for (i in 0 until rootContainer.childCount) {
                    MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
                }
                rootContainer.removeAllViews()
                rootContainer.addView(
                    nextView,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
                )
                MiniTransitions.enterFadeSlide(nextView, tokens)
            }
            Transition.FADE_PREV -> {
                for (i in 0 until rootContainer.childCount) {
                    MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
                }
                rootContainer.removeAllViews()
                rootContainer.addView(
                    nextView,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
                )
                MiniTransitions.enterFadeSlide(nextView, tokens, fromRight = false)
            }
            Transition.SWAP -> MiniTransitions.swapContent(rootContainer, nextView, tokens)
        }

        updateSystemBarAppearance()
        syncBackCallback()
        syncCrownTarget()

        val savedY = scrollPositions[currentPage.ordinal]
        val scrollView = currentScroll
        if (scrollView != null && savedY > 0) {
            val obs = scrollView.viewTreeObserver
            obs.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val live = scrollView.viewTreeObserver
                    if (live.isAlive) live.removeOnPreDrawListener(this)
                    else if (obs.isAlive) obs.removeOnPreDrawListener(this)
                    if (currentScroll === scrollView) scrollView.scrollTo(0, savedY)
                    return true
                }
            })
        }
    }

    private fun trackDialog(dialog: Dialog) {
        activeDialog?.setOnDismissListener(null)
        activeDialog?.dismiss()
        activeDialog = dialog
        setCrownTarget(null)
        dialog.setOnDismissListener {
            if (activeDialog === dialog) activeDialog = null
            syncCrownTarget()
        }
        dialog.show()
    }

    private fun syncBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return
        val cb = backCallback ?: OnBackInvokedCallback { navigateBack() }.also { backCallback = it }
        val need = backStack.isNotEmpty()
        if (need && !backCallbackRegistered) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
            backCallbackRegistered = true
        } else if (!need && backCallbackRegistered) {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb)
            backCallbackRegistered = false
        }
    }

    private fun unregisterBackCallback() {
        if (Build.VERSION.SDK_INT >= 33 && backCallbackRegistered) {
            backCallback?.let(onBackInvokedDispatcher::unregisterOnBackInvokedCallback)
            backCallbackRegistered = false
        }
    }

    @Suppress("DEPRECATION")
    private fun configureSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (isLight) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (isLight && Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = flags
        }
        if (Build.VERSION.SDK_INT < 35) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }

    private fun updateSystemBarAppearance() {
        if (Build.VERSION.SDK_INT < 30) return
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (isLight) mask else 0, mask)
    }
}
