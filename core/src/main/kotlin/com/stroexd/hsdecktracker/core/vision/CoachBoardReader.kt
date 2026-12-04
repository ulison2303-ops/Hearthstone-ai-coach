package com.stroexd.hsdecktracker.core.vision

/** Experimental OCR telemetry for landscape game boards. Unknown or ambiguous readings stay null.
 * Coordinates are calibrated against the initial tablet screenshot, not universal game geometry.
 */
data class ManaReading(val available: Int, val maximum: Int)
data class CoachBoardReading(
    val timestamp: Long,
    val ownMana: ManaReading?,
    val enemyMana: ManaReading?,
    val ownHealth: Int?,
    val enemyHealth: Int?,
    val friendlyDeckCount: Int? = null,
    val enemyDeckCount: Int? = null,
)

object CoachBoardReader {
    private val manaPattern = Regex("""^(\d{1,2})\s*/\s*(\d{1,2})$""")
    private val numberPattern = Regex("""^\d{1,3}$""")

    fun read(frame: OcrFrame): CoachBoardReading {
        fun region(x1: Float, y1: Float, x2: Float, y2: Float) =
            frame.lines.filter { it.centerX in x1..x2 && it.centerY in y1..y2 }
        fun mana(lines: List<OcrLine>): ManaReading? = lines.mapNotNull {
            val m = manaPattern.matchEntire(it.text.trim()) ?: return@mapNotNull null
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            if (b in 1..30 && a in 0..b) ManaReading(a, b) else null
        }.distinct().singleOrNull()
        fun health(lines: List<OcrLine>): Int? = lines.mapNotNull {
            val s = it.text.trim()
            if (numberPattern.matches(s)) s.toInt().takeIf { n -> n in 1..999 } else null
        }.distinct().singleOrNull()
        // A tooltip can reveal the actual count despite extra draws, shuffles or a nonstandard deck size.
        fun deckCount(label: String): Int? {
            val pattern = Regex("""$label\s*[:—-]?\s*(?:остал(?:ось|ась|ись)\s+)?(\d{1,2})\s*(?:карт(?:а|ы)?[.!]?)?$""", RegexOption.IGNORE_CASE)
            val candidates = frame.lines.flatMap { first ->
                val following = frame.lines.filter { it !== first && it.top - first.bottom in -0.003f..0.03f &&
                    kotlin.math.abs(it.left - first.left) < 0.025f }
                listOf(first.text) + following.map { first.text + " " + it.text }
            }
            return candidates.mapNotNull { pattern.matchEntire(it.trim())?.groupValues?.get(1)?.toIntOrNull() }
                .distinct().singleOrNull()
        }
        // Relative coordinates on the initial 1536 x 960 landscape sample.
        return CoachBoardReading(
            frame.timestamp,
            mana(region(.60f, .86f, .75f, .97f)),
            mana(region(.59f, .025f, .72f, .11f)),
            health(region(.51f, .79f, .57f, .86f)),
            health(region(.51f, .21f, .57f, .28f)),
            deckCount("(?:в вашей колоде|в колоде игрока)"),
            deckCount("(?:во? вражеской колоде|в колоде (?:вашего )?(?:противника|соперника))"),
        )
    }
}
