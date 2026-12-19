package com.rus07.app.data

import kotlinx.serialization.Serializable

/**
 * Per-phrase spaced repetition state (Leitner-inspired expanding intervals).
 * Boxes 1..5 correspond to intervals of 1, 3, 7, 14, and 30 days.
 */
@Serializable
data class SrsCardState(
    val box: Int = 0,
    val dueEpochDay: Long = 0L,
    val reviews: Int = 0,
    val lapses: Int = 0
)

/**
 * Pure spaced-repetition scheduler (unit-testable without Android dependencies).
 */
object SrsEngine {
    private val boxIntervalDays = intArrayOf(0, 1, 3, 7, 14, 30)

    fun intervalDaysForBox(box: Int): Int {
        val clamped = box.coerceIn(0, boxIntervalDays.lastIndex)
        return boxIntervalDays[clamped]
    }

    fun review(
        current: SrsCardState?,
        remembered: Boolean,
        todayEpochDay: Long
    ): SrsCardState {
        val prev = current ?: SrsCardState()
        return if (remembered) {
            val nextBox = (prev.box + 1).coerceAtMost(boxIntervalDays.lastIndex)
            SrsCardState(
                box = nextBox,
                dueEpochDay = todayEpochDay + intervalDaysForBox(nextBox),
                reviews = prev.reviews + 1,
                lapses = prev.lapses
            )
        } else {
            SrsCardState(
                box = 0,
                dueEpochDay = todayEpochDay,
                reviews = prev.reviews + 1,
                lapses = prev.lapses + 1
            )
        }
    }

    fun enqueue(
        current: SrsCardState?,
        todayEpochDay: Long
    ): SrsCardState = current ?: SrsCardState(
        box = 0,
        dueEpochDay = todayEpochDay,
        reviews = 0,
        lapses = 0
    )

    fun isDue(state: SrsCardState, todayEpochDay: Long): Boolean =
        state.dueEpochDay <= todayEpochDay

    /**
     * Returns targets currently due for review, prioritized by most overdue / lowest box first.
     */
    fun dueTargets(
        cards: Map<String, SrsCardState>,
        todayEpochDay: Long
    ): List<String> {
        return cards.entries
            .filter { isDue(it.value, todayEpochDay) }
            .sortedWith(
                compareBy<Map.Entry<String, SrsCardState>> { it.value.box }
                    .thenBy { it.value.dueEpochDay }
                    .thenByDescending { it.value.lapses }
            )
            .map { it.key }
    }
}
