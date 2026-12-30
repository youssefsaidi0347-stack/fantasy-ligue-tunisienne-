package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.live.FantasyScoringEngine
import com.example.data.live.LiveFetchResult
import com.example.data.live.LiveLeagueApiService
import com.example.data.local.ClubEntity
import com.example.data.local.FantasyDatabase
import com.example.data.local.FixtureEntity
import com.example.data.local.LeagueMemberEntity
import com.example.data.local.LeaderboardEntryEntity
import com.example.data.local.MatchweekEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.PrivateLeagueEntity
import com.example.data.local.ProcessedMatchEventEntity
import com.example.data.local.SampleDataProvider
import com.example.data.local.Season2026Fixtures
import com.example.data.local.TeamMemberEntity
import com.example.data.local.TransferLogEntity
import com.example.data.local.UserTeamEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.ClubMatchLockEngine
import com.example.data.model.ClubMatchLockInfo
import com.example.data.model.Formation
import com.example.data.model.FormationEngine
import com.example.data.model.FormationLockResolution
import com.example.data.model.Position
import com.example.data.model.PricePolicy
import com.example.data.model.RemoteClubLockConfig
import com.example.data.model.SquadRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random

class LocalFantasyRepository(
    private val db: FantasyDatabase,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) : FantasyRepository {

    private val remoteLockConfigRef = AtomicReference<RemoteClubLockConfig?>(null)

    override fun updateRemoteClubLockConfig(config: RemoteClubLockConfig?) {
        remoteLockConfigRef.set(config)
    }

    private suspend fun currentClubLocks(): Map<String, ClubMatchLockInfo> {
        val fixtures = matchweekDao.getFixturesOnce()
        return ClubMatchLockEngine.evaluateAllClubs(
            fixtures = fixtures,
            nowMillis = nowMillisProvider(),
            remoteConfig = remoteLockConfigRef.get(),
        )
    }

    private val clubDao = db.clubDao()
    private val playerDao = db.playerDao()
    private val teamDao = db.teamDao()
    private val matchweekDao = db.matchweekDao()
    private val leagueDao = db.leagueDao()
    private val processedEventDao = db.processedMatchEventDao()

    override val clubEntities: Flow<List<ClubEntity>> = clubDao.observeAllClubs()
    override val players: Flow<List<PlayerEntity>> = playerDao.observeAllPlayers()
    override val userTeam: Flow<UserTeamEntity?> = teamDao.observeUserTeam()
    override val teamMembers: Flow<List<TeamMemberEntity>> = teamDao.observeTeamMembers()
    override val transferLogs: Flow<List<TransferLogEntity>> = teamDao.observeTransferLogs()
    override val matchweeks: Flow<List<MatchweekEntity>> = matchweekDao.observeMatchweeks()
    override val fixtures: Flow<List<FixtureEntity>> = matchweekDao.observeAllFixtures()
    override val leaderboard: Flow<List<LeaderboardEntryEntity>> = leagueDao.observeLeaderboard()
    override val privateLeagues: Flow<List<PrivateLeagueEntity>> = leagueDao.observePrivateLeagues()
    override val allLeagueMembers: Flow<List<LeagueMemberEntity>> = leagueDao.observeAllLeagueMembers()

    override suspend fun initializeSampleDataIfNeeded() = withContext(Dispatchers.IO) {
        clubDao.insertAll(SampleDataProvider.allClubEntities)
        val currentPlayers = playerDao.getAllPlayersOnce()
        val hasLegacyDataset = currentPlayers.isEmpty() ||
            currentPlayers.any { it.id.startsWith("p0") || it.id.startsWith("p1") || it.id.startsWith("p2") || it.id.startsWith("p3") }
        val needsPriceSeed = currentPlayers.isNotEmpty() && currentPlayers.all { it.priceTnd == null }

        if (hasLegacyDataset || needsPriceSeed) {
            playerDao.clearAll()
            playerDao.insertAll(SampleDataProvider.players)
            teamDao.clearTeamMembers()
            teamDao.clearTransferLogs()
            teamDao.upsertUserTeam(SampleDataProvider.defaultUserTeam)
            teamDao.insertTeamMembers(SampleDataProvider.defaultTeamMembers)
            matchweekDao.clearFixtures()
            matchweekDao.clearMatchweeks()
            matchweekDao.insertMatchweeks(SampleDataProvider.matchweeks)
            matchweekDao.insertFixtures(SampleDataProvider.fixtures)
            leagueDao.clearLeaderboard()
            leagueDao.insertLeaderboard(SampleDataProvider.leaderboardEntries)
        } else {
            // Append newly added clubs' players without overwriting existing user prices or custom players
            val existingIds = currentPlayers.mapTo(mutableSetOf()) { it.id }
            val existingNameClubKeys = currentPlayers.mapTo(mutableSetOf()) {
                "${it.clubCode}::${it.name.trim().lowercase()}"
            }
            val missingSeedPlayers = SampleDataProvider.players.filter { seed ->
                seed.id !in existingIds &&
                    "${seed.clubCode}::${seed.name.trim().lowercase()}" !in existingNameClubKeys
            }
            if (missingSeedPlayers.isNotEmpty()) {
                playerDao.insertAll(missingSeedPlayers)
            }
            // Apply verified 2026-2027 roster metadata corrections (club/position/status) without altering IDs, prices, or user stats
            com.example.data.local.Verified2026RosterUpdates.metadataCorrections.values.forEach { corr ->
                val existing = currentPlayers.firstOrNull { it.id == corr.playerId }
                if (existing != null && (
                        existing.club != corr.club ||
                            existing.clubCode != corr.clubCode ||
                            existing.clubColorHex != corr.clubColorHex ||
                            existing.position != corr.position ||
                            existing.verificationStatus != corr.verificationStatus ||
                            existing.verificationNote != corr.verificationNote
                        )
                ) {
                    playerDao.updatePlayerRosterMetadata(
                        playerId = corr.playerId,
                        club = corr.club,
                        clubCode = corr.clubCode,
                        clubColorHex = corr.clubColorHex,
                        position = corr.position,
                        verificationStatus = corr.verificationStatus,
                        verificationNote = corr.verificationNote,
                    )
                }
            }
            // Enforce official predefined prices for all catalog players (reverts any locally tampered price)
            currentPlayers.forEach { existing ->
                val officialPrice = SampleDataProvider.officialPriceFor(existing.id)
                if (SampleDataProvider.officialPricesById.containsKey(existing.id) && existing.priceTnd != officialPrice) {
                    playerDao.updatePlayerPrice(existing.id, officialPrice)
                }
            }
            if (teamDao.getUserTeamOnce() == null) {
                teamDao.upsertUserTeam(SampleDataProvider.defaultUserTeam)
                teamDao.insertTeamMembers(SampleDataProvider.defaultTeamMembers)
            }
            if (matchweekDao.countMatchweeks() != SampleDataProvider.matchweeks.size) {
                matchweekDao.clearFixtures()
                matchweekDao.clearMatchweeks()
                matchweekDao.insertMatchweeks(SampleDataProvider.matchweeks)
                matchweekDao.insertFixtures(SampleDataProvider.fixtures)
            }
            if (leagueDao.countLeaderboard() == 0) {
                leagueDao.insertLeaderboard(SampleDataProvider.leaderboardEntries)
            }
        }

        if (leagueDao.countPrivateLeagues() == 0) {
            val leagueId = leagueDao.insertLeague(
                PrivateLeagueEntity(
                    name = "Ma Ligue Privée",
                    inviteCode = "TUN2026",
                    adminName = "Entraîneur",
                    createdAt = System.currentTimeMillis(),
                )
            )
            leagueDao.insertLeagueMember(
                LeagueMemberEntity(
                    leagueId = leagueId,
                    managerName = "Entraîneur",
                    teamName = teamDao.getUserTeamOnce()?.teamName ?: SampleDataProvider.defaultUserTeam.teamName,
                    weeklyPoints = 0,
                    totalPoints = 0,
                    isCurrentUser = true,
                )
            )
        }
        syncCurrentUserScores()
    }

    override suspend fun updateTeamName(newName: String): ActionResult = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.length < 3) {
            return@withContext ActionResult.Error("Le nom d'équipe doit contenir au moins 3 caractères.")
        }
        val current = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        teamDao.upsertUserTeam(current.copy(teamName = trimmed, updatedAt = System.currentTimeMillis()))
        syncCurrentUserScores()
        ActionResult.Success("Nom de l'équipe mis à jour : $trimmed")
    }

    override suspend fun updatePlayerPrice(playerId: String, priceTnd: Long?): ActionResult =
        withContext(Dispatchers.IO) {
            // Regular users are strictly forbidden from modifying player prices.
            // Official prices are predefined in SampleDataProvider and locked until an admin backend is connected.
            ActionResult.Error(PricePolicy.LOCKED_ERROR_MESSAGE)
        }

    override suspend fun addClubPlayer(
        club: ClubEntity,
        name: String,
        position: Position,
        priceTnd: Long?,
    ): ActionResult = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.length < 3) {
            return@withContext ActionResult.Error("Veuillez saisir le nom complet du joueur.")
        }
        val slug = "${club.code.lowercase()}_${position.name.lowercase()}_${System.currentTimeMillis()}"
        val parts = trimmed.split(Regex("\\s+"))
        val shortName = if (parts.size <= 1) trimmed else parts.last()
        playerDao.insertPlayer(
            PlayerEntity(
                id = slug,
                name = trimmed,
                shortName = shortName,
                club = club.name,
                clubCode = club.code,
                clubColorHex = club.primaryColorHex,
                position = position.name,
                priceTnd = null, // Regular users cannot set custom prices; official prices are admin-only
                fantasyPoints = null,
                lastWeekPoints = null,
                goals = null,
                assists = null,
                cleanSheets = null,
                yellowCards = null,
                verificationStatus = SampleDataProvider.VERIFY_LABEL,
                verificationNote = "Prix officiel à définir par l'administrateur",
                shirtNumber = null,
            )
        )
        ActionResult.Success("$trimmed ajouté à ${club.name} (${position.labelFr}). Prix officiel réservé à l'administrateur.")
    }

    override suspend fun selectFormation(formation: Formation): ActionResult = withContext(Dispatchers.IO) {
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val members = teamDao.getTeamMembersOnce()
        val playersMap = playerDao.getAllPlayersOnce().associateBy { it.id }

        val validMembers = members.filter { playersMap[it.playerId] != null }.distinctBy { it.playerId }
        if (validMembers.size < FormationEngine.REQUIRED_SQUAD_SIZE) {
            return@withContext ActionResult.Error("Votre effectif doit contenir exactement 15 joueurs.")
        }

        val clubLocks = currentClubLocks()
        val hasLockedSquadMember = validMembers.any { m ->
            val p = playersMap[m.playerId] ?: return@any false
            ClubMatchLockEngine.isClubLocked(clubLocks, p.clubCode)
        }

        val updatedMembers: List<TeamMemberEntity>
        val nextCaptainId: String
        val nextViceCaptainId: String

        if (hasLockedSquadMember) {
            when (
                val resolution = ClubMatchLockEngine.resolveFormationWithLocks(
                    formation = formation,
                    members = validMembers,
                    playersById = playersMap,
                    clubLocks = clubLocks,
                )
            ) {
                is FormationLockResolution.Blocked -> {
                    return@withContext ActionResult.Error(resolution.messageFr)
                }
                is FormationLockResolution.Allowed -> {
                    updatedMembers = resolution.updatedMembers
                    val starterIds = updatedMembers.filter { it.isStarter }.map { it.playerId }.toSet()
                    nextCaptainId = if (team.captainPlayerId in starterIds) {
                        team.captainPlayerId
                    } else {
                        starterIds.firstOrNull() ?: team.captainPlayerId
                    }
                    nextViceCaptainId = if (team.viceCaptainPlayerId in starterIds && team.viceCaptainPlayerId != nextCaptainId) {
                        team.viceCaptainPlayerId
                    } else {
                        starterIds.firstOrNull { it != nextCaptainId } ?: nextCaptainId
                    }
                }
            }
        } else {
            val reconciled = FormationEngine.reconcile(
                formation = formation,
                items = validMembers,
                getId = { it.playerId },
                getPosition = { Position.fromName(playersMap.getValue(it.playerId).position) },
                getIsStarter = { it.isStarter },
                getFantasyPoints = { playersMap.getValue(it.playerId).fantasyPoints },
                getPriceTnd = { playersMap.getValue(it.playerId).priceTnd },
                getName = { playersMap.getValue(it.playerId).name },
                captainId = team.captainPlayerId,
                viceCaptainId = team.viceCaptainPlayerId,
            )
            updatedMembers = reconciled.starters.mapIndexed { idx, m ->
                TeamMemberEntity(playerId = m.playerId, isStarter = true, slotOrder = idx)
            } + reconciled.bench.mapIndexed { idx, m ->
                TeamMemberEntity(playerId = m.playerId, isStarter = false, slotOrder = reconciled.starters.size + idx)
            }
            nextCaptainId = reconciled.captainId
            nextViceCaptainId = reconciled.viceCaptainId
        }

        val startersCount = updatedMembers.count { it.isStarter }
        val benchCount = updatedMembers.count { !it.isStarter }

        db.withTransaction {
            teamDao.insertTeamMembers(updatedMembers)
            teamDao.upsertUserTeam(
                team.copy(
                    formationName = formation.name,
                    captainPlayerId = nextCaptainId,
                    viceCaptainPlayerId = nextViceCaptainId,
                    updatedAt = nowMillisProvider(),
                )
            )
        }
        syncCurrentUserScores()
        ActionResult.Success("Formation ${formation.displayName} appliquée ($startersCount titulaires, $benchCount remplaçants).")
    }

    override suspend fun setCaptain(playerId: String): ActionResult = withContext(Dispatchers.IO) {
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val members = teamDao.getTeamMembersOnce()
        val member = members.firstOrNull { it.playerId == playerId }
            ?: return@withContext ActionResult.Error("Ce joueur n'est pas dans votre équipe.")
        if (!member.isStarter) {
            return@withContext ActionResult.Error("Seul un joueur titulaire peut être capitaine.")
        }
        val player = playerDao.getPlayerById(playerId)
            ?: return@withContext ActionResult.Error("Joueur introuvable.")
        val currentCaptain = playerDao.getPlayerById(team.captainPlayerId)
        val clubLocks = currentClubLocks()

        val incomingLock = ClubMatchLockEngine.getLockInfo(clubLocks, player.clubCode)
        if (incomingLock?.isLocked == true) {
            return@withContext ActionResult.Error(
                incomingLock.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(player.clubCode, null, null, false)
            )
        }
        if (currentCaptain != null && currentCaptain.id != playerId) {
            val oldCapLock = ClubMatchLockEngine.getLockInfo(clubLocks, currentCaptain.clubCode)
            if (oldCapLock?.isLocked == true) {
                return@withContext ActionResult.Error(
                    "Impossible de retirer le brassard de ${currentCaptain.shortName} : ${oldCapLock.reasonFr ?: "${currentCaptain.clubCode} est verrouillé."}"
                )
            }
        }

        val newViceId = if (team.viceCaptainPlayerId == playerId) {
            team.captainPlayerId.takeIf { id ->
                id != playerId && members.any { it.playerId == id && it.isStarter }
            } ?: members.firstOrNull { it.isStarter && it.playerId != playerId }?.playerId
                ?: team.viceCaptainPlayerId
        } else {
            team.viceCaptainPlayerId
        }
        teamDao.upsertUserTeam(
            team.copy(
                captainPlayerId = playerId,
                viceCaptainPlayerId = newViceId,
                updatedAt = nowMillisProvider(),
            )
        )
        syncCurrentUserScores()
        ActionResult.Success("${player.name} est maintenant capitaine (points x2).")
    }

    override suspend fun setViceCaptain(playerId: String): ActionResult = withContext(Dispatchers.IO) {
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val members = teamDao.getTeamMembersOnce()
        val member = members.firstOrNull { it.playerId == playerId }
            ?: return@withContext ActionResult.Error("Ce joueur n'est pas dans votre équipe.")
        if (!member.isStarter) {
            return@withContext ActionResult.Error("Seul un joueur titulaire peut être vice-capitaine.")
        }
        if (playerId == team.captainPlayerId) {
            return@withContext ActionResult.Error("Ce joueur est déjà capitaine.")
        }
        val player = playerDao.getPlayerById(playerId)
            ?: return@withContext ActionResult.Error("Joueur introuvable.")
        val currentVice = playerDao.getPlayerById(team.viceCaptainPlayerId)
        val clubLocks = currentClubLocks()

        val incomingLock = ClubMatchLockEngine.getLockInfo(clubLocks, player.clubCode)
        if (incomingLock?.isLocked == true) {
            return@withContext ActionResult.Error(
                incomingLock.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(player.clubCode, null, null, false)
            )
        }
        if (currentVice != null && currentVice.id != playerId) {
            val oldViceLock = ClubMatchLockEngine.getLockInfo(clubLocks, currentVice.clubCode)
            if (oldViceLock?.isLocked == true) {
                return@withContext ActionResult.Error(
                    "Impossible de retirer le vice-capitanat de ${currentVice.shortName} : ${oldViceLock.reasonFr ?: "${currentVice.clubCode} est verrouillé."}"
                )
            }
        }

        teamDao.upsertUserTeam(
            team.copy(
                viceCaptainPlayerId = playerId,
                updatedAt = nowMillisProvider(),
            )
        )
        syncCurrentUserScores()
        ActionResult.Success("${player.name} est maintenant vice-capitaine.")
    }

    override suspend fun swapStarterAndBench(playerAId: String, playerBId: String): ActionResult = withContext(Dispatchers.IO) {
        if (playerAId == playerBId) return@withContext ActionResult.Error("Sélectionnez deux joueurs différents.")
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val members = teamDao.getTeamMembersOnce().toMutableList()
        val indexA = members.indexOfFirst { it.playerId == playerAId }
        val indexB = members.indexOfFirst { it.playerId == playerBId }
        if (indexA == -1 || indexB == -1) return@withContext ActionResult.Error("Joueurs introuvables dans l'effectif.")

        val mA = members[indexA]
        val mB = members[indexB]
        val pA = playerDao.getPlayerById(playerAId) ?: return@withContext ActionResult.Error("Joueur introuvable.")
        val pB = playerDao.getPlayerById(playerBId) ?: return@withContext ActionResult.Error("Joueur introuvable.")

        if (mA.isStarter == mB.isStarter) {
            return@withContext ActionResult.Error("Choisissez un titulaire et un remplaçant.")
        }
        if (Position.fromName(pA.position) != Position.fromName(pB.position)) {
            return@withContext ActionResult.Error("Pour conserver la formation, échangez deux joueurs du même poste (${Position.fromName(pA.position).labelFr}).")
        }

        val clubLocks = currentClubLocks()
        val lockA = ClubMatchLockEngine.getLockInfo(clubLocks, pA.clubCode)
        if (lockA?.isLocked == true) {
            return@withContext ActionResult.Error(
                lockA.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(pA.clubCode, null, null, false)
            )
        }
        val lockB = ClubMatchLockEngine.getLockInfo(clubLocks, pB.clubCode)
        if (lockB?.isLocked == true) {
            return@withContext ActionResult.Error(
                lockB.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(pB.clubCode, null, null, false)
            )
        }

        members[indexA] = mA.copy(isStarter = mB.isStarter, slotOrder = mB.slotOrder)
        members[indexB] = mB.copy(isStarter = mA.isStarter, slotOrder = mA.slotOrder)

        val newCaptainId = when (team.captainPlayerId) {
            playerAId -> if (members[indexA].isStarter) playerAId else playerBId
            playerBId -> if (members[indexB].isStarter) playerBId else playerAId
            else -> team.captainPlayerId
        }
        val newViceCaptainId = when (team.viceCaptainPlayerId) {
            playerAId -> if (members[indexA].isStarter) playerAId else playerBId
            playerBId -> if (members[indexB].isStarter) playerBId else playerAId
            else -> team.viceCaptainPlayerId
        }.let { vice ->
            if (vice == newCaptainId) {
                members.firstOrNull { it.isStarter && it.playerId != newCaptainId }?.playerId ?: vice
            } else {
                vice
            }
        }
        db.withTransaction {
            teamDao.insertTeamMembers(listOf(members[indexA], members[indexB]))
            teamDao.upsertUserTeam(
                team.copy(
                    captainPlayerId = newCaptainId,
                    viceCaptainPlayerId = newViceCaptainId,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        syncCurrentUserScores()
        ActionResult.Success("Remplacement effectué : ${pA.shortName} ⇄ ${pB.shortName}")
    }

    override suspend fun executeTransfer(outPlayerId: String, inPlayerId: String): ActionResult = withContext(Dispatchers.IO) {
        if (outPlayerId == inPlayerId) {
            return@withContext ActionResult.Error("Veuillez sélectionner un joueur différent.")
        }
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val members = teamDao.getTeamMembersOnce()
        val outMember = members.firstOrNull { it.playerId == outPlayerId }
            ?: return@withContext ActionResult.Error("Le joueur sortant n'est pas dans votre équipe.")
        if (members.any { it.playerId == inPlayerId }) {
            return@withContext ActionResult.Error("Ce joueur est déjà dans votre équipe.")
        }
        val outPlayer = playerDao.getPlayerById(outPlayerId)
            ?: return@withContext ActionResult.Error("Joueur sortant introuvable.")
        val inPlayer = playerDao.getPlayerById(inPlayerId)
            ?: return@withContext ActionResult.Error("Joueur entrant introuvable.")

        if (Position.fromName(outPlayer.position) != Position.fromName(inPlayer.position)) {
            return@withContext ActionResult.Error("Le transfert doit respecter le poste (${Position.fromName(outPlayer.position).labelFr}).")
        }

        val clubLocks = currentClubLocks()
        val outLock = ClubMatchLockEngine.getLockInfo(clubLocks, outPlayer.clubCode)
        if (outLock?.isLocked == true) {
            return@withContext ActionResult.Error(
                outLock.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(outPlayer.clubCode, null, null, false)
            )
        }
        val inLock = ClubMatchLockEngine.getLockInfo(clubLocks, inPlayer.clubCode)
        if (inLock?.isLocked == true) {
            return@withContext ActionResult.Error(
                inLock.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(inPlayer.clubCode, null, null, false)
            )
        }

        // Enforce strict max 3 players per real-life club across the entire squad (starters + bench)
        val playersMap = playerDao.getAllPlayersOnce().associateBy { it.id }
        val remainingSquadClubCodes = members
            .filter { it.playerId != outPlayerId }
            .mapNotNull { playersMap[it.playerId]?.clubCode }
        if (SquadRules.wouldExceedClubLimit(remainingSquadClubCodes, inPlayer.clubCode)) {
            return@withContext ActionResult.Error(SquadRules.MAX_CLUB_ERROR_MESSAGE)
        }

        val officialOutPrice = if (SampleDataProvider.officialPricesById.containsKey(outPlayer.id)) {
            SampleDataProvider.officialPriceFor(outPlayer.id)
        } else {
            outPlayer.priceTnd
        }
        val officialInPrice = if (SampleDataProvider.officialPricesById.containsKey(inPlayer.id)) {
            SampleDataProvider.officialPriceFor(inPlayer.id)
        } else {
            inPlayer.priceTnd
        }

        val currentSpent = members.sumOf { m ->
            if (SampleDataProvider.officialPricesById.containsKey(m.playerId)) {
                SampleDataProvider.officialPriceFor(m.playerId) ?: 0L
            } else {
                playersMap[m.playerId]?.priceTnd ?: 0L
            }
        }
        val newSpent = currentSpent - (officialOutPrice ?: 0L) + (officialInPrice ?: 0L)
        if (newSpent > team.budgetTotalTnd) {
            val missing = newSpent - team.budgetTotalTnd
            return@withContext ActionResult.Error("Budget insuffisant : il manque ${BudgetFormatter.formatCompactTnd(missing)}.")
        }

        val priceDelta = if (officialInPrice != null && officialOutPrice != null) {
            officialInPrice - officialOutPrice
        } else {
            null
        }

        val newCaptainId = if (team.captainPlayerId == outPlayerId) inPlayerId else team.captainPlayerId
        val newViceCaptainId = if (team.viceCaptainPlayerId == outPlayerId) {
            inPlayerId.takeIf { it != newCaptainId } ?: team.viceCaptainPlayerId
        } else {
            team.viceCaptainPlayerId
        }
        val newFreeTransfers = (team.freeTransfersRemaining - 1).coerceAtLeast(0)
        db.withTransaction {
            teamDao.removeTeamMember(outPlayerId)
            teamDao.upsertTeamMember(
                TeamMemberEntity(
                    playerId = inPlayerId,
                    isStarter = outMember.isStarter,
                    slotOrder = outMember.slotOrder,
                )
            )
            teamDao.insertTransferLog(
                TransferLogEntity(
                    outPlayerId = outPlayer.id,
                    outPlayerName = outPlayer.name,
                    inPlayerId = inPlayer.id,
                    inPlayerName = inPlayer.name,
                    priceDeltaTnd = priceDelta,
                    matchweekNumber = 3,
                    timestamp = System.currentTimeMillis(),
                )
            )
            teamDao.upsertUserTeam(
                team.copy(
                    captainPlayerId = newCaptainId,
                    viceCaptainPlayerId = newViceCaptainId,
                    freeTransfersRemaining = newFreeTransfers,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        syncCurrentUserScores()
        ActionResult.Success("Transfert validé : ${outPlayer.shortName} → ${inPlayer.shortName}")
    }

    override suspend fun createPrivateLeague(name: String): ActionResult = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.length < 3) {
            return@withContext ActionResult.Error("Le nom de la ligue doit contenir au moins 3 caractères.")
        }
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val code = generateInviteCode()
        val scores = computeUserScores()
        val leagueId = leagueDao.insertLeague(
            PrivateLeagueEntity(
                name = trimmed,
                inviteCode = code,
                adminName = team.managerName,
                createdAt = System.currentTimeMillis(),
            )
        )
        leagueDao.insertLeagueMember(
            LeagueMemberEntity(
                leagueId = leagueId,
                managerName = team.managerName,
                teamName = team.teamName,
                weeklyPoints = scores.second,
                totalPoints = scores.first,
                isCurrentUser = true,
            )
        )
        ActionResult.Success("Ligue « $trimmed » créée ! Code : $code")
    }

    override suspend fun joinLeagueByCode(inviteCode: String): ActionResult = withContext(Dispatchers.IO) {
        val clean = inviteCode.trim().uppercase()
        if (clean.length < 4) {
            return@withContext ActionResult.Error("Veuillez saisir un code d'invitation valide.")
        }
        val existing = leagueDao.findLeagueByCode(clean)
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val scores = computeUserScores()

        if (existing != null) {
            val members = leagueDao.getMembersForLeague(existing.id)
            if (members.any { it.isCurrentUser }) {
                return@withContext ActionResult.Error("Vous êtes déjà membre de « ${existing.name} ».")
            }
            leagueDao.insertLeagueMember(
                LeagueMemberEntity(
                    leagueId = existing.id,
                    managerName = team.managerName,
                    teamName = team.teamName,
                    weeklyPoints = scores.second,
                    totalPoints = scores.first,
                    isCurrentUser = true,
                )
            )
            return@withContext ActionResult.Success("Vous avez rejoint « ${existing.name} ».")
        }

        val newLeagueName = "Ligue ($clean)"
        val newLeagueId = leagueDao.insertLeague(
            PrivateLeagueEntity(
                name = newLeagueName,
                inviteCode = clean,
                adminName = "Ami (À vérifier)",
                createdAt = System.currentTimeMillis(),
            )
        )
        leagueDao.insertLeagueMember(
            LeagueMemberEntity(
                leagueId = newLeagueId,
                managerName = team.managerName,
                teamName = team.teamName,
                weeklyPoints = scores.second,
                totalPoints = scores.first,
                isCurrentUser = true,
            )
        )
        ActionResult.Success("Ligue « $newLeagueName » créée/rejointe !")
    }

    override suspend fun resetDemoTeam(): ActionResult = withContext(Dispatchers.IO) {
        teamDao.clearTeamMembers()
        teamDao.clearTransferLogs()
        teamDao.upsertUserTeam(SampleDataProvider.defaultUserTeam.copy(updatedAt = System.currentTimeMillis()))
        teamDao.insertTeamMembers(SampleDataProvider.defaultTeamMembers)
        syncCurrentUserScores()
        ActionResult.Success("Équipe de départ réinitialisée (15 joueurs).")
    }

    private suspend fun computeUserScores(): Pair<Int, Int> {
        val team = teamDao.getUserTeamOnce() ?: return 0 to 0
        val members = teamDao.getTeamMembersOnce()
        val playersMap = playerDao.getAllPlayersOnce().associateBy { it.id }

        val starters = members.filter { it.isStarter }
        val total = starters.sumOf { m ->
            val p = playersMap[m.playerId] ?: return@sumOf 0
            val multiplier = if (m.playerId == team.captainPlayerId) 2 else 1
            (p.fantasyPoints ?: 0) * multiplier
        }
        val weekly = starters.sumOf { m ->
            val p = playersMap[m.playerId] ?: return@sumOf 0
            val multiplier = if (m.playerId == team.captainPlayerId) 2 else 1
            (p.lastWeekPoints ?: 0) * multiplier
        }
        return total to weekly
    }

    private suspend fun syncCurrentUserScores() {
        val team = teamDao.getUserTeamOnce() ?: return
        val (total, weekly) = computeUserScores()
        leagueDao.syncCurrentUserInLeagues(team.teamName, total, weekly)
        leagueDao.syncCurrentUserInLeaderboard(team.teamName, total, weekly)
    }

    override suspend fun syncLiveFixtures(
        onGoalScored: (GoalAlertEvent) -> Unit,
    ): SyncLiveResult = withContext(Dispatchers.IO) {
        val primaryResult = LiveLeagueApiService.fetchSeasonFixtures()
        val fetched: List<com.example.data.live.ApiFixtureSnapshot>
        val fallbackUnavailable: LiveFetchResult.Unavailable?

        when (primaryResult) {
            is LiveFetchResult.Success -> {
                fetched = primaryResult.data
                fallbackUnavailable = null
            }
            is LiveFetchResult.Unavailable -> {
                // Tente une récupération sans clé des scores finaux réels via TheSportsDB
                val finishedOnly = LiveLeagueApiService.fetchTheSportsDbFinishedFixtures()
                if (finishedOnly.isEmpty()) {
                    return@withContext SyncLiveResult.Unavailable(
                        reasonFr = primaryResult.reasonFr,
                        isUnconfigured = primaryResult.isUnconfigured,
                    )
                }
                fetched = finishedOnly
                fallbackUnavailable = primaryResult
            }
        }

        val storedFixtures = matchweekDao.getFixturesOnce()
        val fixturesByPair = storedFixtures.associateBy { "${it.homeCode}__${it.awayCode}" }
        val touchedMatchweeks = mutableSetOf<Int>()
        val playersSnapshot = playerDao.getAllPlayersOnce().toMutableList()

        var liveCount = 0
        var updatedCount = 0
        var goalsDetected = 0
        var anyStatsChanged = false

        for (apiFx in fetched) {
            if (apiFx.isLive) liveCount += 1
            val local = fixturesByPair["${apiFx.homeCode}__${apiFx.awayCode}"] ?: continue

            val newHome = apiFx.homeScore
            val newAway = apiFx.awayScore
            val oldHome = local.homeScore
            val oldAway = local.awayScore

            val homeScored = newHome != null && ((oldHome == null && newHome > 0 && apiFx.isLive) || (oldHome != null && newHome > oldHome))
            val awayScored = newAway != null && ((oldAway == null && newAway > 0 && apiFx.isLive) || (oldAway != null && newAway > oldAway))
            val hasGoalsWithoutSummary = (newHome ?: 0) + (newAway ?: 0) > 0 &&
                (local.performancesSummary.contains("À confirmer") || local.performancesSummary.contains("Phase retour"))

            val scoreChanged = newHome != oldHome || newAway != oldAway
            val statusChanged = apiFx.statusLabel != local.statusLabel
            val stadiumToSave = if (local.stadiumName == Season2026Fixtures.TO_CONFIRM && !apiFx.stadiumName.isNullOrBlank()) {
                apiFx.stadiumName
            } else {
                local.stadiumName
            }

            if (!scoreChanged && !statusChanged && stadiumToSave == local.stadiumName && !hasGoalsWithoutSummary) continue

            var summaryToSave = local.performancesSummary
            val shouldFetchEvents = apiFx.apiFixtureId > 0L && (
                homeScored ||
                    awayScored ||
                    hasGoalsWithoutSummary ||
                    (apiFx.isLive && ((newHome ?: 0) + (newAway ?: 0) > 0)) ||
                    (apiFx.isFinished && !local.statusLabel.equals("Terminé", ignoreCase = true))
                )

            if (shouldFetchEvents) {
                val events = LiveLeagueApiService.fetchFixtureEvents(apiFx.apiFixtureId)
                FantasyScoringEngine.formatEventsSummary(events)?.let { summaryToSave = it }

                // Déduplication persistante en base Room : chaque événement (but, passe, carton) n'est traité qu'une seule fois
                val nowMs = System.currentTimeMillis()
                val newGoalEvents = mutableListOf<com.example.data.live.ApiFixtureEvent>()

                for (ev in events) {
                    val eventKey = FantasyScoringEngine.buildEventKey(apiFx.apiFixtureId, ev)
                    val updates = FantasyScoringEngine.computeSingleEventUpdates(playersSnapshot, ev)
                    val pointsTotalForEvent = updates.sumOf { it.pointsDelta }

                    val insertedRowId = processedEventDao.insertIgnore(
                        ProcessedMatchEventEntity(
                            eventKey = eventKey,
                            fixtureId = local.id,
                            eventType = ev.type,
                            teamCode = ev.teamCode,
                            playerName = ev.playerName,
                            assistName = ev.assistName,
                            minuteLabel = ev.minuteLabel,
                            pointsAwarded = pointsTotalForEvent,
                            recordedAt = nowMs,
                        )
                    )
                    if (insertedRowId == -1L) continue // Événement déjà enregistré → aucun doublon de but ou de points

                    if (ev.type.equals("Goal", ignoreCase = true) && (homeScored || awayScored || apiFx.isLive)) {
                        newGoalEvents += ev
                    }

                    updates.forEach { u ->
                        val idx = playersSnapshot.indexOfFirst { it.id == u.playerId }
                        if (idx >= 0) {
                            val current = playersSnapshot[idx]
                            val newTotal = (current.fantasyPoints ?: 0) + u.pointsDelta
                            val newWeekly = (current.lastWeekPoints ?: 0) + u.pointsDelta
                            val newGoals = (current.goals ?: 0) + u.goalsDelta
                            val newAssists = (current.assists ?: 0) + u.assistsDelta
                            val newYellows = (current.yellowCards ?: 0) + u.yellowCardsDelta
                            val newCleanSheets = (current.cleanSheets ?: 0) + u.cleanSheetsDelta
                            playerDao.updatePlayerStats(
                                playerId = current.id,
                                fantasyPoints = newTotal,
                                lastWeekPoints = newWeekly,
                                goals = newGoals,
                                assists = newAssists,
                                yellowCards = newYellows,
                                cleanSheets = newCleanSheets,
                            )
                            playersSnapshot[idx] = current.copy(
                                fantasyPoints = newTotal,
                                lastWeekPoints = newWeekly,
                                goals = newGoals,
                                assists = newAssists,
                                yellowCards = newYellows,
                                cleanSheets = newCleanSheets,
                            )
                            anyStatsChanged = true
                        }
                    }
                }

                // Déclenche une notification unique par nouveau but détecté (avec buteur et passeur si disponibles)
                if ((homeScored || awayScored) && newHome != null && newAway != null) {
                    val latestNewGoal = newGoalEvents.lastOrNull()
                    val scoringCode = latestNewGoal?.teamCode ?: if (homeScored) local.homeCode else local.awayCode
                    val scoringClubName = when (scoringCode) {
                        local.homeCode -> local.homeClub
                        local.awayCode -> local.awayClub
                        else -> if (homeScored) local.homeClub else local.awayClub
                    }
                    goalsDetected += 1
                    onGoalScored(
                        GoalAlertEvent(
                            fixtureId = local.id,
                            matchweekNumber = local.matchweekNumber,
                            scoringClubName = scoringClubName,
                            homeClub = local.homeClub,
                            awayClub = local.awayClub,
                            homeScore = newHome,
                            awayScore = newAway,
                            scorerName = latestNewGoal?.playerName,
                            assistName = latestNewGoal?.assistName,
                            minuteLabel = latestNewGoal?.minuteLabel ?: apiFx.elapsedMinute?.let { "$it'" },
                        )
                    )
                }

                // Bonus clean sheet dédupliqué à la fin du match
                val cleanSheetCode = when {
                    apiFx.isFinished && newAway == 0 && newHome != null -> local.homeCode
                    apiFx.isFinished && newHome == 0 && newAway != null -> local.awayCode
                    else -> null
                }
                if (cleanSheetCode != null) {
                    val csKey = FantasyScoringEngine.buildCleanSheetKey(apiFx.apiFixtureId, cleanSheetCode)
                    val csInserted = processedEventDao.insertIgnore(
                        ProcessedMatchEventEntity(
                            eventKey = csKey,
                            fixtureId = local.id,
                            eventType = "CleanSheet",
                            teamCode = cleanSheetCode,
                            playerName = null,
                            assistName = null,
                            minuteLabel = "FT",
                            pointsAwarded = 0,
                            recordedAt = nowMs,
                        )
                    )
                    if (csInserted != -1L) {
                        // Applique le clean sheet aux joueurs du club ayant déjà été mis à jour dans ce match
                        val clubPlayersWithMatchStats = playersSnapshot.filter {
                            it.clubCode == cleanSheetCode && it.fantasyPoints != null
                        }
                        clubPlayersWithMatchStats.forEach { current ->
                            val csPts = FantasyScoringEngine.cleanSheetPointsFor(Position.fromName(current.position))
                            if (csPts > 0) {
                                val newTotal = (current.fantasyPoints ?: 0) + csPts
                                val newWeekly = (current.lastWeekPoints ?: 0) + csPts
                                val newCs = (current.cleanSheets ?: 0) + 1
                                playerDao.updatePlayerStats(
                                    playerId = current.id,
                                    fantasyPoints = newTotal,
                                    lastWeekPoints = newWeekly,
                                    goals = current.goals ?: 0,
                                    assists = current.assists ?: 0,
                                    yellowCards = current.yellowCards ?: 0,
                                    cleanSheets = newCs,
                                )
                                val idx = playersSnapshot.indexOfFirst { it.id == current.id }
                                if (idx >= 0) {
                                    playersSnapshot[idx] = current.copy(
                                        fantasyPoints = newTotal,
                                        lastWeekPoints = newWeekly,
                                        cleanSheets = newCs,
                                    )
                                }
                                anyStatsChanged = true
                            }
                        }
                    }
                }
            }

            if (scoreChanged || statusChanged || stadiumToSave != local.stadiumName || summaryToSave != local.performancesSummary) {
                matchweekDao.updateFixtureLiveState(
                    fixtureId = local.id,
                    homeScore = newHome,
                    awayScore = newAway,
                    statusLabel = apiFx.statusLabel,
                    stadiumName = stadiumToSave,
                    performancesSummary = summaryToSave,
                )
                touchedMatchweeks.add(local.matchweekNumber)
                updatedCount += 1
            }
        }

        if (touchedMatchweeks.isNotEmpty()) {
            val refreshed = matchweekDao.getFixturesOnce()
            touchedMatchweeks.forEach { mw ->
                val mwFixtures = refreshed.filter { it.matchweekNumber == mw }
                val newMwStatus = when {
                    mwFixtures.any { it.statusLabel.startsWith("LIVE") || it.statusLabel.startsWith("En direct") } -> "EN_COURS"
                    mwFixtures.isNotEmpty() && mwFixtures.all { it.statusLabel == "Terminé" } -> "TERMINEE"
                    else -> "A_VENIR"
                }
                matchweekDao.updateMatchweekStatus(mw, newMwStatus)
            }
        }

        if (anyStatsChanged) {
            syncCurrentUserScores()
        }

        if (fallbackUnavailable != null) {
            SyncLiveResult.Unavailable(
                reasonFr = "Scores finaux vérifiés via TheSportsDB • Direct & buteurs : configurez API_FOOTBALL_KEY.",
                isUnconfigured = fallbackUnavailable.isUnconfigured,
            )
        } else {
            SyncLiveResult.Updated(
                liveMatchesCount = liveCount,
                updatedFixturesCount = updatedCount,
                goalsDetectedCount = goalsDetected,
            )
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "TN$suffix"
    }
}
