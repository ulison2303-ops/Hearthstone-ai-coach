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
    private val layout = OverlayLayoutState(context)
    private val window: OverlayWindow = OverlayWindow(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        onClose, CoachPanel.DECK, layout, ::setLocked)

    private fun setLocked(value: Boolean) {
        layout.locked = value
        window.onLockChanged()
    }

    val bounds: List<Rect> get() = listOfNotNull(window.bounds)
    fun show() = window.show()
    fun destroy() = window.destroy()
}
