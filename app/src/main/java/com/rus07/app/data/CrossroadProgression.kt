package com.rus07.app.data

import com.rus07.app.data.model.CefrLevel

/**
 * Pure sequential gating engine for Rus07 Crossroads (Pit Stops).
 *
 * Rules:
 * - A1 is always unlocked.
 * - Unlocking any higher CEFR level requires passing every preceding Crossroad in sequence.
 * - Advanced learners do not need to grind all lower lessons: the next unpassed Crossroad
 *   is always immediately attemptable so they can prove the essentials and advance quickly,
 *   while still being forced to verify every foundational Crossroad before reaching B2/C1.
 */
object CrossroadProgression {
    const val A1_TO_A2 = "crossroad-a1-a2"
    const val A2_TO_B1 = "crossroad-a2-b1"
    const val B1_TO_B2 = "crossroad-b1-b2"
    const val B2_TO_C1 = "crossroad-b2-c1"
    const val C1_MASTERY = "crossroad-c1-mastery"

    val ORDERED_IDS: List<String> = listOf(
        A1_TO_A2,
        A2_TO_B1,
        B1_TO_B2,
        B2_TO_C1,
        C1_MASTERY
    )

    fun requiredCrossroadsForLevel(level: CefrLevel): List<String> = when (level) {
        CefrLevel.A1 -> emptyList()
        CefrLevel.A2 -> listOf(A1_TO_A2)
        CefrLevel.B1 -> listOf(A1_TO_A2, A2_TO_B1)
        CefrLevel.B2 -> listOf(A1_TO_A2, A2_TO_B1, B1_TO_B2)
        CefrLevel.C1 -> listOf(A1_TO_A2, A2_TO_B1, B1_TO_B2, B2_TO_C1)
    }

    fun crossroadAfterLevel(level: CefrLevel): String = when (level) {
        CefrLevel.A1 -> A1_TO_A2
        CefrLevel.A2 -> A2_TO_B1
        CefrLevel.B1 -> B1_TO_B2
        CefrLevel.B2 -> B2_TO_C1
        CefrLevel.C1 -> C1_MASTERY
    }

    fun isLevelUnlocked(level: CefrLevel, passedCrossroads: Map<String, Int>): Boolean =
        requiredCrossroadsForLevel(level).all { it in passedCrossroads }

    fun highestUnlockedLevel(passedCrossroads: Map<String, Int>): CefrLevel =
        CefrLevel.entries.lastOrNull { isLevelUnlocked(it, passedCrossroads) } ?: CefrLevel.A1

    fun isCrossroadAttemptable(crossroadId: String, passedCrossroads: Map<String, Int>): Boolean {
        val index = ORDERED_IDS.indexOf(crossroadId)
        if (index < 0) return false
        if (index == 0) return true
        return ORDERED_IDS.take(index).all { it in passedCrossroads }
    }

    fun nextRequiredCrossroadId(passedCrossroads: Map<String, Int>): String? =
        ORDERED_IDS.firstOrNull { it !in passedCrossroads }

    fun missingCrossroadsForLevel(level: CefrLevel, passedCrossroads: Map<String, Int>): List<String> =
        requiredCrossroadsForLevel(level).filter { it !in passedCrossroads }

    fun nextCrossroadAfter(crossroadId: String): String? {
        val idx = ORDERED_IDS.indexOf(crossroadId)
        return if (idx in 0 until ORDERED_IDS.lastIndex) ORDERED_IDS[idx + 1] else null
    }

    fun shortLabel(crossroadId: String): String = when (crossroadId) {
        A1_TO_A2 -> "A1 → A2"
        A2_TO_B1 -> "A2 → B1"
        B1_TO_B2 -> "B1 → B2"
        B2_TO_C1 -> "B2 → C1"
        C1_MASTERY -> "C1 Summit"
        else -> crossroadId
    }
}
