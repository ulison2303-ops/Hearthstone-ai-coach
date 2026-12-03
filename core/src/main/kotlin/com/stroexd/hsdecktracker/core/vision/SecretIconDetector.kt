package com.stroexd.hsdecktracker.core.vision

import kotlin.math.abs
import kotlin.math.sqrt

/** Calibration uses labeled positive and negative captures for each supported board layout.
 * No calibration means unknown, not zero. Samples must come from the same normalized ROI.
 */
object SecretIconDetector {
    data class Template(val count: Int, val pixels: IntArray)
    data class Calibration(val templates: List<Template>, val maxDistance: Double, val minMargin: Double)

    fun detect(pixels: IntArray, calibration: Calibration?): Int? {
        val c = calibration ?: return null
        if (pixels.isEmpty() || c.maxDistance !in 0.0..1.0 || c.minMargin !in 0.0..1.0) return null
        val valid = c.templates.filter { it.count in 0..5 && it.pixels.size == pixels.size }
        if (valid.none { it.count == 0 } || valid.none { it.count > 0 }) return null
        fun distance(other: IntArray): Double {
            var sum = 0.0
            for (i in pixels.indices) {
                val a = pixels[i]
                val b = other[i]
                for (shift in listOf(0,8,16)) {
                    val delta = ((a shr shift) and 255) - ((b shr shift) and 255)
                    sum += delta.toDouble() * delta
                }
            }
            return sqrt(sum / (pixels.size.toDouble() * 3 * 255 * 255))
        }
        val scores = valid.groupBy { it.count }.map { (count, templates) ->
            count to templates.minOf { distance(it.pixels) }
        }.sortedBy { it.second }
        val best = scores[0]
        if (best.second > c.maxDistance || scores[1].second - best.second < c.minMargin) return null
        return best.first
    }
}

/** Two consecutive fresh readings must agree before positive evidence is published.
 * Unknown/zero hides immediately, so stale panels cannot survive a missing icon.
 */
class SecretPresenceFilter {
    private var previous: Int? = null
    fun update(fresh: Int?): Int? {
        val valid = fresh?.takeIf { it in 0..5 }
        val result = when {
            valid == null -> null
            valid == 0 -> 0
            valid == previous -> valid
            else -> null
        }
        previous = valid
        return result
    }
    fun reset() { previous = null }
}
