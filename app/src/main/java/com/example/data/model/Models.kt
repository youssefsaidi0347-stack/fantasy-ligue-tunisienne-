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
    F_4231("4-2-3-1", 1, 4, 5, 1, listOf(1, 3, 2, 4, 1));

    fun requiredCount(position: Position): Int = when (position) {
        Position.GK -> gk
        Position.DEF -> def
        Position.MID -> mid
        Position.FWD -> fwd
    }

    companion object {
        fun fromName(name: String): Formation =
            entries.firstOrNull { it.name == name || it.displayName == name } ?: F_433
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
