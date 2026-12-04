package com.stroexd.hsdecktracker.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.RoundedCorner
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.stroexd.hsdecktracker.appContainer
import com.stroexd.hsdecktracker.core.vision.OverlayLayout
import com.stroexd.hsdecktracker.core.vision.OverlaySide
import com.stroexd.hsdecktracker.core.vision.ScreenBox
import com.stroexd.hsdecktracker.ui.ProvideAppLocale
import com.stroexd.hsdecktracker.ui.theme.HsTheme
import com.stroexd.hsdecktracker.vision.realDisplaySize
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal class OverlayWindow(
    private val context: Context,
    windowType: Int,
    private val onClose: () -> Unit,
    private val kind: CoachPanel,
    private val layout: OverlayLayoutState,
    private val onLayoutLockedChange: (Boolean) -> Unit,
) : LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val density = context.resources.displayMetrics.density
    private var view: ComposeView? = null
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        windowType,
        // Absolute screen coordinates, including the area around the camera
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private var side = context.appContainer.settings.value.overlaySide
    private var panel = ScreenBox(0, 0, 0, 0)
    private val placement = context.getSharedPreferences(kind.preferences, Context.MODE_PRIVATE)
    private val layoutLocked get() = layout.locked
    private var custom = placement.getBoolean("custom", false)
    private var desiredX = placement.getFloat("x", 0f)
    private var desiredY = placement.getFloat("y", 0f)
    private var desiredWidth = placement.getFloat("width", 180f)
    private var desiredHeight = placement.getFloat("height", 360f)
    private var fixedHeight by mutableStateOf(placement.getBoolean("fixed_height", false))
    private var collapsed = kind == CoachPanel.DECK && placement.getBoolean("collapsed", false)
    private var panelSize by mutableStateOf(DpSize.Zero)

    private val rotationListener = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(displayId: Int) = place()
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
    }

    /** Where the overlay covers the screen, so recognition can ignore it. */
    @Volatile
    var bounds: Rect? = null
        private set

    init {
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun show() {
        view?.let {
            if (it.visibility != View.VISIBLE) {
                it.visibility = View.VISIBLE
                place()
            }
            return
        }
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@OverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@OverlayWindow)
            setContent {
                val locale by context.appContainer.appLocale.collectAsStateWithLifecycle()
                ProvideAppLocale(locale) {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * layout.fontScale)) {
                        HsTheme {
                            OverlayContent(
                                kind = kind,
                                panelSize = panelSize,
                                fixedHeight = fixedHeight,
                                layoutLocked = layoutLocked,
                                onLayoutLockedChange = onLayoutLockedChange,
                                onAdjustFont = layout::adjustFont,
                                onDrag = { dx, dy -> moveBy(dx, dy) },
                                onDragEnd = { savePlacement() },
                                onResize = { dx, dy -> resizeBy(dx, dy) },
                                initiallyCollapsed = collapsed,
                                onCollapsedChange = { value ->
                                    collapsed = value
                                    place()
                                    savePlacement()
                                },
                                onClose = onClose,
                                onTextInput = { focusable -> setFocusable(focusable) },
                            )
                        }
                    }
                }
            }
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateBounds() }
        }
        view = composeView
        place()
        windowManager.addView(composeView, params)
        displayManager.registerDisplayListener(rotationListener, Handler(Looper.getMainLooper()))
        lifecycleScope.launch {
            context.appContainer.settings.settings.map { it.overlaySide }.distinctUntilChanged().collect {
                side = it
                if (!custom) place()
            }
        }
    }

    fun onLockChanged() {
        place()
        if (layoutLocked) savePlacement()
    }

    fun hide() {
        view?.visibility = View.GONE
        bounds = null
    }

    fun destroy() {
        savePlacement()
        displayManager.unregisterDisplayListener(rotationListener)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        bounds = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }

    private fun place() {
        val (width, height) = realDisplaySize(context)
        val (cornerRadius, cutouts) = screenEdges()
        panel = OverlayLayout.deckPanel(
            width,
            height,
            side,
            minWidth = px(MIN_WIDTH_DP),
            maxWidth = px(MAX_WIDTH_DP),
            tabletWidth = px(260f),
            gap = px(GAP_DP),
            cornerRadius = cornerRadius,
            cutouts = cutouts,
        )
        if (kind != CoachPanel.DECK) {
            val w = px(180f).coerceIn(1, width)
            val h = px(if (layoutLocked) 180f else 230f).coerceIn(1, height)
            val gap = px(GAP_DP)
            val columnsFromEdge = if (kind == CoachPanel.SECRETS || kind == CoachPanel.TACTICS) 1 else 0
            val offset = gap + columnsFromEdge * (w + gap)
            val x = (if (side == OverlaySide.RIGHT) offset else width - w - offset).coerceIn(0, width - w)
            val y = (height * kind.verticalOffset).toInt().coerceIn(0, height - h)
            panel = ScreenBox(x, y, x + w, y + h)
        }
        if (custom) {
            val w = px(desiredWidth.coerceIn(MIN_WIDTH_DP, MAX_CUSTOM_WIDTH_DP)).coerceAtMost(width).coerceAtLeast(1)
            val h = px(desiredHeight.coerceAtLeast(if (layoutLocked) MIN_HEIGHT_DP else 230f)).coerceAtMost(height).coerceAtLeast(1)
            val shownW = if (collapsed) px(BUBBLE_SIZE.value) else w
            val shownH = if (collapsed) px(BUBBLE_SIZE.value) else h
            val left = px(desiredX).coerceIn(0, (width - shownW).coerceAtLeast(0))
            val top = px(desiredY).coerceIn(0, (height - shownH).coerceAtLeast(0))
            panel = ScreenBox(left, top, left + w, top + h)
        }
        if (!layoutLocked && panel.height < px(230f).coerceAtMost(height)) {
            val h = px(230f).coerceAtMost(height)
            val y = panel.top.coerceAtMost(height - h)
            panel = ScreenBox(panel.left, y, panel.right, y + h)
        }
        if (layoutLocked) {
            val shown = if (collapsed) {
                val left = if (!custom && side == OverlaySide.RIGHT) panel.right - px(BUBBLE_SIZE.value) else panel.left
                ScreenBox(left, panel.top, left + px(BUBBLE_SIZE.value), panel.top + px(BUBBLE_SIZE.value))
            } else panel
            val safe = OverlayLayout.keepTurnButtonClear(shown, width, height, px(GAP_DP))
            if (safe != shown) {
                panel = if (collapsed) panel.copy(top = safe.top, bottom = safe.top + panel.height) else safe
                if (custom) {
                    desiredY = panel.top / density
                    if (!collapsed) desiredHeight = panel.height / density
                }
            }
        }
        panelSize = DpSize((panel.width / density).dp, (panel.height / density).dp)
        val x = if (!custom && collapsed && side == OverlaySide.RIGHT) panel.right - px(BUBBLE_SIZE.value) else panel.left
        // Display changes also fire for refresh rate switches, so only move when something changed
        val nextWidth = if (collapsed) WindowManager.LayoutParams.WRAP_CONTENT else panel.width
        if (x != params.x || panel.top != params.y || params.width != nextWidth) {
            params.width = nextWidth
            params.x = x
            params.y = panel.top
            view?.takeIf { it.isAttachedToWindow }?.let { windowManager.updateViewLayout(it, params) }
        }
        view?.post { updateBounds() }
    }

    private fun screenEdges(): Pair<Int, List<ScreenBox>> {
        if (Build.VERSION.SDK_INT < 30) return 0 to emptyList()
        val insets = windowManager.maximumWindowMetrics.windowInsets
        val cutouts = insets.displayCutout?.boundingRects.orEmpty().map { ScreenBox(it.left, it.top, it.right, it.bottom) }
        val cornerRadius = if (Build.VERSION.SDK_INT >= 31) {
            listOf(
                RoundedCorner.POSITION_TOP_LEFT,
                RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT,
                RoundedCorner.POSITION_BOTTOM_RIGHT,
            ).maxOf { insets.getRoundedCorner(it)?.radius ?: 0 }
        } else {
            0
        }
        return cornerRadius to cutouts
    }

    private fun beginCustomPlacement() {
        if (custom) return
        custom = true
        desiredX = params.x / density
        desiredY = params.y / density
        desiredWidth = panel.width / density
        desiredHeight = panel.height / density
    }

    private fun savePlacement() {
        placement.edit().putBoolean("custom", custom)
            .putFloat("x", desiredX).putFloat("y", desiredY)
            .putFloat("width", desiredWidth).putFloat("height", desiredHeight)
            .putBoolean("collapsed", collapsed)
            .putBoolean("fixed_height", fixedHeight).apply()
    }

    private fun resizeBy(dx: Float, dy: Float) {
        if (layoutLocked) return
        beginCustomPlacement()
        fixedHeight = true
        val (w, h) = realDisplaySize(context)
        desiredWidth = (panel.width / density + dx / density)
            .coerceIn(MIN_WIDTH_DP, (w / density).coerceAtLeast(MIN_WIDTH_DP).coerceAtMost(MAX_CUSTOM_WIDTH_DP))
        desiredHeight = (panel.height / density + dy / density)
            .coerceIn(MIN_HEIGHT_DP, (h / density).coerceAtLeast(MIN_HEIGHT_DP))
        place()
    }

    private fun updateBounds() {
        val current = view?.takeIf { it.visibility == View.VISIBLE && it.isAttachedToWindow } ?: return
        val location = IntArray(2)
        current.getLocationOnScreen(location)
        bounds = Rect(location[0], location[1], location[0] + current.width, location[1] + current.height)
    }

    private fun moveBy(dx: Float, dy: Float) {
        if (view == null || layoutLocked) return
        beginCustomPlacement()
        desiredX = params.x / density + dx / density
        desiredY = params.y / density + dy / density
        place()
        desiredX = params.x / density
        desiredY = params.y / density
    }

    private fun setFocusable(focusable: Boolean) {
        val current = view ?: return
        params.flags = if (focusable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        windowManager.updateViewLayout(current, params)
    }

    private fun px(dp: Float): Int = (dp * density).toInt()

    private companion object {
        const val MIN_WIDTH_DP = 160f
        const val MAX_WIDTH_DP = 200f
        const val GAP_DP = 4f
        const val MAX_CUSTOM_WIDTH_DP = 600f
        const val MIN_HEIGHT_DP = 180f
    }
}
