package com.stroexd.hsdecktracker.core.tracker

/**
 * Offline analysis for user-entered direct damage. Each play is legal at its entered cost and
 * may deal additional damage if a card has already been played this turn.
 */
object TrainingDamage {
    const val MAX_PLAYS = 10

    data class Play(val cost: Int, val damage: Int, val comboBonus: Int = 0)
    data class Result(val order: List<Int>, val manaSpent: Int, val damage: Int, val lethal: Boolean)

    fun analyze(
        mana: Int,
        enemyHealthAndArmor: Int,
        availableAttackDamage: Int,
        plays: List<Play>,
        comboAlreadyActive: Boolean,
    ): Result? {
        if (mana !in 0..100 || enemyHealthAndArmor !in 1..1000 || availableAttackDamage !in 0..1000 ||
            plays.size > MAX_PLAYS || plays.any { it.cost !in 0..100 || it.damage !in 0..1000 || it.comboBonus !in 0..1000 }
        ) return null

        val count = 1 shl plays.size
        val costs = IntArray(count)
        val damage = IntArray(count) { -1 }
        val lastPlays = IntArray(count)
        damage[0] = availableAttackDamage
        var best = 0
        for (used in 0 until count) {
            if (damage[used] < 0) continue
            val lethal = damage[used] >= enemyHealthAndArmor
            val bestLethal = damage[best] >= enemyHealthAndArmor
            if (lethal && (!bestLethal || costs[used] < costs[best] ||
                    costs[used] == costs[best] && used.countOneBits() < best.countOneBits())
            ) {
                best = used
            } else if (!bestLethal && !lethal && damage[used] > damage[best]) {
                best = used
            }
            if (lethal) continue
            plays.forEachIndexed { index, play ->
                val bit = 1 shl index
                if (used and bit != 0 || costs[used] + play.cost > mana) return@forEachIndexed
                val next = used or bit
                val bonus = if (comboAlreadyActive || used != 0) play.comboBonus else 0
                val total = damage[used] + play.damage + bonus
                if (total > damage[next]) {
                    damage[next] = total
                    costs[next] = costs[used] + play.cost
                    lastPlays[next] = index
                }
            }
        }
        val order = buildList {
            var used = best
            while (used != 0) {
                val last = lastPlays[used]
                add(last)
                used = used xor (1 shl last)
            }
        }.asReversed()
        return Result(order, costs[best], damage[best], damage[best] >= enemyHealthAndArmor)
    }
}
