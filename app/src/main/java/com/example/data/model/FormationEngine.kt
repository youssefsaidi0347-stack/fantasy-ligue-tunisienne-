package com.example.data.model

/**
 * Pure tactical formation reconciliation & pitch layout engine.
 *
 * Guarantees:
 * - Every formation selects exact starter quotas per position (total 11 starters).
 * - All remaining squad players stay on the bench (4 substitutes for a 15-player squad).
 * - Zero players are ever duplicated or dropped when switching formations.
 * - Existing starters, captain, and vice-captain are preserved whenever still eligible.
 */
object FormationEngine {
    const val REQUIRED_SQUAD_SIZE = 15
    const val REQUIRED_STARTERS_SIZE = 11
    const val REQUIRED_BENCH_SIZE = 4

    data class LineupResult<T>(
        val starters: List<T>,
        val bench: List<T>,
        val captainId: String,
        val viceCaptainId: String,
    )

    fun <T> matchesFormation(
        formation: Formation,
        starters: List<T>,
        getPosition: (T) -> Position,
    ): Boolean {
        if (starters.size != REQUIRED_STARTERS_SIZE) return false
        return Position.entries.all { pos ->
            starters.count { getPosition(it) == pos } == formation.requiredCount(pos)
        }
    }

    fun <T> reconcile(
        formation: Formation,
        items: List<T>,
        getId: (T) -> String,
        getPosition: (T) -> Position,
        getIsStarter: (T) -> Boolean,
        getFantasyPoints: (T) -> Int?,
        getPriceTnd: (T) -> Long?,
        getName: (T) -> String,
        captainId: String,
        viceCaptainId: String,
    ): LineupResult<T> {
        val uniqueItems = items.distinctBy(getId)

        val comparator = compareByDescending<T> { getIsStarter(it) }
            .thenByDescending { getFantasyPoints(it) ?: -1 }
            .thenByDescending { getPriceTnd(it) ?: -1L }
            .thenBy { getName(it).lowercase(java.util.Locale.ROOT) }

        val starters = mutableListOf<T>()
        val bench = mutableListOf<T>()

        val positionOrder = listOf(Position.GK, Position.DEF, Position.MID, Position.FWD)
        for (pos in positionOrder) {
            val pool = uniqueItems
                .filter { getPosition(it) == pos }
                .sortedWith(comparator)
            val needed = formation.requiredCount(pos)
            starters.addAll(pool.take(needed))
            bench.addAll(pool.drop(needed))
        }

        // Guarantee exactly min(11, uniqueItems.size) starters (e.g. if a legacy squad has fewer than 3 FWDs)
        val targetStarters = minOf(REQUIRED_STARTERS_SIZE, uniqueItems.size)
        if (starters.size < targetStarters) {
            val fallbackCandidates = bench.sortedWith(
                compareBy<T> { if (getPosition(it) == Position.GK) 1 else 0 }
                    .thenByDescending { getIsStarter(it) }
                    .thenBy { posFillPriority(getPosition(it)) }
                    .thenByDescending { getFantasyPoints(it) ?: -1 }
                    .thenByDescending { getPriceTnd(it) ?: -1L }
                    .thenBy { getName(it).lowercase(java.util.Locale.ROOT) }
            )
            val toPromote = fallbackCandidates.take(targetStarters - starters.size)
            val promoteIds = toPromote.map(getId).toSet()
            starters.addAll(toPromote)
            bench.removeAll { getId(it) in promoteIds }
        }

        val starterIds = starters.map(getId).toSet()
        val orderedFallback = starters.sortedWith(
            compareByDescending<T> { getFantasyPoints(it) ?: -1 }
                .thenByDescending { getPriceTnd(it) ?: -1L }
                .thenBy { getName(it).lowercase(java.util.Locale.ROOT) }
        )

        val newCaptainId = when {
            captainId in starterIds -> captainId
            viceCaptainId in starterIds -> viceCaptainId
            else -> orderedFallback.firstOrNull()?.let(getId) ?: captainId
        }

        val newViceCaptainId = when {
            viceCaptainId in starterIds && viceCaptainId != newCaptainId -> viceCaptainId
            captainId in starterIds && captainId != newCaptainId -> captainId
            else -> orderedFallback.firstOrNull { getId(it) != newCaptainId }?.let(getId)
                ?: newCaptainId
        }

        return LineupResult(
            starters = starters,
            bench = bench,
            captainId = newCaptainId,
            viceCaptainId = newViceCaptainId,
        )
    }

    private fun posFillPriority(pos: Position): Int = when (pos) {
        Position.FWD -> 0
        Position.MID -> 1
        Position.DEF -> 2
        Position.GK -> 3
    }

    /**
     * Builds tactical pitch rows from top (FWD) to bottom (GK).
     * Never silently drops any starter from the rendered rows.
     * For 4-2-3-1, splits midfielders into 3 attacking mids (MO) and remaining defensive mids (MD).
     */
    fun <T> buildPitchRows(
        formation: Formation,
        starters: List<T>,
        getPosition: (T) -> Position,
        getSlotOrder: (T) -> Int = { 0 },
    ): List<List<T>> {
        val sorted = starters.sortedBy(getSlotOrder)
        val gks = sorted.filter { getPosition(it) == Position.GK }
        val defs = sorted.filter { getPosition(it) == Position.DEF }
        val mids = sorted.filter { getPosition(it) == Position.MID }
        val fwds = sorted.filter { getPosition(it) == Position.FWD }

        return when (formation) {
            Formation.F_4231 -> listOf(
                fwds,
                mids.take(3),
                mids.drop(3),
                defs,
                gks,
            )
            Formation.F_433,
            Formation.F_442,
            Formation.F_352,
            Formation.F_343,
            -> listOf(fwds, mids, defs, gks)
        }.filter { it.isNotEmpty() }
    }
}
