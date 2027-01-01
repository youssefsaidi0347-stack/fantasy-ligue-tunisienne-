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
    val redCardsDelta: Int = 0,
    val teamWinBonusDelta: Int = 0,
)

data class EventDedupeResult(
    val deltas: List<PlayerPointsUpdate>,
    val newEventKeys: List<Pair<String, ApiFixtureEvent>>,
    val newGoalEvents: List<ApiFixtureEvent>,
)

data class TeamWinBonusUpdate(
    val delta: PlayerPointsUpdate,
    val eventKey: String,
)

/**
 * Barème officiel Fantasy Ligue Tunisienne (appliqué uniquement aux événements réels vérifiés) :
 * - But : +6 points (tous postes)
 * - Passe décisive : +4 points (tous postes)
 * - Clean sheet (match terminé sans encaisser) : GK/DEF +4, MID +1
 * - Victoire de l'équipe réelle : +5 points UNIQUEMENT si la participation réelle est confirmée par feuille de match
 * - But contre son camp : -2
 * - Carton jaune : -2
 * - Carton rouge : -4 (plafonné à -4 total sur second jaune -> rouge, jamais -6 ni -8)
 */
object FantasyScoringEngine {

    const val FANTASY_START_MATCHWEEK = 13
    const val GOAL_POINTS = 6
    const val ASSIST_POINTS = 4
    const val OWN_GOAL_POINTS = -2
    const val YELLOW_CARD_POINTS = -2
    const val RED_CARD_POINTS = -4
    const val TEAM_WIN_POINTS = 5

    fun goalPointsFor(@Suppress("UNUSED_PARAMETER") position: Position): Int = GOAL_POINTS

    fun cleanSheetPointsFor(position: Position): Int = when (position) {
        Position.GK, Position.DEF -> 4
        Position.MID -> 1
        Position.FWD -> 0
    }

    fun buildLogicalMatchKey(matchweekNumber: Int?, homeCode: String, awayCode: String): String {
        val mw = if (matchweekNumber != null && matchweekNumber > 0) matchweekNumber else 0
        return "mw_${mw}|${homeCode.trim().uppercase()}|${awayCode.trim().uppercase()}"
    }

    /**
     * Clé unique déterministe d'un événement de match, persistée en base Room
     * pour empêcher tout doublon même si apiFixtureId change ou après redémarrage.
     */
    fun buildEventKey(
        apiFixtureId: Long,
        event: ApiFixtureEvent,
        logicalMatchKey: String? = null,
    ): String {
        val prefix = logicalMatchKey ?: "fx_$apiFixtureId"
        val normType = normalize(event.type)
        val normDetail = normalize(event.detail)
        val team = event.teamCode.orEmpty().trim().uppercase()
        val min = event.minute ?: -1
        val extra = event.extraMinute ?: 0
        val player = normalize(event.playerName.orEmpty())
        val assist = normalize(event.assistName.orEmpty())
        return "$prefix|$normType|$normDetail|$team|$min|$extra|$player|$assist"
    }

    fun buildCleanSheetKey(
        apiFixtureId: Long,
        clubCode: String,
        logicalMatchKey: String? = null,
        playerId: String? = null,
    ): String {
        val prefix = logicalMatchKey ?: "fx_$apiFixtureId"
        val clubUpper = clubCode.trim().uppercase()
        return if (!playerId.isNullOrBlank()) {
            "$prefix|clean_sheet|$clubUpper|$playerId"
        } else {
            "$prefix|clean_sheet|$clubUpper"
        }
    }

    fun buildLineupConfirmedKey(logicalMatchKey: String): String =
        "$logicalMatchKey|lineup_confirmed|FT"

    fun buildTeamWinKey(
        logicalMatchKey: String,
        winnerClubCode: String,
        playerId: String,
    ): String = "$logicalMatchKey|team_win|${winnerClubCode.trim().uppercase()}|$playerId"

    /**
     * Extrait les joueurs dont la participation réelle est confirmée par une feuille de match fiable.
     * - Si aucune feuille exploitable (`startXI.size < 7`), retourne un ensemble vide (aucun bonus estimé !).
     * - Les titulaires (`startXI`) sont confirmés.
     * - Les remplaçants listés ne sont confirmés QUE s'ils ont un événement de jeu (`subst`, `goal`, `card`).
     */
    fun extractConfirmedParticipants(
        lineups: List<ApiFixtureLineup>,
        events: List<ApiFixtureEvent>,
        clubCode: String,
    ): Set<String> {
        val clubUpper = clubCode.trim().uppercase()
        val lineup = lineups.firstOrNull { it.teamCode.trim().uppercase() == clubUpper }
            ?: return emptySet()
        if (lineup.startXI.size < 7) return emptySet()

        val benchSet = lineup.substitutes.map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
        val confirmed = lineup.startXI.map { normalize(it) }.filter { it.isNotEmpty() }.toMutableSet()

        for (ev in events) {
            if (ev.teamCode.orEmpty().trim().uppercase() != clubUpper) continue
            val type = ev.type.lowercase()
            when (type) {
                "subst" -> {
                    // API-Football v3 : assist.name = entrant, player.name = sortant
                    val entering = normalize(ev.assistName.orEmpty())
                    val leaving = normalize(ev.playerName.orEmpty())
                    if (entering.isNotEmpty() && (benchSet.isEmpty() || benchSet.contains(entering))) {
                        confirmed.add(entering)
                    }
                    if (leaving.isNotEmpty()) confirmed.add(leaving)
                }
                "goal", "card" -> {
                    val p = normalize(ev.playerName.orEmpty())
                    val a = normalize(ev.assistName.orEmpty())
                    if (p.isNotEmpty()) confirmed.add(p)
                    if (type == "goal" && a.isNotEmpty()) confirmed.add(a)
                }
            }
        }
        return confirmed
    }

    /**
     * Calcule le bonus victoire (+5) uniquement pour les joueurs confirmés sur la feuille de match.
     */
    fun computeTeamWinUpdates(
        players: List<PlayerEntity>,
        winnerClubCode: String,
        confirmedParticipantNames: Set<String>,
        logicalMatchKey: String,
        existingProcessedKeys: Set<String>,
    ): List<TeamWinBonusUpdate> {
        if (confirmedParticipantNames.isEmpty()) return emptyList()
        val clubUpper = winnerClubCode.trim().uppercase()
        val roster = players.filter { it.clubCode.trim().uppercase() == clubUpper }
        val matchedIds = mutableSetOf<String>()
        val result = mutableListOf<TeamWinBonusUpdate>()

        for (normName in confirmedParticipantNames) {
            val matched = findMatchingPlayer(roster, normName) ?: continue
            if (!matchedIds.add(matched.id)) continue
            val eventKey = buildTeamWinKey(logicalMatchKey, clubUpper, matched.id)
            if (existingProcessedKeys.contains(eventKey)) continue
            result += TeamWinBonusUpdate(
                delta = PlayerPointsUpdate(
                    playerId = matched.id,
                    goalsDelta = 0,
                    assistsDelta = 0,
                    yellowCardsDelta = 0,
                    cleanSheetsDelta = 0,
                    pointsDelta = TEAM_WIN_POINTS,
                    redCardsDelta = 0,
                    teamWinBonusDelta = 1,
                ),
                eventKey = eventKey,
            )
        }
        return result
    }

    /**
     * Calcule le bonus clean sheet (GK/DEF +4, MID +1, FWD 0) UNIQUEMENT pour les joueurs
     * confirmés sur la feuille de match (titulaires ou remplaçants réellement entrés en jeu).
     * Aucun filtre sur un fantasyPoints préalable : tout participant confirmé éligible est crédité.
     */
    fun computeCleanSheetUpdates(
        players: List<PlayerEntity>,
        cleanSheetClubCode: String,
        confirmedParticipantNames: Set<String>,
        apiFixtureId: Long,
        logicalMatchKey: String,
        existingProcessedKeys: Set<String>,
    ): List<TeamWinBonusUpdate> {
        if (confirmedParticipantNames.isEmpty()) return emptyList()
        val clubUpper = cleanSheetClubCode.trim().uppercase()
        val roster = players.filter { it.clubCode.trim().uppercase() == clubUpper }
        val matchedIds = mutableSetOf<String>()
        val result = mutableListOf<TeamWinBonusUpdate>()

        for (normName in confirmedParticipantNames) {
            val matched = findMatchingPlayer(roster, normName) ?: continue
            if (!matchedIds.add(matched.id)) continue
            val csPts = cleanSheetPointsFor(Position.fromName(matched.position))
            if (csPts <= 0) continue
            val eventKey = buildCleanSheetKey(apiFixtureId, clubUpper, logicalMatchKey, matched.id)
            if (existingProcessedKeys.contains(eventKey)) continue
            result += TeamWinBonusUpdate(
                delta = PlayerPointsUpdate(
                    playerId = matched.id,
                    goalsDelta = 0,
                    assistsDelta = 0,
                    yellowCardsDelta = 0,
                    cleanSheetsDelta = 1,
                    pointsDelta = csPts,
                    redCardsDelta = 0,
                    teamWinBonusDelta = 0,
                ),
                eventKey = eventKey,
            )
        }
        return result
    }

    fun computeSingleEventUpdates(
        clubPlayers: List<PlayerEntity>,
        event: ApiFixtureEvent,
        priorYellowPenaltyCount: Int = 0,
        alreadySentOffViaSecondYellow: Boolean = false,
    ): List<PlayerPointsUpdate> {
        val teamCode = event.teamCode ?: return emptyList()
        val roster = clubPlayers.filter { it.clubCode == teamCode }
        val updatesById = mutableMapOf<String, MutableDelta>()
        fun deltaFor(player: PlayerEntity): MutableDelta =
            updatesById.getOrPut(player.id) { MutableDelta(player.id) }

        val type = event.type.lowercase()
        val detail = event.detail.lowercase()

        when {
            type == "goal" && detail != "own goal" -> {
                val scorer = findMatchingPlayer(roster, event.playerName)
                if (scorer != null) {
                    deltaFor(scorer).apply {
                        goals += 1
                        points += GOAL_POINTS
                    }
                }
                val assister = findMatchingPlayer(roster, event.assistName)
                if (assister != null) {
                    deltaFor(assister).apply {
                        assists += 1
                        points += ASSIST_POINTS
                    }
                }
            }
            type == "goal" && detail == "own goal" -> {
                val player = findMatchingPlayer(roster, event.playerName)
                if (player != null) {
                    deltaFor(player).points += OWN_GOAL_POINTS
                }
            }
            type == "card" -> {
                val player = findMatchingPlayer(roster, event.playerName)
                if (player != null) {
                    val isSecondYellow = detail.contains("second yellow")
                    val isDirectRed = detail.contains("red") && !isSecondYellow
                    when {
                        isSecondYellow -> {
                            // 1er jaune (-2) + 2e jaune -> rouge => total match plafonné à -4
                            deltaFor(player).apply {
                                redCards += 1
                                points += if (priorYellowPenaltyCount > 0) {
                                    RED_CARD_POINTS - YELLOW_CARD_POINTS
                                } else {
                                    RED_CARD_POINTS
                                }
                            }
                        }
                        isDirectRed -> {
                            if (!alreadySentOffViaSecondYellow) {
                                deltaFor(player).apply {
                                    redCards += 1
                                    points += RED_CARD_POINTS
                                }
                            }
                        }
                        detail.contains("yellow") -> {
                            if (priorYellowPenaltyCount == 0) {
                                deltaFor(player).apply {
                                    yellowCards += 1
                                    points += YELLOW_CARD_POINTS
                                }
                            }
                        }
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
                redCardsDelta = it.redCards,
                teamWinBonusDelta = it.teamWinBonus,
            )
        }
    }

    /**
     * Traite un lot d'événements d'un match en évitant tout doublon et toute double pénalité
     * incohérente (ex : jaune + 2e jaune -> rouge = -4 total, jamais -6 ni -8).
     */
    fun computeFixtureEventsWithDedupe(
        players: List<PlayerEntity>,
        events: List<ApiFixtureEvent>,
        apiFixtureId: Long,
        logicalMatchKey: String,
        existingProcessedKeys: MutableSet<String>,
    ): EventDedupeResult {
        val newEventKeys = mutableListOf<Pair<String, ApiFixtureEvent>>()
        val newGoalEvents = mutableListOf<ApiFixtureEvent>()
        val deltas = mutableListOf<PlayerPointsUpdate>()

        val yellowPenaltyCountByPlayer = mutableMapOf<String, Int>()
        val sentOffBySecondYellow = mutableSetOf<String>()

        for (ev in events) {
            val type = ev.type.lowercase()
            val detail = ev.detail.lowercase()
            val key = buildEventKey(apiFixtureId, ev, logicalMatchKey)
            val roster = ev.teamCode?.let { code -> players.filter { it.clubCode == code } }.orEmpty()
            val matched = if (type == "card") findMatchingPlayer(roster, ev.playerName) else null

            if (existingProcessedKeys.contains(key)) {
                if (matched != null) {
                    if (detail.contains("second yellow")) {
                        sentOffBySecondYellow.add(matched.id)
                    } else if (detail.contains("yellow")) {
                        yellowPenaltyCountByPlayer[matched.id] =
                            (yellowPenaltyCountByPlayer[matched.id] ?: 0) + 1
                    }
                }
                continue
            }

            existingProcessedKeys.add(key)
            newEventKeys += key to ev
            if (type == "goal") newGoalEvents += ev

            val priorYellows = matched?.let { yellowPenaltyCountByPlayer[it.id] ?: 0 } ?: 0
            val alreadySecondYellowRed = matched != null && sentOffBySecondYellow.contains(matched.id)

            val evDeltas = computeSingleEventUpdates(
                clubPlayers = players,
                event = ev,
                priorYellowPenaltyCount = priorYellows,
                alreadySentOffViaSecondYellow = alreadySecondYellowRed,
            )
            for (d in evDeltas) {
                deltas += d
                if (matched != null && d.playerId == matched.id) {
                    if (detail.contains("second yellow")) {
                        sentOffBySecondYellow.add(matched.id)
                    } else if (detail.contains("yellow") && !detail.contains("red") && d.yellowCardsDelta > 0) {
                        yellowPenaltyCountByPlayer[matched.id] = priorYellows + 1
                    }
                }
            }
        }

        return EventDedupeResult(
            deltas = deltas,
            newEventKeys = newEventKeys,
            newGoalEvents = newGoalEvents,
        )
    }

    fun computeUpdatesFromEvents(
        clubPlayers: List<PlayerEntity>,
        events: List<ApiFixtureEvent>,
        cleanSheetClubCode: String? = null,
        clubCodeForCleanSheetPlayers: List<PlayerEntity> = emptyList(),
    ): List<PlayerPointsUpdate> {
        val seen = mutableSetOf<String>()
        val result = computeFixtureEventsWithDedupe(
            players = clubPlayers,
            events = events,
            apiFixtureId = 0L,
            logicalMatchKey = "batch",
            existingProcessedKeys = seen,
        )
        val byId = linkedMapOf<String, MutableDelta>()
        fun ensure(id: String) = byId.getOrPut(id) { MutableDelta(id) }
        for (d in result.deltas) {
            ensure(d.playerId).apply {
                goals += d.goalsDelta
                assists += d.assistsDelta
                yellowCards += d.yellowCardsDelta
                redCards += d.redCardsDelta
                cleanSheets += d.cleanSheetsDelta
                teamWinBonus += d.teamWinBonusDelta
                points += d.pointsDelta
            }
        }

        if (cleanSheetClubCode != null) {
            clubCodeForCleanSheetPlayers
                .filter { it.clubCode == cleanSheetClubCode }
                .forEach { player ->
                    val csPts = cleanSheetPointsFor(Position.fromName(player.position))
                    if (csPts > 0 && byId.containsKey(player.id)) {
                        byId.getValue(player.id).apply {
                            cleanSheets += 1
                            points += csPts
                        }
                    }
                }
        }

        return byId.values.map {
            PlayerPointsUpdate(
                playerId = it.playerId,
                goalsDelta = it.goals,
                assistsDelta = it.assists,
                yellowCardsDelta = it.yellowCards,
                cleanSheetsDelta = it.cleanSheets,
                pointsDelta = it.points,
                redCardsDelta = it.redCards,
                teamWinBonusDelta = it.teamWinBonus,
            )
        }
    }

    /**
     * Formate les buts réels avec nom du buteur, minute et passeur décisif si fourni par l'API.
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
        var redCards: Int = 0,
        var cleanSheets: Int = 0,
        var teamWinBonus: Int = 0,
        var points: Int = 0,
    )
}
