package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.BannerPityStateEntity
import com.sirezhakrutoi.fyp.data.local.WishRecordEntity

enum class FiveStarOutcome(val code: String) {
    WIN_50_50("win5050"),
    CAPTURING_RADIANCE("radiance"),
    LOSE_50_50("lose5050"),
    GUARANTEED_100("guaranteed"),
    FATE_POINT_WIN("fate_win"),
    FATE_POINT_LOSE("fate_lose"),
    STANDARD_OR_NOVICE("standard"),
}

data class AvailableFiveStarChoices(
    val allowed: List<FiveStarOutcome>,
    val isRadianceLocked: Boolean,
    val isGuaranteedLocked: Boolean,
    val canToggleStatusManually: Boolean,
)

/**
 * Exact Genshin Impact 5.0+ Capturing Radiance ("Пленительное сияние") state machine
 * and impossible-outcome UI/domain guards across all 5 banners:
 *
 * - Character Event Banner ("301"):
 *     * Hard pity 90, soft pity 74.
 *     * Hidden radianceCounter in 0..3, base value since patch 5.0 (2024-08-28) is 1.
 *     * Changes ONLY on a 50/50 outcome (regular 100% guarantee does NOT change radianceCounter):
 *         - Lose 50/50  -> radianceCounter = min(3, c + 1), guaranteed = true
 *         - Regular Win -> radianceCounter = max(0, c - 1), guaranteed = false (e.g. 2 -> 1)
 *         - Radiance    -> radianceCounter = 1, guaranteed = false
 *     * Impossible-outcome guards:
 *         - If guaranteed == true: ONLY GUARANTEED_100 is allowed (cannot lose 50/50 twice in a row!).
 *         - If !guaranteed && radianceCounter in 0..2: WIN_50_50, CAPTURING_RADIANCE, LOSE_50_50 all selectable.
 *         - If !guaranteed && radianceCounter == 3: ONLY CAPTURING_RADIANCE is allowed (100% guaranteed Radiance;
 *           manual 50/50 <-> Guarantee status toggle CANNOT cancel this Radiance guarantee).
 *
 * - Weapon ("302", hard pity 80) & Chronicled ("500", hard pity 90):
 *     * Uses Fate Point (0/1 <-> 1/1), NOT carry-over 50/50 or Capturing Radiance.
 *     * When fatePoints == 1: FATE_POINT_LOSE is locked out; ONLY FATE_POINT_WIN is allowed (resets fatePoints -> 0).
 *
 * - Standard ("200", hard pity 90) & Novice ("100", cap 20):
 *     * No 50/50, no Capturing Radiance, no Fate Points.
 */
object CapturingRadianceEngine {

    const val PATCH_5_0_CUTOFF_TIME = "2024-08-28 00:00:00"
    const val BANNER_EVENT = "301"
    const val BANNER_WEAPON = "302"
    const val BANNER_STANDARD = "200"
    const val BANNER_CHRONICLED = "500"
    const val BANNER_NOVICE = "100"

    fun hardPityFor(bannerType: String): Int = when (bannerType) {
        BANNER_WEAPON -> 80
        BANNER_NOVICE -> 20
        else -> 90
    }

    fun softPityFor(bannerType: String): Int = when (bannerType) {
        BANNER_WEAPON -> 63
        BANNER_NOVICE -> 20
        else -> 74
    }

    fun defaultState(bannerType: String): BannerPityStateEntity = BannerPityStateEntity(
        bannerType = bannerType,
        pity5 = 0,
        pity4 = 0,
        guaranteed = false,
        radianceCounter = if (bannerType == BANNER_EVENT) 1 else 0,
        fatePoints = 0,
        totalPulls = 0,
    )

    fun availableOutcomes(state: BannerPityStateEntity): AvailableFiveStarChoices {
        return when (state.bannerType) {
            BANNER_EVENT -> {
                val rc = state.radianceCounter.coerceIn(0, 3)
                when {
                    state.guaranteed -> AvailableFiveStarChoices(
                        allowed = listOf(FiveStarOutcome.GUARANTEED_100),
                        isRadianceLocked = false,
                        isGuaranteedLocked = true,
                        canToggleStatusManually = true,
                    )
                    rc >= 3 -> AvailableFiveStarChoices(
                        allowed = listOf(FiveStarOutcome.CAPTURING_RADIANCE),
                        isRadianceLocked = true,
                        isGuaranteedLocked = false,
                        canToggleStatusManually = false, // Cannot cancel guaranteed Capturing Radiance!
                    )
                    else -> AvailableFiveStarChoices(
                        allowed = listOf(
                            FiveStarOutcome.WIN_50_50,
                            FiveStarOutcome.CAPTURING_RADIANCE,
                            FiveStarOutcome.LOSE_50_50,
                        ),
                        isRadianceLocked = false,
                        isGuaranteedLocked = false,
                        canToggleStatusManually = true,
                    )
                }
            }
            BANNER_WEAPON, BANNER_CHRONICLED -> {
                if (state.fatePoints >= 1) {
                    AvailableFiveStarChoices(
                        allowed = listOf(FiveStarOutcome.FATE_POINT_WIN),
                        isRadianceLocked = false,
                        isGuaranteedLocked = true,
                        canToggleStatusManually = true,
                    )
                } else {
                    AvailableFiveStarChoices(
                        allowed = listOf(FiveStarOutcome.FATE_POINT_WIN, FiveStarOutcome.FATE_POINT_LOSE),
                        isRadianceLocked = false,
                        isGuaranteedLocked = false,
                        canToggleStatusManually = true,
                    )
                }
            }
            else -> AvailableFiveStarChoices(
                allowed = listOf(FiveStarOutcome.STANDARD_OR_NOVICE),
                isRadianceLocked = false,
                isGuaranteedLocked = false,
                canToggleStatusManually = false,
            )
        }
    }

    /**
     * Applies a 5★ drop outcome and resets pity5 to 0.
     * Throws IllegalArgumentException if an impossible outcome is attempted (enforcing domain-level guard).
     */
    fun applyFiveStarOutcome(
        state: BannerPityStateEntity,
        outcome: FiveStarOutcome,
    ): BannerPityStateEntity {
        val choices = availableOutcomes(state)
        require(outcome in choices.allowed) {
            "Outcome $outcome is not allowed for banner ${state.bannerType} in state guaranteed=${state.guaranteed}, radiance=${state.radianceCounter}, fatePoints=${state.fatePoints}"
        }

        val nextTotal = state.totalPulls + 1
        return when (state.bannerType) {
            BANNER_EVENT -> {
                val rc = state.radianceCounter.coerceIn(0, 3)
                when (outcome) {
                    FiveStarOutcome.GUARANTEED_100 -> state.copy(
                        pity5 = 0,
                        pity4 = (state.pity4 + 1).coerceAtMost(10),
                        guaranteed = false,
                        radianceCounter = rc, // 100% guarantee does NOT change radiance counter!
                        totalPulls = nextTotal,
                    )
                    FiveStarOutcome.LOSE_50_50 -> state.copy(
                        pity5 = 0,
                        pity4 = (state.pity4 + 1).coerceAtMost(10),
                        guaranteed = true,
                        radianceCounter = (rc + 1).coerceAtMost(3),
                        totalPulls = nextTotal,
                    )
                    FiveStarOutcome.WIN_50_50 -> state.copy(
                        pity5 = 0,
                        pity4 = (state.pity4 + 1).coerceAtMost(10),
                        guaranteed = false,
                        radianceCounter = (rc - 1).coerceAtLeast(0),
                        totalPulls = nextTotal,
                    )
                    FiveStarOutcome.CAPTURING_RADIANCE -> state.copy(
                        pity5 = 0,
                        pity4 = (state.pity4 + 1).coerceAtMost(10),
                        guaranteed = false,
                        radianceCounter = 1, // Strict reset to 1!
                        totalPulls = nextTotal,
                    )
                    else -> state
                }
            }
            BANNER_WEAPON, BANNER_CHRONICLED -> {
                val nextFate = when (outcome) {
                    FiveStarOutcome.FATE_POINT_WIN -> 0
                    FiveStarOutcome.FATE_POINT_LOSE -> 1
                    else -> state.fatePoints
                }
                state.copy(
                    pity5 = 0,
                    pity4 = (state.pity4 + 1).coerceAtMost(10),
                    fatePoints = nextFate,
                    radianceCounter = 0, // Radiance NEVER applies to Weapon or Chronicled
                    totalPulls = nextTotal,
                )
            }
            else -> state.copy(
                pity5 = 0,
                pity4 = (state.pity4 + 1).coerceAtMost(10),
                radianceCounter = 0,
                totalPulls = nextTotal,
            )
        }
    }

    /** Safely toggles manual banner status; respects Radiance==3 lock on Event banner. */
    fun toggleStatus(state: BannerPityStateEntity): BannerPityStateEntity {
        val choices = availableOutcomes(state)
        if (!choices.canToggleStatusManually) return state
        return when (state.bannerType) {
            BANNER_EVENT -> state.copy(guaranteed = !state.guaranteed)
            BANNER_WEAPON, BANNER_CHRONICLED -> state.copy(fatePoints = if (state.fatePoints == 0) 1 else 0)
            else -> state
        }
    }

    /** Manual adjustment of Capturing Radiance counter (0..3) — only effective on Event Character banner. */
    fun setManualRadianceCounter(state: BannerPityStateEntity, newCounter: Int): BannerPityStateEntity {
        if (state.bannerType != BANNER_EVENT) return state.copy(radianceCounter = 0)
        return state.copy(radianceCounter = newCounter.coerceIn(0, 3))
    }

    /** Adds manual non-5★ pulls (+1 or +10) clamping pity cleanly to banner hard cap. */
    fun addManualPulls(state: BannerPityStateEntity, count: Int): BannerPityStateEntity {
        val cap = hardPityFor(state.bannerType)
        val newPity5 = (state.pity5 + count).coerceIn(0, cap)
        val newPity4 = if (count >= 10) 0 else (state.pity4 + count) % 10
        return state.copy(
            pity5 = newPity5,
            pity4 = newPity4,
            totalPulls = state.totalPulls + count,
        )
    }

    /**
     * Chronologically recalculates pity5, pity4, guaranteed, fatePoints, and Capturing Radiance counter
     * from imported wish history for a given banner.
     *
     * For Character Event banner ("301"):
     *   - Starts radianceCounter = 1 for all 5★ events from patch 5.0 (2024-08-28 00:00:00) onward.
     *   - Standard 5★ names (RU + EN) are detected automatically to identify 50/50 losses when outcome isn't pre-tagged.
     */
    fun recalculateFromHistory(
        bannerType: String,
        chronologicalRecords: List<WishRecordEntity>,
        standard5StarNamesLower: Set<String>,
    ): Pair<BannerPityStateEntity, List<WishRecordEntity>> {
        var pity5 = 0
        var pity4 = 0
        var guaranteed = false
        var radiance = if (bannerType == BANNER_EVENT) 1 else 0
        var fatePoints = 0
        val annotated = ArrayList<WishRecordEntity>(chronologicalRecords.size)

        for (rec in chronologicalRecords) {
            pity5 += 1
            pity4 += 1
            var outcomeTag = rec.outcome
            val recordPity = pity5

            if (rec.rarity == 4) {
                pity4 = 0
            } else if (rec.rarity == 5) {
                pity5 = 0
                if (bannerType == BANNER_EVENT) {
                    val isPost50 = rec.time >= PATCH_5_0_CUTOFF_TIME
                    val isStdLoss = rec.itemName.trim().lowercase() in standard5StarNamesLower
                    if (guaranteed) {
                        outcomeTag = FiveStarOutcome.GUARANTEED_100.code
                        guaranteed = false
                        // 100% guarantee does NOT change radiance counter!
                    } else if (isStdLoss && !(isPost50 && radiance >= 3)) {
                        outcomeTag = FiveStarOutcome.LOSE_50_50.code
                        guaranteed = true
                        if (isPost50) radiance = (radiance + 1).coerceAtMost(3)
                    } else {
                        // Featured 5★ on 50/50: either Capturing Radiance (guaranteed at 3 or explicitly tagged) or regular Win
                        val isRadiance = outcomeTag == FiveStarOutcome.CAPTURING_RADIANCE.code || (isPost50 && radiance >= 3)
                        if (isRadiance) {
                            outcomeTag = FiveStarOutcome.CAPTURING_RADIANCE.code
                            if (isPost50) radiance = 1
                        } else {
                            outcomeTag = FiveStarOutcome.WIN_50_50.code
                            if (isPost50) radiance = (radiance - 1).coerceAtLeast(0)
                        }
                        guaranteed = false
                    }
                } else if (bannerType == BANNER_WEAPON || bannerType == BANNER_CHRONICLED) {
                    if (outcomeTag == FiveStarOutcome.FATE_POINT_LOSE.code) {
                        fatePoints = (fatePoints + 1).coerceAtMost(1)
                    } else if (outcomeTag == FiveStarOutcome.FATE_POINT_WIN.code) {
                        fatePoints = 0
                    }
                }
            }

            annotated.add(rec.copy(pity = recordPity, outcome = outcomeTag))
        }

        val finalState = BannerPityStateEntity(
            bannerType = bannerType,
            pity5 = pity5,
            pity4 = pity4,
            guaranteed = guaranteed,
            radianceCounter = if (bannerType == BANNER_EVENT) radiance.coerceIn(0, 3) else 0,
            fatePoints = fatePoints,
            totalPulls = chronologicalRecords.size,
        )
        return finalState to annotated
    }
}
