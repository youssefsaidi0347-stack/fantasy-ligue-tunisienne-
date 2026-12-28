package com.example.data.live

import com.example.data.local.PlayerEntity
import com.example.data.model.Position
import java.text.Normalizer

data class PlayerPointsUpdate(
    val playerId: String,
    val goalsDelta: Int,
    val assistsDelta: Int,
    val yellowCardsDelta: Int,
    val cleanSheetsDelta: Int,
    val pointsDelta: Int,
)

/**
 * Barème officiel Fantasy Ligue Tunisienne (appliqué uniquement aux événements réels vérifiés) :
 * - But : +6 points (tous postes)
 * - Passe décisive : +4 points (tous postes)
 * - Clean sheet (match terminé sans encaisser) : GK/DEF +4, MID +1
 * - But contre son camp : -2
 * - Carton jaune : -1
 * - Carton rouge : -3
 */
object FantasyScoringEngine {

    const val GOAL_POINTS = 6
    const val ASSIST_POINTS = 4
    const val OWN_GOAL_POINTS = -2
    const val YELLOW_CARD_POINTS = -1
    const val RED_CARD_POINTS = -3

    fun goalPointsFor(@Suppress("UNUSED_PARAMETER") position: Position): Int = GOAL_POINTS

    fun cleanSheetPointsFor(position: Position): Int = when (position) {
        Position.GK, Position.DEF -> 4
        Position.MID -> 1
        Position.FWD -> 0
    }

    /**
     * Clé unique déterministe d'un événement de match, persistée en base Room
     * pour empêcher tout doublon de but, de passe décisive ou de points même après redémarrage.
     */
    fun buildEventKey(apiFixtureId: Long, event: ApiFixtureEvent): String {
        val normType = normalize(event.type)
        val normDetail = normalize(event.detail)
        val team = event.teamCode.orEmpty()
        val min = event.minute ?: -1
        val extra = event.extraMinute ?: 0
        val player = normalize(event.playerName.orEmpty())
        val assist = normalize(event.assistName.orEmpty())
        return "$apiFixtureId|$normType|$normDetail|$team|$min|$extra|$player|$assist"
    }

    fun buildCleanSheetKey(apiFixtureId: Long, clubCode: String): String =
        "$apiFixtureId|clean_sheet|$clubCode"

    fun computeSingleEventUpdates(
        clubPlayers: List<PlayerEntity>,
        event: ApiFixtureEvent,
    ): List<PlayerPointsUpdate> = computeUpdatesFromEvents(
        clubPlayers = clubPlayers,
        events = listOf(event),
    )

    fun computeUpdatesFromEvents(
        clubPlayers: List<PlayerEntity>,
        events: List<ApiFixtureEvent>,
        cleanSheetClubCode: String? = null,
        clubCodeForCleanSheetPlayers: List<PlayerEntity> = emptyList(),
    ): List<PlayerPointsUpdate> {
        val updatesById = mutableMapOf<String, MutableDelta>()

        fun deltaFor(player: PlayerEntity): MutableDelta =
            updatesById.getOrPut(player.id) { MutableDelta(player.id) }

        events.forEach { ev ->
            val teamCode = ev.teamCode ?: return@forEach
            val roster = clubPlayers.filter { it.clubCode == teamCode }

            when {
                ev.type.equals("Goal", ignoreCase = true) && !ev.detail.equals("Own Goal", ignoreCase = true) -> {
                    val scorer = findMatchingPlayer(roster, ev.playerName)
                    if (scorer != null) {
                        deltaFor(scorer).apply {
                            goals += 1
                            points += GOAL_POINTS
                        }
                    }
                    val assister = findMatchingPlayer(roster, ev.assistName)
                    if (assister != null) {
                        deltaFor(assister).apply {
                            assists += 1
                            points += ASSIST_POINTS
                        }
                    }
                }
                ev.type.equals("Goal", ignoreCase = true) && ev.detail.equals("Own Goal", ignoreCase = true) -> {
                    val player = findMatchingPlayer(roster, ev.playerName)
                    if (player != null) {
                        deltaFor(player).points += OWN_GOAL_POINTS
                    }
                }
                ev.type.equals("Card", ignoreCase = true) -> {
                    val player = findMatchingPlayer(roster, ev.playerName)
                    if (player != null) {
                        when {
                            ev.detail.contains("Red", ignoreCase = true) -> deltaFor(player).points += RED_CARD_POINTS
                            ev.detail.contains("Yellow", ignoreCase = true) -> deltaFor(player).apply {
                                yellowCards += 1
                                points += YELLOW_CARD_POINTS
                            }
                        }
                    }
                }
            }
        }

        if (cleanSheetClubCode != null) {
            clubCodeForCleanSheetPlayers
                .filter { it.clubCode == cleanSheetClubCode }
                .forEach { player ->
                    val csPts = cleanSheetPointsFor(Position.fromName(player.position))
                    if (csPts > 0 && updatesById.containsKey(player.id)) {
                        updatesById.getValue(player.id).apply {
                            cleanSheets += 1
                            points += csPts
                        }
                    }
                }
        }

        return updatesById.values.map {
            PlayerPointsUpdate(
                playerId = it.playerId,
                goalsDelta = it.goals,
                assistsDelta = it.assists,
                yellowCardsDelta = it.yellowCards,
                cleanSheetsDelta = it.cleanSheets,
                pointsDelta = it.points,
            )
        }
    }

    /**
     * Formate les buts réels avec nom du buteur, minute et passeur décisif si fourni par l'API.
     * Exemple : "EST : Hamza Rafia 79' (passe : Youcef Belaïli)"
     */
    fun formatEventsSummary(events: List<ApiFixtureEvent>): String? {
        val goals = events.filter { it.type.equals("Goal", ignoreCase = true) }
        if (goals.isEmpty()) return null
        return goals.joinToString(" • ") { g ->
            val who = g.playerName ?: "Buteur à vérifier"
            val min = g.minuteLabel?.let { " $it" }.orEmpty()
            val csc = if (g.detail.equals("Own Goal", ignoreCase = true)) " csc" else ""
            val pen = if (g.detail.equals("Penalty", ignoreCase = true)) " sp" else ""
            val assist = if (!g.assistName.isNullOrBlank() && !g.detail.equals("Own Goal", ignoreCase = true)) {
                " (passe : ${g.assistName})"
            } else {
                ""
            }
            "${g.teamCode ?: ""} : $who$min$csc$pen$assist".trim()
        }
    }

    private fun findMatchingPlayer(roster: List<PlayerEntity>, apiName: String?): PlayerEntity? {
        if (apiName.isNullOrBlank()) return null
        val target = normalize(apiName)
        val exact = roster.firstOrNull { normalize(it.name) == target }
        if (exact != null) return exact
        val targetTokens = target.split(Regex("\\s+")).filter { it.length >= 3 }
        if (targetTokens.isEmpty()) return null
        val lastToken = targetTokens.last()
        val lastMatches = roster.filter { p ->
            normalize(p.name).split(Regex("\\s+")).any { it == lastToken }
        }
        return if (lastMatches.size == 1) lastMatches.first() else null
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private data class MutableDelta(
        val playerId: String,
        var goals: Int = 0,
        var assists: Int = 0,
        var yellowCards: Int = 0,
        var cleanSheets: Int = 0,
        var points: Int = 0,
    )
}
