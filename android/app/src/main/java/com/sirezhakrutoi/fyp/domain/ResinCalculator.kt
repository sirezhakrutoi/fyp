package com.sirezhakrutoi.fyp.domain

data class ResinSnapshot(
    val current: Int,
    val max: Int = 200,
    val secondsToNextPoint: Long,
    val minutesTo160: Long,
    val minutesTo200: Long,
)

/**
 * Pure resin regeneration calculator:
 *  - Cap: 200 Original Resin
 *  - Rate: 1 resin every 8 minutes (480,000 ms)
 */
object ResinCalculator {
    const val MAX_RESIN = 200
    const val MILLIS_PER_RESIN = 8L * 60L * 1000L

    fun compute(savedAmount: Int, savedAtMs: Long, nowMs: Long): ResinSnapshot {
        val clampedBase = savedAmount.coerceIn(0, MAX_RESIN)
        if (clampedBase >= MAX_RESIN || savedAtMs <= 0L || nowMs <= savedAtMs) {
            return ResinSnapshot(
                current = clampedBase,
                secondsToNextPoint = 0L,
                minutesTo160 = ((160 - clampedBase).coerceAtLeast(0)) * 8L,
                minutesTo200 = ((MAX_RESIN - clampedBase).coerceAtLeast(0)) * 8L,
            )
        }
        val elapsedMs = nowMs - savedAtMs
        val gained = (elapsedMs / MILLIS_PER_RESIN).toInt()
        val current = (clampedBase + gained).coerceAtMost(MAX_RESIN)
        if (current >= MAX_RESIN) {
            return ResinSnapshot(
                current = MAX_RESIN,
                secondsToNextPoint = 0L,
                minutesTo160 = 0L,
                minutesTo200 = 0L,
            )
        }
        val remMsForNext = MILLIS_PER_RESIN - (elapsedMs % MILLIS_PER_RESIN)
        val totalRemainingTo200Ms = ((MAX_RESIN - current - 1).coerceAtLeast(0) * MILLIS_PER_RESIN) + remMsForNext
        val totalRemainingTo160Ms = if (current >= 160) 0L else ((160 - current - 1).coerceAtLeast(0) * MILLIS_PER_RESIN) + remMsForNext

        return ResinSnapshot(
            current = current,
            secondsToNextPoint = remMsForNext / 1000L,
            minutesTo160 = (totalRemainingTo160Ms + 59_999L) / 60_000L,
            minutesTo200 = (totalRemainingTo200Ms + 59_999L) / 60_000L,
        )
    }

    fun applyDelta(savedAmount: Int, savedAtMs: Long, delta: Int, nowMs: Long): Pair<Int, Long> {
        val snap = compute(savedAmount, savedAtMs, nowMs)
        val updated = (snap.current + delta).coerceIn(0, MAX_RESIN)
        return updated to nowMs
    }

    fun formatCapEta(minutes: Long, lang: String): String {
        if (minutes <= 0L) return if (lang == "ru") "Кап 200 достигнут" else "Cap 200 reached"
        val h = minutes / 60
        val m = minutes % 60
        return if (lang == "ru") {
            if (h > 0) "Кап 200 через ${h}ч ${m}м" else "Кап 200 через ${m}м"
        } else {
            if (h > 0) "Cap 200 in ${h}h ${m}m" else "Cap 200 in ${m}m"
        }
    }
}
