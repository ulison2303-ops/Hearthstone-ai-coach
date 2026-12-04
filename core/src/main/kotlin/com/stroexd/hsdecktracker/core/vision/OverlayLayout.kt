package com.stroexd.hsdecktracker.core.vision

import kotlin.math.max
import kotlin.math.min

/** A pixel rectangle on the screen. */
data class ScreenBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    fun intersects(other: ScreenBox): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

enum class OverlaySide { LEFT, RIGHT }

/**
 * Where the overlay fits next to Hearthstone's board. The board scales with the screen height and stays centered,
 * so wide phones keep empty curtains left and right. The overlay takes one of them, clear of camera cutouts, the
 * rounded display corners and the options button in the top right.
 */
object OverlayLayout {
    /** Board width per height, including where the opponent's played card appears (measured on a 20:9 phone). */
    const val BOARD_ASPECT = 1.64f

    /** Hearthstone's options button and battery indicator sit at the top of the right curtain. */
    private const val OPTIONS_BUTTON = 0.1f

    /** The full turn-button OCR region, including a margin for the frame around its text. */
    fun turnButton(screenWidth: Int, screenHeight: Int): ScreenBox {
        val aspect = screenWidth.toFloat() / screenHeight
        fun x(boardX: Float) = ((0.5f + (boardX - 0.5f) * ScreenRegions.REFERENCE_ASPECT / aspect) * screenWidth)
            .toInt().coerceIn(0, screenWidth)
        return ScreenBox(x(0.71f), (screenHeight * 0.40f).toInt(), x(0.91f), (screenHeight * 0.60f).toInt())
    }

    /** Tablets have no empty side curtain. Use a wider, scrollable panel above the turn button. */
    fun deckPanel(screenWidth: Int, screenHeight: Int, side: OverlaySide, minWidth: Int,
                  maxWidth: Int, tabletWidth: Int, gap: Int, cornerRadius: Int = 0,
                  cutouts: List<ScreenBox> = emptyList()): ScreenBox {
        val original = sidePanel(screenWidth, screenHeight, side, minWidth, maxWidth, gap, cornerRadius, cutouts)
        val curtain = (screenWidth - BOARD_ASPECT * screenHeight) / 2
        if (curtain >= minWidth + 2 * gap || screenWidth <= screenHeight) return original
        val width = tabletWidth.coerceIn(original.width, (screenWidth - 2 * gap).coerceAtLeast(original.width))
        val left = if (side == OverlaySide.RIGHT) original.right - width else original.left
        return keepTurnButtonClear(original.copy(left = left, right = left + width), screenWidth, screenHeight, gap)
    }

    /** Applied on locking as well as startup, so a saved old layout cannot hide turn changes. */
    fun keepTurnButtonClear(box: ScreenBox, screenWidth: Int, screenHeight: Int, gap: Int): ScreenBox {
        if (screenWidth <= screenHeight) return box
        val button = turnButton(screenWidth, screenHeight)
        if (!box.intersects(button)) return box
        // Keep the existing top inset (camera/rounded corner) when there is usable room above the button.
        val top = if (button.top - gap - box.top >= screenHeight * 0.15f) box.top else gap
        val height = min(box.height, (button.top - gap - top).coerceAtLeast(1))
        return box.copy(top = top, bottom = top + height)
    }

    fun sidePanel(
        screenWidth: Int,
        screenHeight: Int,
        side: OverlaySide,
        minWidth: Int,
        maxWidth: Int,
        gap: Int,
        cornerRadius: Int = 0,
        cutouts: List<ScreenBox> = emptyList(),
    ): ScreenBox {
        val curtain = ((screenWidth - BOARD_ASPECT * screenHeight) / 2).toInt()
        var left = if (side == OverlaySide.LEFT) gap else screenWidth - curtain + gap
        var right = if (side == OverlaySide.LEFT) curtain - gap else screenWidth - gap
        var top = max(gap, cornerRadius)
        var bottom = screenHeight - max(gap, cornerRadius)
        if (side == OverlaySide.RIGHT) top = max(top, (screenHeight * OPTIONS_BUTTON).toInt())
        for (cutout in cutouts) {
            if (cutout.right <= left || cutout.left >= right) continue
            // A camera near a corner only costs height; one in the middle of the edge pushes the panel inwards
            when {
                cutout.bottom <= screenHeight * 0.35f -> top = max(top, cutout.bottom + gap)
                cutout.top >= screenHeight * 0.65f -> bottom = min(bottom, cutout.top - gap)
                side == OverlaySide.LEFT -> left = max(left, cutout.right + gap)
                else -> right = min(right, cutout.left - gap)
            }
        }
        val width = (right - left).coerceIn(minWidth, maxWidth)
        return if (side == OverlaySide.LEFT) {
            ScreenBox(left, top, left + width, bottom)
        } else {
            ScreenBox(right - width, top, right, bottom)
        }
    }

    fun nearestSide(centerX: Int, screenWidth: Int): OverlaySide =
        if (centerX < screenWidth / 2) OverlaySide.LEFT else OverlaySide.RIGHT
}
