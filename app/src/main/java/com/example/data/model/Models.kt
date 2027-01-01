package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PosDefColor
import com.example.ui.theme.PosFwdColor
import com.example.ui.theme.PosGkColor
import com.example.ui.theme.PosMidColor

enum class Position(
    val codeFr: String,
    val labelFr: String,
    val pluralFr: String,
    val squadQuota: Int,
    val badgeColor: Color,
) {
    GK("GAR", "Gardien", "Gardiens", 2, PosGkColor),
    DEF("DEF", "Défenseur", "Défenseurs", 5, PosDefColor),
    MID("MIL", "Milieu", "Milieux", 5, PosMidColor),
    FWD("ATT", "Attaquant", "Attaquants", 3, PosFwdColor);

    companion object {
        fun fromName(name: String): Position =
            entries.firstOrNull { it.name == name } ?: MID
    }
}

enum class Formation(
    val displayName: String,
    val gk: Int,
    val def: Int,
    val mid: Int,
    val fwd: Int,
    val rowCounts: List<Int>, // Rows from top (FWD) to bottom (GK)
) {
    F_433("4-3-3", 1, 4, 3, 3, listOf(3, 3, 4, 1)),
    F_442("4-4-2", 1, 4, 4, 2, listOf(2, 4, 4, 1)),
    F_352("3-5-2", 1, 3, 5, 2, listOf(2, 5, 3, 1)),
    F_4231("4-2-3-1", 1, 4, 5, 1, listOf(1, 3, 2, 4, 1)),
    F_343("3-4-3", 1, 3, 4, 3, listOf(3, 4, 3, 1));

    fun requiredCount(position: Position): Int = when (position) {
        Position.GK -> gk
        Position.DEF -> def
        Position.MID -> mid
        Position.FWD -> fwd
    }

    companion object {
        fun fromName(name: String): Formation {
            val normalized = name.trim()
            return entries.firstOrNull {
                it.name.equals(normalized, ignoreCase = true) ||
                    it.displayName.equals(normalized, ignoreCase = true)
            } ?: F_433
        }
    }
}

object BudgetFormatter {
    const val TOTAL_BUDGET_TND = 100_000_000L

    fun formatFullTnd(amount: Long): String {
        val sign = if (amount < 0) "-" else ""
        val abs = kotlin.math.abs(amount).toString()
        val grouped = abs.reversed().chunked(3).joinToString(" ").reversed()
        return "$sign$grouped TND"
    }

    fun formatCompactTnd(amount: Long): String {
        val sign = if (amount < 0) "-" else ""
        val millions = kotlin.math.abs(amount) / 1_000_000.0
        val rounded = String.format(java.util.Locale.FRANCE, "%.1f", millions)
            .replace(",0", "")
        return "$sign$rounded M TND"
    }
}

object SquadRules {
    const val MAX_PLAYERS_PER_CLUB = 3
    const val MAX_CLUB_ERROR_MESSAGE = "Maximum 3 players allowed from the same club."

    fun normalizeClubKey(clubCode: String): String =
        clubCode.trim().lowercase(java.util.Locale.ROOT)

    fun clubCounts(
        clubCodes: Iterable<String>,
    ): Map<String, Int> {
        val counts = linkedMapOf<String, Int>()
        for (code in clubCodes) {
            val key = normalizeClubKey(code)
            counts[key] = (counts[key] ?: 0) + 1
        }
        return counts
    }

    fun wouldExceedClubLimit(
        squadClubCodesExcludingOut: Iterable<String>,
        incomingClubCode: String,
    ): Boolean {
        val incomingKey = normalizeClubKey(incomingClubCode)
        val existingCount = squadClubCodesExcludingOut.count {
            normalizeClubKey(it) == incomingKey
        }
        return existingCount + 1 > MAX_PLAYERS_PER_CLUB
    }
}

object PricePolicy {
    const val LOCKED_ERROR_MESSAGE =
        "Action refusée : les prix officiels des joueurs sont fixes et réservés à l'administrateur."
}

enum class SortOption(val labelFr: String) {
    CLUB_POSITION("Club & Poste"),
    NAME_ASC("Nom A-Z"),
    POINTS_DESC("Points ↓"),
    PRICE_DESC("Prix ↓"),
    PRICE_ASC("Prix ↑"),
}

enum class PlayersViewMode(val labelFr: String) {
    BY_CLUB("Par club"),
    FLAT_LIST("Liste"),
}

enum class LeaderboardTab(val labelFr: String) {
    GLOBAL("Global"),
    WEEKLY("Hebdomadaire"),
}

enum class CoachStatus(val labelFr: String) {
    VERIFIED("Vérifié"),
    DEPARTURE_UNCONFIRMED("Départ non confirmé"),
}

enum class MatchweekHistoryStatus {
    VERIFIED,
    UNAVAILABLE,
}

object CoachRules {
    const val VERIFIED_DATE = "01/01/2027"
    const val MIN_PRICE_TND = 1_500_000L
    const val MAX_PRICE_TND = 10_000_000L

    fun validateCoachOverride(name: String, priceTnd: Long): String? {
        val clean = name.trim()
        if (clean.length < 3) return "Le nom de l'entraîneur doit contenir au moins 3 caractères."
        if (clean.length > 80) return "Le nom de l'entraîneur est trop long (max 80 caractères)."
        if (priceTnd < MIN_PRICE_TND || priceTnd > MAX_PRICE_TND) {
            return "Le prix de jeu doit être compris entre 1,5 M et 10,0 M TND."
        }
        return null
    }
}
