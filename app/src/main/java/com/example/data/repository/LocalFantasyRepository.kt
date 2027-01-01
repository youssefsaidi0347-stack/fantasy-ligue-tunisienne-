package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.live.FantasyScoringEngine
import com.example.data.live.LiveFetchResult
import com.example.data.live.LiveLeagueApiService
import com.example.data.local.ClubEntity
import com.example.data.local.CoachEntity
import com.example.data.local.CoachesSeedData
import com.example.data.local.FantasyDatabase
import com.example.data.local.FixtureEntity
import com.example.data.local.LeagueMemberEntity
import com.example.data.local.LeaderboardEntryEntity
import com.example.data.local.MatchweekEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.PlayerMatchweekHistoryEntity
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
import com.example.data.model.CoachRules
import com.example.data.model.CoachStatus
import com.example.data.model.Formation
import com.example.data.model.FormationEngine
import com.example.data.model.FormationLockResolution
import com.example.data.model.MatchweekHistoryStatus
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
    private val coachDao = db.coachDao()
    private val playerHistoryDao = db.playerHistoryDao()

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
    override val coaches: Flow<List<CoachEntity>> = coachDao.observeAllCoaches()
    override val playerHistory: Flow<List<PlayerMatchweekHistoryEntity>> = playerHistoryDao.observeAllHistory()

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
        if (coachDao.countCoaches() < CoachesSeedData.SEED_COACHES.size) {
            val fixturesSnapshot = matchweekDao.getFixturesOnce().ifEmpty { SampleDataProvider.fixtures }
            coachDao.insertAllIgnore(
                CoachesSeedData.buildSeedEntities(
                    clubs = SampleDataProvider.allClubEntities,
                    fixtures = fixturesSnapshot,
                    nowMillis = nowMillisProvider(),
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
        val activeCoachPrice = team.coachId?.let { coachDao.getCoachById(it)?.priceTnd } ?: 0L
        val newSpent = currentSpent - (officialOutPrice ?: 0L) + (officialInPrice ?: 0L) + activeCoachPrice
        if (newSpent > team.budgetTotalTnd) {
            val missing = newSpent - team.budgetTotalTnd
            return@withContext ActionResult.Error("Budget insuffisant (entraîneur inclus) : il manque ${BudgetFormatter.formatCompactTnd(missing)}.")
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
        val activeMatchweek = matchweekDao.getMatchweeksOnce()
            .firstOrNull { it.status == "EN_COURS" || it.status == "A_VENIR" }
            ?.number
            ?.coerceAtLeast(FantasyScoringEngine.FANTASY_START_MATCHWEEK)
            ?: FantasyScoringEngine.FANTASY_START_MATCHWEEK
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
                    matchweekNumber = activeMatchweek,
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

    override suspend fun selectCoach(coachId: String?): ActionResult = withContext(Dispatchers.IO) {
        val team = teamDao.getUserTeamOnce() ?: return@withContext ActionResult.Error("Équipe introuvable.")
        val currentCoach = team.coachId?.let { coachDao.getCoachById(it) }
        if (currentCoach != null && currentCoach.id == coachId) {
            return@withContext ActionResult.Error("${currentCoach.name} est déjà votre entraîneur.")
        }

        val clubLocks = currentClubLocks()
        if (currentCoach != null) {
            val curLock = ClubMatchLockEngine.getLockInfo(clubLocks, currentCoach.clubCode)
            if (curLock?.isLocked == true) {
                return@withContext ActionResult.Error(
                    curLock.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(currentCoach.clubCode, null, null, false)
                )
            }
        }

        if (coachId == null) {
            teamDao.updateCoachId(null, nowMillisProvider())
            return@withContext ActionResult.Success("Entraîneur retiré de votre équipe (local).")
        }

        val nextCoach = coachDao.getCoachById(coachId)
            ?: return@withContext ActionResult.Error("Entraîneur introuvable.")
        val nextLock = ClubMatchLockEngine.getLockInfo(clubLocks, nextCoach.clubCode)
        if (nextLock?.isLocked == true) {
            return@withContext ActionResult.Error(
                nextLock.reasonFr ?: ClubMatchLockEngine.buildLockedMessage(nextCoach.clubCode, null, null, false)
            )
        }

        // L'entraîneur est TOTALEMENT EXCLU du quota max 3 joueurs/club, mais respecte le budget 100 M TND
        val members = teamDao.getTeamMembersOnce()
        val playersMap = playerDao.getAllPlayersOnce().associateBy { it.id }
        val squadSpent = members.sumOf { m ->
            if (SampleDataProvider.officialPricesById.containsKey(m.playerId)) {
                SampleDataProvider.officialPriceFor(m.playerId) ?: 0L
            } else {
                playersMap[m.playerId]?.priceTnd ?: 0L
            }
        }
        if (squadSpent + nextCoach.priceTnd > team.budgetTotalTnd) {
            val missing = squadSpent + nextCoach.priceTnd - team.budgetTotalTnd
            return@withContext ActionResult.Error(
                "Budget insuffisant (100 M TND max, entraîneur inclus) : il manque ${BudgetFormatter.formatCompactTnd(missing)}."
            )
        }

        val nextFreeTransfers = if (currentCoach != null) {
            (team.freeTransfersRemaining - 1).coerceAtLeast(0)
        } else {
            team.freeTransfersRemaining
        }
        teamDao.upsertUserTeam(
            team.copy(
                coachId = nextCoach.id,
                freeTransfersRemaining = nextFreeTransfers,
                updatedAt = nowMillisProvider(),
            )
        )
        ActionResult.Success("Entraîneur sélectionné : ${nextCoach.name} (${nextCoach.clubCode}) — hors quota 3/club.")
    }

    override suspend fun saveCoachOverrideLocal(
        coachId: String,
        name: String,
        clubCode: String,
        priceTnd: Long,
        wins: Int,
        draws: Int,
        losses: Int,
        statusNote: String,
    ): ActionResult = withContext(Dispatchers.IO) {
        val validationError = CoachRules.validateCoachOverride(name, priceTnd)
        if (validationError != null) return@withContext ActionResult.Error(validationError)
        val existing = coachDao.getCoachById(coachId)
            ?: return@withContext ActionResult.Error("Entraîneur introuvable.")
        val targetClub = SampleDataProvider.allClubEntities.firstOrNull { it.code == clubCode }
        val updated = existing.copy(
            name = name.trim(),
            clubCode = targetClub?.code ?: existing.clubCode,
            clubName = targetClub?.name ?: existing.clubName,
            clubColorHex = targetClub?.primaryColorHex ?: existing.clubColorHex,
            priceTnd = priceTnd,
            wins = wins.coerceAtLeast(0),
            draws = draws.coerceAtLeast(0),
            losses = losses.coerceAtLeast(0),
            status = CoachStatus.VERIFIED.name,
            statusNote = statusNote.trim().ifBlank { existing.statusNote },
            updatedAt = nowMillisProvider(),
        )
        coachDao.upsertCoach(updated)
        ActionResult.Success("Entraîneur mis à jour en local : ${updated.name}")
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

            val mwNumber = apiFx.matchweekNumber ?: local.matchweekNumber
            val canScoreFantasyMw = mwNumber >= FantasyScoringEngine.FANTASY_START_MATCHWEEK
            val logicalMatchKey = FantasyScoringEngine.buildLogicalMatchKey(
                matchweekNumber = mwNumber,
                homeCode = local.homeCode,
                awayCode = local.awayCode,
            )
            val lineupConfirmedKey = FantasyScoringEngine.buildLineupConfirmedKey(logicalMatchKey)
            val existingKeysAll = if (canScoreFantasyMw && apiFx.isFinished && newHome != null && newAway != null && apiFx.apiFixtureId > 0L) {
                processedEventDao.getKeysForFixture(local.id).toMutableSet()
            } else {
                null
            }
            val needsLineupConfirm = existingKeysAll != null && !existingKeysAll.contains(lineupConfirmedKey)

            if (!scoreChanged && !statusChanged && stadiumToSave == local.stadiumName && !hasGoalsWithoutSummary && !needsLineupConfirm) continue

            var summaryToSave = local.performancesSummary
            val shouldFetchEvents = apiFx.apiFixtureId > 0L && (
                homeScored ||
                    awayScored ||
                    hasGoalsWithoutSummary ||
                    needsLineupConfirm ||
                    (apiFx.isLive && ((newHome ?: 0) + (newAway ?: 0) > 0)) ||
                    (apiFx.isFinished && !local.statusLabel.equals("Terminé", ignoreCase = true))
                )

            if (shouldFetchEvents) {
                val events = LiveLeagueApiService.fetchFixtureEvents(apiFx.apiFixtureId)
                FantasyScoringEngine.formatEventsSummary(events)?.let { summaryToSave = it }

                if (canScoreFantasyMw) {
                    val nowMs = System.currentTimeMillis()
                    val existingKeys = existingKeysAll ?: processedEventDao.getKeysForFixture(local.id).toMutableSet()
                    val dedupeResult = FantasyScoringEngine.computeFixtureEventsWithDedupe(
                        players = playersSnapshot,
                        events = events,
                        apiFixtureId = apiFx.apiFixtureId,
                        logicalMatchKey = logicalMatchKey,
                        existingProcessedKeys = existingKeys,
                    )

                    val acceptedGoalEvents = mutableListOf<com.example.data.live.ApiFixtureEvent>()
                    val acceptedKeyStrings = mutableSetOf<String>()
                    for ((eventKey, ev) in dedupeResult.newEventKeys) {
                        val insertedRowId = processedEventDao.insertIgnore(
                            ProcessedMatchEventEntity(
                                eventKey = eventKey,
                                fixtureId = local.id,
                                eventType = ev.type,
                                teamCode = ev.teamCode,
                                playerName = ev.playerName,
                                assistName = ev.assistName,
                                minuteLabel = ev.minuteLabel,
                                pointsAwarded = 0,
                                recordedAt = nowMs,
                            )
                        )
                        if (insertedRowId != -1L) {
                            acceptedKeyStrings += eventKey
                            if (ev.type.equals("Goal", ignoreCase = true) && (homeScored || awayScored || apiFx.isLive)) {
                                acceptedGoalEvents += ev
                            }
                        }
                    }

                    // Recompute only for newly persisted events (prevents duplicate points across fixture ID changes)
                    val keysBeforeApply = (existingKeys - dedupeResult.newEventKeys.map { it.first }.toSet()).toMutableSet()
                    val freshEvents = dedupeResult.newEventKeys.filter { it.first in acceptedKeyStrings }.map { it.second }
                    val appliedResult = if (freshEvents.isNotEmpty()) {
                        FantasyScoringEngine.computeFixtureEventsWithDedupe(
                            players = playersSnapshot,
                            events = freshEvents,
                            apiFixtureId = apiFx.apiFixtureId,
                            logicalMatchKey = logicalMatchKey,
                            existingProcessedKeys = keysBeforeApply,
                        )
                    } else null

                    suspend fun recordPlayerHistoryDelta(
                        playerId: String,
                        pointsDelta: Int,
                        goalsDelta: Int = 0,
                        assistsDelta: Int = 0,
                        yellowDelta: Int = 0,
                        redDelta: Int = 0,
                        cleanSheet: Boolean = false,
                        teamWinBonus: Boolean = false,
                        source: String,
                    ) {
                        if (mwNumber < FantasyScoringEngine.FANTASY_START_MATCHWEEK) return
                        val prev = playerHistoryDao.getEntryOnce(playerId, mwNumber)
                        playerHistoryDao.upsertEntry(
                            PlayerMatchweekHistoryEntity(
                                playerId = playerId,
                                matchweek = mwNumber,
                                points = (prev?.points ?: 0) + pointsDelta,
                                status = MatchweekHistoryStatus.VERIFIED.name,
                                goals = (prev?.goals ?: 0) + goalsDelta,
                                assists = (prev?.assists ?: 0) + assistsDelta,
                                yellowCards = (prev?.yellowCards ?: 0) + yellowDelta,
                                redCards = (prev?.redCards ?: 0) + redDelta,
                                cleanSheet = (prev?.cleanSheet == true) || cleanSheet,
                                teamWinBonus = (prev?.teamWinBonus == true) || teamWinBonus,
                                source = source,
                                updatedAt = nowMs,
                            )
                        )
                    }

                    appliedResult?.deltas?.forEach { u ->
                        val idx = playersSnapshot.indexOfFirst { it.id == u.playerId }
                        if (idx >= 0) {
                            val current = playersSnapshot[idx]
                            val newTotal = (current.fantasyPoints ?: 0) + u.pointsDelta
                            val newWeekly = (current.lastWeekPoints ?: 0) + u.pointsDelta
                            val newGoals = (current.goals ?: 0) + u.goalsDelta
                            val newAssists = (current.assists ?: 0) + u.assistsDelta
                            val newYellows = (current.yellowCards ?: 0) + u.yellowCardsDelta
                            val newReds = (current.redCards ?: 0) + u.redCardsDelta
                            val newCleanSheets = (current.cleanSheets ?: 0) + u.cleanSheetsDelta
                            playerDao.updatePlayerStatsV5(
                                playerId = current.id,
                                fantasyPoints = newTotal,
                                lastWeekPoints = newWeekly,
                                goals = newGoals,
                                assists = newAssists,
                                yellowCards = newYellows,
                                redCards = newReds,
                                cleanSheets = newCleanSheets,
                            )
                            recordPlayerHistoryDelta(
                                playerId = current.id,
                                pointsDelta = u.pointsDelta,
                                goalsDelta = u.goalsDelta,
                                assistsDelta = u.assistsDelta,
                                yellowDelta = u.yellowCardsDelta,
                                redDelta = u.redCardsDelta,
                                source = "API-Football v3",
                            )
                            playersSnapshot[idx] = current.copy(
                                fantasyPoints = newTotal,
                                lastWeekPoints = newWeekly,
                                goals = newGoals,
                                assists = newAssists,
                                yellowCards = newYellows,
                                redCards = newReds,
                                cleanSheets = newCleanSheets,
                            )
                            anyStatsChanged = true
                        }
                    }

                    if ((homeScored || awayScored) && newHome != null && newAway != null) {
                        val latestNewGoal = acceptedGoalEvents.lastOrNull()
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

                    // Clean sheets & bonus victoire (+5) UNIQUEMENT si la participation réelle est confirmée par feuille de match
                    if (apiFx.isFinished && newHome != null && newAway != null) {
                        val cleanSheetClubs = buildList {
                            if (newAway == 0) add(local.homeCode)
                            if (newHome == 0) add(local.awayCode)
                        }
                        val winnerClubCode = when {
                            newHome > newAway -> local.homeCode
                            newAway > newHome -> local.awayCode
                            else -> null
                        }
                        val requiredClubs = (cleanSheetClubs + listOfNotNull(winnerClubCode)).distinct()
                        if (requiredClubs.isEmpty()) {
                            // Match nul avec buts (ni clean sheet ni bonus victoire) : on marque comme traité
                            processedEventDao.insertIgnore(
                                ProcessedMatchEventEntity(
                                    eventKey = lineupConfirmedKey,
                                    fixtureId = local.id,
                                    eventType = "LineupConfirmed",
                                    teamCode = null,
                                    playerName = null,
                                    assistName = null,
                                    minuteLabel = "FT",
                                    pointsAwarded = 0,
                                    recordedAt = nowMs,
                                )
                            )
                        } else {
                            val lineups = LiveLeagueApiService.fetchFixtureLineups(apiFx.apiFixtureId)
                            var allClubsConfirmed = true
                            val confirmedByClub = mutableMapOf<String, Set<String>>()
                            for (club in requiredClubs) {
                                val confirmed = FantasyScoringEngine.extractConfirmedParticipants(lineups, events, club)
                                if (confirmed.isEmpty()) {
                                    allClubsConfirmed = false
                                } else {
                                    confirmedByClub[club] = confirmed
                                }
                            }

                            for (cc in cleanSheetClubs) {
                                val confirmed = confirmedByClub[cc] ?: continue
                                val processedNow = processedEventDao.getKeysForFixture(local.id).toSet()
                                val csUpdates = FantasyScoringEngine.computeCleanSheetUpdates(
                                    players = playersSnapshot,
                                    cleanSheetClubCode = cc,
                                    confirmedParticipantNames = confirmed,
                                    apiFixtureId = apiFx.apiFixtureId,
                                    logicalMatchKey = logicalMatchKey,
                                    existingProcessedKeys = processedNow,
                                )
                                for (cu in csUpdates) {
                                    val insertedCs = processedEventDao.insertIgnore(
                                        ProcessedMatchEventEntity(
                                            eventKey = cu.eventKey,
                                            fixtureId = local.id,
                                            eventType = "CleanSheet",
                                            teamCode = cc,
                                            playerName = cu.delta.playerId,
                                            assistName = null,
                                            minuteLabel = "FT",
                                            pointsAwarded = cu.delta.pointsDelta,
                                            recordedAt = nowMs,
                                        )
                                    )
                                    if (insertedCs == -1L) continue
                                    val idx = playersSnapshot.indexOfFirst { it.id == cu.delta.playerId }
                                    if (idx >= 0) {
                                        val current = playersSnapshot[idx]
                                        val newTotal = (current.fantasyPoints ?: 0) + cu.delta.pointsDelta
                                        val newWeekly = (current.lastWeekPoints ?: 0) + cu.delta.pointsDelta
                                        val newCs = (current.cleanSheets ?: 0) + 1
                                        playerDao.updatePlayerStatsV5(
                                            playerId = current.id,
                                            fantasyPoints = newTotal,
                                            lastWeekPoints = newWeekly,
                                            goals = current.goals ?: 0,
                                            assists = current.assists ?: 0,
                                            yellowCards = current.yellowCards ?: 0,
                                            redCards = current.redCards ?: 0,
                                            cleanSheets = newCs,
                                        )
                                        recordPlayerHistoryDelta(
                                            playerId = current.id,
                                            pointsDelta = cu.delta.pointsDelta,
                                            cleanSheet = true,
                                            source = "API-Football v3 (Feuille de match)",
                                        )
                                        playersSnapshot[idx] = current.copy(
                                            fantasyPoints = newTotal,
                                            lastWeekPoints = newWeekly,
                                            cleanSheets = newCs,
                                        )
                                        anyStatsChanged = true
                                    }
                                }
                            }

                            if (winnerClubCode != null) {
                                val confirmed = confirmedByClub[winnerClubCode]
                                if (!confirmed.isNullOrEmpty()) {
                                    val processedNow = processedEventDao.getKeysForFixture(local.id).toSet()
                                    val winUpdates = FantasyScoringEngine.computeTeamWinUpdates(
                                        players = playersSnapshot,
                                        winnerClubCode = winnerClubCode,
                                        confirmedParticipantNames = confirmed,
                                        logicalMatchKey = logicalMatchKey,
                                        existingProcessedKeys = processedNow,
                                    )
                                    for (wu in winUpdates) {
                                        val insertedWin = processedEventDao.insertIgnore(
                                            ProcessedMatchEventEntity(
                                                eventKey = wu.eventKey,
                                                fixtureId = local.id,
                                                eventType = "TeamWinBonus",
                                                teamCode = winnerClubCode,
                                                playerName = wu.delta.playerId,
                                                assistName = null,
                                                minuteLabel = "FT",
                                                pointsAwarded = wu.delta.pointsDelta,
                                                recordedAt = nowMs,
                                            )
                                        )
                                        if (insertedWin == -1L) continue
                                        val idx = playersSnapshot.indexOfFirst { it.id == wu.delta.playerId }
                                        if (idx >= 0) {
                                            val current = playersSnapshot[idx]
                                            val newTotal = (current.fantasyPoints ?: 0) + wu.delta.pointsDelta
                                            val newWeekly = (current.lastWeekPoints ?: 0) + wu.delta.pointsDelta
                                            playerDao.updatePlayerStatsV5(
                                                playerId = current.id,
                                                fantasyPoints = newTotal,
                                                lastWeekPoints = newWeekly,
                                                goals = current.goals ?: 0,
                                                assists = current.assists ?: 0,
                                                yellowCards = current.yellowCards ?: 0,
                                                redCards = current.redCards ?: 0,
                                                cleanSheets = current.cleanSheets ?: 0,
                                            )
                                            recordPlayerHistoryDelta(
                                                playerId = current.id,
                                                pointsDelta = wu.delta.pointsDelta,
                                                teamWinBonus = true,
                                                source = "API-Football v3 (Feuille de match)",
                                            )
                                            playersSnapshot[idx] = current.copy(
                                                fantasyPoints = newTotal,
                                                lastWeekPoints = newWeekly,
                                            )
                                            anyStatsChanged = true
                                        }
                                    }
                                }
                            }

                            if (allClubsConfirmed) {
                                processedEventDao.insertIgnore(
                                    ProcessedMatchEventEntity(
                                        eventKey = lineupConfirmedKey,
                                        fixtureId = local.id,
                                        eventType = "LineupConfirmed",
                                        teamCode = null,
                                        playerName = null,
                                        assistName = null,
                                        minuteLabel = "FT",
                                        pointsAwarded = 0,
                                        recordedAt = nowMs,
                                    )
                                )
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
