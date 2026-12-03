package com.stroexd.hsdecktracker.overlay

import android.content.Context
import android.graphics.Rect
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import com.stroexd.hsdecktracker.R
import com.stroexd.hsdecktracker.appContainer
import com.stroexd.hsdecktracker.core.tracker.CoachMechanics
import com.stroexd.hsdecktracker.core.vision.VisionGameTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

internal enum class CoachPanel(val title: Int, val preferences: String, val verticalOffset: Float) {
    DECK(R.string.coach_deck, "coach_overlay_layout", 0f),
    OPPONENT(R.string.coach_opponent, "coach_overlay_opponent", 0.10f),
    MECHANICS(R.string.coach_mechanics, "coach_overlay_mechanics", 0.55f),
    SECRETS(R.string.coach_secrets, "coach_overlay_secrets", 0.10f),
    TACTICS(R.string.coach_tactics, "coach_overlay_tactics", 0.55f),
}

internal class OverlayLayoutState(context: Context) {
    private val preferences = context.getSharedPreferences(CoachPanel.DECK.preferences, Context.MODE_PRIVATE)
    var locked by mutableStateOf(true)
    var fontScale by mutableFloatStateOf(preferences.getFloat("font_scale", 1f).coerceIn(0.85f, 1.4f))
        private set

    fun adjustFont(delta: Float) {
        fontScale = (fontScale + delta).coerceIn(0.85f, 1.4f)
        preferences.edit().putFloat("font_scale", fontScale).apply()
    }
}

internal class OverlayPanels(context: Context, onClose: () -> Unit) {
    private val container = context.appContainer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val layout = OverlayLayoutState(context)
    private var relevant = emptySet<CoachPanel>()
    private val windows = CoachPanel.entries.associateWith { kind ->
        OverlayWindow(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, onClose, kind, layout) { locked ->
            layout.locked = locked
            windowsLockChanged()
        }
    }

    val bounds: List<Rect> get() = windows.values.mapNotNull { it.bounds }

    fun show() {
        updateVisibility()
        scope.launch {
            combine(container.tracker.state, container.recognition, container.cards.state) { state, recognition, cards ->
                buildSet {
                    if (state != null && recognition.active && recognition.phase == VisionGameTracker.Phase.PLAYING) {
                        if (state.opponentCards.any { cards.db.byDbfId(it) != null }) add(CoachPanel.OPPONENT)
                        if (CoachMechanics.observedOpponentCthunPieces(state, cards.db) > 0) add(CoachPanel.MECHANICS)
                    }
                }
            }.collect {
                relevant = it
                updateVisibility()
            }
        }
    }

    private fun windowsLockChanged() {
        windows.values.forEach { it.onLockChanged() }
        updateVisibility()
    }

    private fun updateVisibility() {
        windows.forEach { (kind, window) ->
            if (kind == CoachPanel.DECK || !layout.locked || kind in relevant) window.show() else window.hide()
        }
    }

    fun destroy() {
        scope.cancel()
        windows.values.forEach { it.destroy() }
    }
}
