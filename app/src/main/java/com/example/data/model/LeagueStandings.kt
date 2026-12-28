package com.example.data.model

import com.example.data.local.ClubEntity
import com.example.data.local.FixtureEntity

enum class MatchweeksTab(val labelFr: String) {
    CALENDAR("Calendrier 30J"),
    LIVE("En direct"),
    STANDINGS("Classement L1"),
}

enum class LiveSyncStatus {
    UNCONFIGURED,
    IDLE,
    SYNCING,
    LIVE,
    UP_TO_DATE,
    UNAVAILABLE,
}

data class LiveSyncState(
    val status: LiveSyncStatus = LiveSyncStatus.UNCONFIGURED,
    val liveMatchesCount: Int = 0,
    val lastUpdatedLabel: String? = null,
    val messageFr: String = "Données indisponibles — configurez la clé API-Football (Secrets AI Studio) pour le suivi en direct.",
) {
    val isUnavailable: Boolean
        get() = status == LiveSyncStatus.UNCONFIGURED || status == LiveSyncStatus.UNAVAILABLE
}

data class ClubStandingRow(
    val rank: Int,
    val clubCode: String,
    val clubName: String,
    val colorHex: Long,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
) {
    val goalDiff: Int get() = goalsFor - goalsAgainst
    val points: Int get() = won * 3 + drawn
}

object Ligue1StandingsCalculator {

    /**
     * Calcule automatiquement le classement général officiel de la Ligue 1 tunisienne
     * uniquement à partir des matchs au statut « Terminé » avec un score vérifié.
     */
    fun compute(
        clubs: List<ClubEntity>,
        fixtures: List<FixtureEntity>,
    ): List<ClubStandingRow> {
        data class MutableStats(
            val club: ClubEntity,
            var played: Int = 0,
            var won: Int = 0,
            var drawn: Int = 0,
            var lost: Int = 0,
            var gf: Int = 0,
            var ga: Int = 0,
        ) {
            val points: Int get() = won * 3 + drawn
            val diff: Int get() = gf - ga
        }

        val statsByCode = clubs.associate { it.code to MutableStats(it) }

        fixtures.forEach { fixture ->
            if (fixture.statusLabel == "Terminé" && fixture.homeScore != null && fixture.awayScore != null) {
                val home = statsByCode[fixture.homeCode]
                val away = statsByCode[fixture.awayCode]
                val hs = fixture.homeScore
                val aws = fixture.awayScore

                if (home != null) {
                    home.played += 1
                    home.gf += hs
                    home.ga += aws
                    when {
                        hs > aws -> home.won += 1
                        hs == aws -> home.drawn += 1
                        else -> home.lost += 1
                    }
                }
                if (away != null) {
                    away.played += 1
                    away.gf += aws
                    away.ga += hs
                    when {
                        aws > hs -> away.won += 1
                        aws == hs -> away.drawn += 1
                        else -> away.lost += 1
                    }
                }
            }
        }

        return statsByCode.values
            .sortedWith(
                compareByDescending<MutableStats> { it.points }
                    .thenByDescending { it.diff }
                    .thenByDescending { it.gf }
                    .thenBy { it.club.name.lowercase() }
            )
            .mapIndexed { index, stats ->
                ClubStandingRow(
                    rank = index + 1,
                    clubCode = stats.club.code,
                    clubName = stats.club.name,
                    colorHex = stats.club.primaryColorHex,
                    played = stats.played,
                    won = stats.won,
                    drawn = stats.drawn,
                    lost = stats.lost,
                    goalsFor = stats.gf,
                    goalsAgainst = stats.ga,
                )
            }
    }
}
