package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.room.withTransaction
import com.example.R
import com.example.data.local.FantasyDatabase
import com.example.data.local.LeagueMemberEntity
import com.example.data.local.PrivateLeagueEntity
import com.example.data.local.SampleDataProvider
import com.example.data.local.TeamMemberEntity
import com.example.data.local.TransferLogEntity
import com.example.data.local.UserTeamEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.ClubMatchLockEngine
import com.example.data.model.Formation
import com.example.data.model.RemoteClubLockConfig
import com.example.data.model.SquadRules
import com.example.leaderboard.GlobalLeaderboardRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Keep
@IgnoreExtraProperties
data class CloudTeamMemberDto(
    val playerId: String = "",
    val isStarter: Boolean = false,
    val slotOrder: Int = 0,
)

@Keep
@IgnoreExtraProperties
data class CloudLeagueMemberDto(
    val managerName: String = "",
    val teamName: String = "",
    val weeklyPoints: Int = 0,
    val totalPoints: Int = 0,
    val isCurrentUser: Boolean = false,
)

sealed interface CloudSyncOutcome {
    data class RestoredFromCloud(val teamName: String, val transfersRestored: Int, val leaguesRestored: Int) : CloudSyncOutcome
    data class MigratedLocalToCloud(val teamName: String, val usedExistingLocal: Boolean) : CloudSyncOutcome
    data class Failed(val messageFr: String) : CloudSyncOutcome
}

class FantasyCloudSyncRepository(
    private val firestore: FirebaseFirestore,
    private val db: FantasyDatabase,
) {
    private val teamDao = db.teamDao()
    private val playerDao = db.playerDao()
    private val leagueDao = db.leagueDao()

    companion object {
        private const val TAG = "CloudSync"
        private const val SCHEMA_VERSION = 1

        fun create(context: Context, db: FantasyDatabase): FantasyCloudSyncRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            return FantasyCloudSyncRepository(firestore, db)
        }
    }

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)
    private fun teamDoc(uid: String) = userDoc(uid).collection("fantasy").document("team")
    private fun transfersCol(uid: String) = userDoc(uid).collection("transfers")
    private fun leaguesCol(uid: String) = userDoc(uid).collection("leagues")
    private fun clubLocksDoc() = firestore.collection("app_config").document("club_locks")

    private fun parseClubLockConfig(snapshot: DocumentSnapshot?): RemoteClubLockConfig? {
        if (snapshot == null || !snapshot.exists()) return null
        val data = snapshot.data ?: return null
        val locksOut = LinkedHashMap<String, Long>()
        val kickoffsOut = LinkedHashMap<String, Long>()
        @Suppress("UNCHECKED_CAST")
        (data["locks"] as? Map<String, Any?>)?.forEach { (k, v) ->
            val ms = (v as? Timestamp)?.toDate()?.time ?: (v as? Number)?.toLong()
            if (ms != null) locksOut[ClubMatchLockEngine.normalizeClubCode(k)] = ms
        }
        @Suppress("UNCHECKED_CAST")
        (data["kickoffs"] as? Map<String, Any?>)?.forEach { (k, v) ->
            val ms = (v as? Timestamp)?.toDate()?.time ?: (v as? Number)?.toLong()
            if (ms != null) kickoffsOut[ClubMatchLockEngine.normalizeClubCode(k)] = ms
        }
        val updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
        return RemoteClubLockConfig(
            lockAtMillisByClub = locksOut,
            kickoffAtMillisByClub = kickoffsOut,
            updatedAtMillis = updatedAtMs,
        )
    }

    fun observeRemoteClubLocks(onUpdate: (RemoteClubLockConfig?) -> Unit): ListenerRegistration =
        clubLocksDoc().addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Unable to observe app_config/club_locks: ${error.message}")
                return@addSnapshotListener
            }
            onUpdate(parseClubLockConfig(snapshot))
        }

    suspend fun fetchRemoteClubLocks(): RemoteClubLockConfig? = withContext(Dispatchers.IO) {
        try {
            parseClubLockConfig(clubLocksDoc().get().await())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to fetch app_config/club_locks: ${e.message}")
            null
        }
    }

    private fun sanitizeId(raw: String, fallback: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { fallback }
    }

    /**
     * Safe login sync:
     * 1. Upserts user profile (preserving createdAt).
     * 2. Reads `/users/{uid}/fantasy/team` FIRST.
     *    - If cloud team EXISTS -> restores cloud team/transfers/leagues locally (never overwrites cloud!).
     *    - If cloud team DOES NOT exist -> safely migrates local Room data (if non-empty) or default squad.
     */
    suspend fun syncOnLogin(user: FirebaseUser): CloudSyncOutcome = withContext(Dispatchers.IO) {
        val uid = user.uid
        val profilePath = "users/$uid"
        val teamPath = "users/$uid/fantasy/team"

        try {
            upsertUserProfile(user)
            val leaderboardRepo = GlobalLeaderboardRepository(firestore)
            leaderboardRepo.syncPublicProfile(user)
            leaderboardRepo.ensureLeaderboardRegistration(user, 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.WRITE, profilePath)
        }

        val cloudSnapshot = try {
            teamDoc(uid).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.GET, teamPath)
            return@withContext CloudSyncOutcome.Failed(
                "Impossible de contacter le cloud (${e.localizedMessage ?: "vérifiez votre connexion"})."
            )
        }

        return@withContext if (cloudSnapshot.exists()) {
            restoreFromCloud(uid, cloudSnapshot)
        } else {
            migrateLocalToCloud(user)
        }
    }

    private suspend fun upsertUserProfile(user: FirebaseUser) {
        val ref = userDoc(user.uid)
        val snap = ref.get().await()
        val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "Entraîneur")
            .trim()
            .take(100)
            .ifBlank { "Entraîneur" }

        if (snap.exists()) {
            val updates = buildMap<String, Any?> {
                put("displayName", displayName)
                put("email", user.email?.take(200))
                put("photoUrl", user.photoUrl?.toString()?.take(500))
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            ref.update(updates).await()
        } else {
            val data = buildMap<String, Any?> {
                put("userId", user.uid)
                put("displayName", displayName)
                put("email", user.email?.take(200))
                put("photoUrl", user.photoUrl?.toString()?.take(500))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            ref.set(data).await()
        }
    }

    private suspend fun restoreFromCloud(
        uid: String,
        snapshot: DocumentSnapshot,
    ): CloudSyncOutcome {
        val teamPath = "users/$uid/fantasy/team"
        return try {
            val data = snapshot.data.orEmpty()
            val teamName = (data["teamName"] as? String)?.trim()?.take(60)
                ?.takeIf { it.isNotEmpty() } ?: SampleDataProvider.defaultUserTeam.teamName
            val managerName = (data["managerName"] as? String)?.trim()?.take(60)
                ?.takeIf { it.isNotEmpty() } ?: SampleDataProvider.defaultUserTeam.managerName
            val formationStr = (data["formation"] as? String) ?: Formation.F_433.displayName
            val formation = Formation.fromName(formationStr)
            val budgetTotalTnd = ((data["budgetTotalTnd"] as? Number)?.toLong()
                ?: BudgetFormatter.TOTAL_BUDGET_TND).coerceIn(1_000_000L, 200_000_000L)
            val freeTransfers = ((data["freeTransfersRemaining"] as? Number)?.toInt() ?: 2)
                .coerceIn(0, 30)
            val captainId = (data["captainPlayerId"] as? String)?.takeIf { it.isNotBlank() }
                ?: SampleDataProvider.defaultUserTeam.captainPlayerId
            val viceCaptainId = (data["viceCaptainPlayerId"] as? String)?.takeIf { it.isNotBlank() }
                ?: SampleDataProvider.defaultUserTeam.viceCaptainPlayerId
            val updatedMillis = snapshot.getTimestamp(
                "updatedAt",
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )?.toDate()?.time ?: System.currentTimeMillis()

            val allPlayersById = playerDao.getAllPlayersOnce().associateBy { it.id }

            @Suppress("UNCHECKED_CAST")
            val rawMembers = (data["members"] as? List<*>)
                ?.mapNotNull { item -> item as? Map<String, Any?> }
                ?: emptyList()

            val clubCounts = mutableMapOf<String, Int>()
            val seenIds = mutableSetOf<String>()
            val validMembers = rawMembers.mapIndexedNotNull { idx, raw ->
                val playerId = (raw["playerId"] as? String)?.trim().orEmpty()
                if (playerId.isEmpty() || !seenIds.add(playerId)) return@mapIndexedNotNull null
                val player = allPlayersById[playerId] ?: return@mapIndexedNotNull null
                val clubKey = SquadRules.normalizeClubKey(player.clubCode)
                val count = clubCounts[clubKey] ?: 0
                if (count >= SquadRules.MAX_PLAYERS_PER_CLUB) return@mapIndexedNotNull null
                clubCounts[clubKey] = count + 1
                TeamMemberEntity(
                    playerId = playerId,
                    isStarter = (raw["isStarter"] as? Boolean) ?: false,
                    slotOrder = (raw["slotOrder"] as? Number)?.toInt() ?: idx,
                )
            }

            val restoredCaptainId = if (validMembers.any { it.playerId == captainId }) {
                captainId
            } else {
                validMembers.firstOrNull { it.isStarter }?.playerId
                    ?: validMembers.firstOrNull()?.playerId
                    ?: SampleDataProvider.defaultUserTeam.captainPlayerId
            }
            val restoredViceId = if (validMembers.any { it.playerId == viceCaptainId }) {
                viceCaptainId
            } else {
                validMembers.firstOrNull { it.isStarter && it.playerId != restoredCaptainId }?.playerId
                    ?: restoredCaptainId
            }

            // Fetch transfers & leagues from cloud before updating local Room atomically
            val transfersSnap = try {
                transfersCol(uid).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.LIST, "users/$uid/transfers")
                null
            }

            val leaguesSnap = try {
                leaguesCol(uid).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.LIST, "users/$uid/leagues")
                null
            }

            val restoredTransfers = transfersSnap?.documents?.mapNotNull { doc ->
                val d = doc.data ?: return@mapNotNull null
                val outId = (d["outPlayerId"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val outName = (d["outPlayerName"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val inId = (d["inPlayerId"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val inName = (d["inPlayerName"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                if (outId == inId) return@mapNotNull null
                val ts = (d["timestampMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()
                TransferLogEntity(
                    outPlayerId = outId,
                    outPlayerName = outName,
                    inPlayerId = inId,
                    inPlayerName = inName,
                    priceDeltaTnd = (d["priceDeltaTnd"] as? Number)?.toLong(),
                    matchweekNumber = ((d["matchweekNumber"] as? Number)?.toInt() ?: 1).coerceIn(1, 38),
                    timestamp = ts,
                )
            }?.sortedByDescending { it.timestamp }.orEmpty()

            val restoredLeagues = leaguesSnap?.documents?.mapNotNull { doc ->
                val d = doc.data ?: return@mapNotNull null
                val name = (d["name"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val code = (d["inviteCode"] as? String)?.takeIf { it.length >= 3 } ?: return@mapNotNull null
                val admin = (d["adminName"] as? String)?.takeIf { it.isNotBlank() } ?: "Entraîneur"
                val created = doc.getTimestamp(
                    "createdAt",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.toDate()?.time ?: System.currentTimeMillis()
                @Suppress("UNCHECKED_CAST")
                val membersList = (d["members"] as? List<*>)
                    ?.mapNotNull { m -> m as? Map<String, Any?> }
                    ?.map { m ->
                        CloudLeagueMemberDto(
                            managerName = (m["managerName"] as? String)?.ifBlank { "Entraîneur" } ?: "Entraîneur",
                            teamName = (m["teamName"] as? String)?.ifBlank { "Équipe" } ?: "Équipe",
                            weeklyPoints = (m["weeklyPoints"] as? Number)?.toInt() ?: 0,
                            totalPoints = (m["totalPoints"] as? Number)?.toInt() ?: 0,
                            isCurrentUser = (m["isCurrentUser"] as? Boolean) ?: false,
                        )
                    }
                    ?: emptyList()
                PrivateLeagueEntity(
                    name = name,
                    inviteCode = code,
                    adminName = admin,
                    createdAt = created,
                ) to membersList
            }.orEmpty()

            db.withTransaction {
                teamDao.upsertUserTeam(
                    UserTeamEntity(
                        id = 1,
                        teamName = teamName,
                        managerName = managerName,
                        budgetTotalTnd = budgetTotalTnd,
                        formationName = formation.name,
                        captainPlayerId = restoredCaptainId,
                        viceCaptainPlayerId = restoredViceId,
                        freeTransfersRemaining = freeTransfers,
                        updatedAt = updatedMillis,
                    )
                )
                if (validMembers.isNotEmpty()) {
                    teamDao.clearTeamMembers()
                    teamDao.insertTeamMembers(validMembers)
                }
                if (restoredTransfers.isNotEmpty()) {
                    teamDao.clearTransferLogs()
                    restoredTransfers.forEach { teamDao.insertTransferLog(it) }
                }
                if (restoredLeagues.isNotEmpty()) {
                    leagueDao.clearLeagueMembers()
                    leagueDao.clearPrivateLeagues()
                    restoredLeagues.forEach { (leagueEntity, memberDtos) ->
                        val newLeagueId = leagueDao.insertLeague(leagueEntity)
                        if (memberDtos.isNotEmpty()) {
                            leagueDao.insertLeagueMembers(
                                memberDtos.map { dto ->
                                    LeagueMemberEntity(
                                        leagueId = newLeagueId,
                                        managerName = dto.managerName,
                                        teamName = dto.teamName,
                                        weeklyPoints = dto.weeklyPoints,
                                        totalPoints = dto.totalPoints,
                                        isCurrentUser = dto.isCurrentUser,
                                    )
                                }
                            )
                        }
                    }
                }
            }

            syncScoresInLocalTables(teamName, restoredCaptainId, validMembers, allPlayersById)
            Log.i(TAG, "Restored cloud team '$teamName' (${validMembers.size} players, ${restoredTransfers.size} transfers)")
            CloudSyncOutcome.RestoredFromCloud(
                teamName = teamName,
                transfersRestored = restoredTransfers.size,
                leaguesRestored = restoredLeagues.size,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.GET, teamPath)
            CloudSyncOutcome.Failed("Erreur lors de la restauration de votre compte.")
        }
    }

    private suspend fun migrateLocalToCloud(user: FirebaseUser): CloudSyncOutcome {
        val uid = user.uid
        val teamPath = "users/$uid/fantasy/team"
        return try {
            val localTeam = teamDao.getUserTeamOnce()
            val localMembers = teamDao.getTeamMembersOnce()
            val hasLocalSquad = localTeam != null && localMembers.size >= 11

            val teamToUpload = if (hasLocalSquad) localTeam!! else SampleDataProvider.defaultUserTeam
            val membersToUpload = if (hasLocalSquad) localMembers else SampleDataProvider.defaultTeamMembers
            val allPlayersById = playerDao.getAllPlayersOnce().associateBy { it.id }

            val captainId = teamToUpload.captainPlayerId.ifBlank {
                membersToUpload.firstOrNull { it.isStarter }?.playerId
                    ?: SampleDataProvider.defaultUserTeam.captainPlayerId
            }
            val (weeklyPoints, totalPoints) = computeStarterPoints(captainId, membersToUpload, allPlayersById)
            val displayManager = (teamToUpload.managerName.ifBlank { user.displayName ?: "Entraîneur" })
                .trim().take(60).ifBlank { "Entraîneur" }
            val safeTeamName = teamToUpload.teamName.trim().take(60).ifBlank { SampleDataProvider.defaultUserTeam.teamName }
            val formationStr = Formation.fromName(teamToUpload.formationName).displayName
            val safeBudget = teamToUpload.budgetTotalTnd.coerceIn(1_000_000L, 200_000_000L)

            val viceId = teamToUpload.viceCaptainPlayerId.takeIf { it.isNotBlank() }?.take(128)
            val membersByClub = ClubMatchLockEngine.buildMembersByClub(membersToUpload.take(15), allPlayersById)
            val captainClubCode = allPlayersById[captainId]?.clubCode?.let(ClubMatchLockEngine::normalizeClubCode)
            val viceClubCode = viceId?.let { allPlayersById[it]?.clubCode }?.let(ClubMatchLockEngine::normalizeClubCode)

            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("teamName", safeTeamName)
                put("managerName", displayManager)
                put("formation", formationStr)
                put("budgetTotalTnd", safeBudget)
                put("freeTransfersRemaining", teamToUpload.freeTransfersRemaining.coerceIn(0, 30))
                put("captainPlayerId", captainId.take(128))
                put("captainClubCode", captainClubCode)
                put("viceCaptainPlayerId", viceId)
                put("viceCaptainClubCode", viceClubCode)
                put("weeklyPoints", weeklyPoints.coerceIn(0, 5000))
                put("totalPoints", totalPoints.coerceIn(0, 50000))
                put("members", membersToUpload.take(15).map { member ->
                    mapOf(
                        "playerId" to member.playerId,
                        "isStarter" to member.isStarter,
                        "slotOrder" to member.slotOrder,
                    )
                })
                put("membersByClub", membersByClub)
                put("migratedFromLocal", hasLocalSquad)
                put("schemaVersion", SCHEMA_VERSION)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            teamDoc(uid).set(payload).await()

            // Migrate existing local transfer history safely
            val localTransfers = teamDao.getTransferLogsOnce()
            localTransfers.forEach { log ->
                pushTransferLog(uid, log)
            }

            // Migrate existing local private leagues safely
            val localLeagues = leagueDao.getPrivateLeaguesOnce()
            localLeagues.forEach { league ->
                val members = leagueDao.getMembersForLeague(league.id)
                pushLeague(uid, league, members)
            }

            Log.i(TAG, "Initialized cloud team '$safeTeamName' (migratedLocal=$hasLocalSquad)")
            CloudSyncOutcome.MigratedLocalToCloud(
                teamName = safeTeamName,
                usedExistingLocal = hasLocalSquad,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.CREATE, teamPath)
            CloudSyncOutcome.Failed("Échec de la sauvegarde initiale dans le cloud.")
        }
    }

    suspend fun pushTeamState(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val teamPath = "users/$userId/fantasy/team"
        try {
            val team = teamDao.getUserTeamOnce() ?: return@withContext Result.success(Unit)
            val members = teamDao.getTeamMembersOnce()
            val allPlayersById = playerDao.getAllPlayersOnce().associateBy { it.id }

            val captainId = team.captainPlayerId.ifBlank {
                members.firstOrNull { it.isStarter }?.playerId
                    ?: SampleDataProvider.defaultUserTeam.captainPlayerId
            }
            val (weeklyPoints, totalPoints) = computeStarterPoints(captainId, members, allPlayersById)
            val formationStr = Formation.fromName(team.formationName).displayName
            val safeTeamName = team.teamName.trim().take(60).ifBlank { SampleDataProvider.defaultUserTeam.teamName }
            val safeManager = team.managerName.trim().take(60).ifBlank { "Entraîneur" }

            // Check existence before partial update to keep immutable fields untouched
            val existing = teamDoc(userId).get().await()
            val memberMaps = members.take(15).map { m ->
                mapOf(
                    "playerId" to m.playerId,
                    "isStarter" to m.isStarter,
                    "slotOrder" to m.slotOrder,
                )
            }
            val viceId = team.viceCaptainPlayerId.takeIf { it.isNotBlank() }?.take(128)
            val membersByClub = ClubMatchLockEngine.buildMembersByClub(members.take(15), allPlayersById)
            val captainClubCode = allPlayersById[captainId]?.clubCode?.let(ClubMatchLockEngine::normalizeClubCode)
            val viceClubCode = viceId?.let { allPlayersById[it]?.clubCode }?.let(ClubMatchLockEngine::normalizeClubCode)

            if (existing.exists()) {
                val updates = buildMap<String, Any?> {
                    put("teamName", safeTeamName)
                    put("managerName", safeManager)
                    put("formation", formationStr)
                    put("freeTransfersRemaining", team.freeTransfersRemaining.coerceIn(0, 30))
                    put("captainPlayerId", captainId.take(128))
                    put("captainClubCode", captainClubCode)
                    put("viceCaptainPlayerId", viceId)
                    put("viceCaptainClubCode", viceClubCode)
                    put("weeklyPoints", weeklyPoints.coerceIn(0, 5000))
                    put("totalPoints", totalPoints.coerceIn(0, 50000))
                    put("members", memberMaps)
                    put("membersByClub", membersByClub)
                    put("schemaVersion", SCHEMA_VERSION)
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                teamDoc(userId).update(updates).await()
            } else {
                val createPayload = buildMap<String, Any?> {
                    put("userId", userId)
                    put("teamName", safeTeamName)
                    put("managerName", safeManager)
                    put("formation", formationStr)
                    put("budgetTotalTnd", team.budgetTotalTnd.coerceIn(1_000_000L, 200_000_000L))
                    put("freeTransfersRemaining", team.freeTransfersRemaining.coerceIn(0, 30))
                    put("captainPlayerId", captainId.take(128))
                    put("captainClubCode", captainClubCode)
                    put("viceCaptainPlayerId", viceId)
                    put("viceCaptainClubCode", viceClubCode)
                    put("weeklyPoints", weeklyPoints.coerceIn(0, 5000))
                    put("totalPoints", totalPoints.coerceIn(0, 50000))
                    put("members", memberMaps)
                    put("membersByClub", membersByClub)
                    put("migratedFromLocal", false)
                    put("schemaVersion", SCHEMA_VERSION)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                teamDoc(userId).set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.UPDATE, teamPath)
            val err = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                IllegalStateException("Action bloquée par le serveur : le match d'un club modifié est verrouillé.")
            } else {
                e
            }
            Result.failure(err)
        }
    }

    suspend fun pushTransferLog(userId: String, log: TransferLogEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (log.outPlayerId == log.inPlayerId) return@withContext Result.success(Unit)
            val docId = sanitizeId("tr_${log.timestamp}_${log.outPlayerId}_${log.inPlayerId}", "tr_${System.currentTimeMillis()}")
            val path = "users/$userId/transfers/$docId"
            try {
                val ref = transfersCol(userId).document(docId)
                val existing = ref.get().await()
                if (existing.exists()) return@withContext Result.success(Unit)

                val outClub = playerDao.getPlayerById(log.outPlayerId)?.clubCode?.let(ClubMatchLockEngine::normalizeClubCode)
                val inClub = playerDao.getPlayerById(log.inPlayerId)?.clubCode?.let(ClubMatchLockEngine::normalizeClubCode)

                val data = buildMap<String, Any?> {
                    put("userId", userId)
                    put("outPlayerId", log.outPlayerId.take(128))
                    put("outPlayerName", log.outPlayerName.trim().take(100).ifBlank { "Joueur" })
                    put("outClubCode", outClub)
                    put("inPlayerId", log.inPlayerId.take(128))
                    put("inPlayerName", log.inPlayerName.trim().take(100).ifBlank { "Joueur" })
                    put("inClubCode", inClub)
                    put("priceDeltaTnd", log.priceDeltaTnd)
                    put("matchweekNumber", log.matchweekNumber.coerceIn(1, 38))
                    put("timestampMillis", log.timestamp.coerceAtLeast(0L))
                    put("createdAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                ref.set(data, SetOptions.merge()).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.CREATE, path)
                Result.failure(e)
            }
        }

    suspend fun pushLeague(
        userId: String,
        league: PrivateLeagueEntity,
        members: List<LeagueMemberEntity>,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = sanitizeId("lg_${league.inviteCode.uppercase()}", "lg_${System.currentTimeMillis()}")
        val path = "users/$userId/leagues/$docId"
        try {
            val ref = leaguesCol(userId).document(docId)
            val memberMaps = members.take(50).map { m ->
                mapOf(
                    "managerName" to m.managerName.trim().take(60).ifBlank { "Entraîneur" },
                    "teamName" to m.teamName.trim().take(60).ifBlank { "Équipe" },
                    "weeklyPoints" to m.weeklyPoints,
                    "totalPoints" to m.totalPoints,
                    "isCurrentUser" to m.isCurrentUser,
                )
            }
            val safeName = league.name.trim().take(80).ifBlank { "Ma Ligue Privée" }
            val safeAdmin = league.adminName.trim().take(60).ifBlank { "Entraîneur" }
            val safeCode = league.inviteCode.trim().take(20).ifBlank { "TUN2026" }

            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mapOf<String, Any>(
                    "name" to safeName,
                    "adminName" to safeAdmin,
                    "members" to memberMaps,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updates).await()
            } else {
                val data = mapOf<String, Any>(
                    "userId" to userId,
                    "name" to safeName,
                    "inviteCode" to safeCode,
                    "adminName" to safeAdmin,
                    "members" to memberMaps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun computeStarterPoints(
        captainId: String,
        members: List<TeamMemberEntity>,
        playersById: Map<String, com.example.data.local.PlayerEntity>,
    ): Pair<Int, Int> {
        var weekly = 0
        var total = 0
        members.filter { it.isStarter }.forEach { member ->
            val player = playersById[member.playerId] ?: return@forEach
            val mult = if (player.id == captainId) 2 else 1
            weekly += (player.lastWeekPoints ?: 0) * mult
            total += (player.fantasyPoints ?: 0) * mult
        }
        return weekly to total
    }

    private suspend fun syncScoresInLocalTables(
        teamName: String,
        captainId: String,
        members: List<TeamMemberEntity>,
        playersById: Map<String, com.example.data.local.PlayerEntity>,
    ) {
        val (weekly, total) = computeStarterPoints(captainId, members, playersById)
        leagueDao.syncCurrentUserInLeagues(teamName, total, weekly)
        leagueDao.syncCurrentUserInLeaderboard(teamName, total, weekly)
    }
}
