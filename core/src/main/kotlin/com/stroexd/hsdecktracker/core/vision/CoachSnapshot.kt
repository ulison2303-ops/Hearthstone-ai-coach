package com.stroexd.hsdecktracker.core.vision

/** Internal evidence only. No hidden game state, no assumed card costs, and no screen uploads. */
data class CoachSnapshot(
    val capturedAt: Long,
    val ownTurn: Boolean?,
    val board: CoachBoardReading?,
    val estimatedHand: List<List<Int>>,
    val activeEnemySecrets: Int? = null,
) {
    // Full board recognition is not implemented. A partial snapshot must never authorize a tactical recommendation.
    val readyForTacticalAdvice: Boolean get() = false
    fun isFresh(now: Long, maxAgeMillis: Long = 2500L): Boolean =
        now >= capturedAt && now - capturedAt <= maxAgeMillis
}
