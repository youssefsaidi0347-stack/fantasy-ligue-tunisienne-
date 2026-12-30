package com.example.data.model

import com.example.data.local.FixtureEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.TeamMemberEntity
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Snapshot serveur optionnel issu de `/app_config/club_locks`.
 * Les clés de club sont normalisées en MAJUSCULES (ex: "EST", "CA", "USMO").
 */
data class RemoteClubLockConfig(
    val lockAtMillisByClub: Map<String, Long> = emptyMap(),
    val kickoffAtMillisByClub: Map<String, Long> = emptyMap(),
    val updatedAtMillis: Long = 0L,
)

/**
 * État de verrouillage Fantasy pour un club donné.
 * Chaque club est verrouillé indépendamment **6 heures avant** le coup d'envoi de son prochain match.
 */
data class ClubMatchLockInfo(
    val clubCode: String,
    val normalizedClubCode: String,
    val fixtureId: String? = null,
    val opponentCode: String? = null,
    val matchweekNumber: Int? = null,
    val kickoffAtMillis: Long? = null,
    val lockAtMillis: Long? = null,
    val isLive: Boolean = false,
    val isLocked: Boolean = false,
    val source: String = "schedule",
    val kickoffTimeLabel: String? = null,
    val lockTimeLabel: String? = null,
    val reasonFr: String? = null,
)

sealed interface FormationLockResolution {
    data class Allowed(val updatedMembers: List<TeamMemberEntity>) : FormationLockResolution
    data class Blocked(val blockedClubs: List<ClubMatchLockInfo>, val messageFr: String) : FormationLockResolution
}

/**
 * Moteur déterministe de verrouillage par match et par club (6 heures avant le coup d'envoi).
 * Fuseau officiel : Africa/Tunis (UTC+1, sans heure d'été).
 */
object ClubMatchLockEngine {
    const val LOCK_LEAD_TIME_MS: Long = 6L * 60L * 60L * 1000L
    val TUNIS_ZONE: ZoneId = ZoneId.of("Africa/Tunis")

    val ALL_CLUB_CODES: List<String> = listOf(
        "EST", "CA", "ESS", "OB", "CAB", "ST", "CSS", "JSO",
        "USMO", "USBG", "ESZ", "ESM", "ASM", "CSHL", "ESHS", "PSSE",
    )

    private val TIME_LABEL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRENCH)

    private val FULL_DATE_TIME_REGEX = Regex(
        """(\d{1,2})\s+([a-zéûôàîç.]+)\s+(\d{4}).*?(\d{1,2})\s*[h:]\s*(\d{2})""",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val MONTH_MAP: Map<String, Int> = mapOf(
        "janv" to 1, "jan" to 1, "janvier" to 1,
        "fev" to 2, "fév" to 2, "fevr" to 2, "févr" to 2, "fevrier" to 2, "février" to 2,
        "mars" to 3, "mar" to 3,
        "avr" to 4, "avril" to 4,
        "mai" to 5,
        "juin" to 6,
        "juil" to 7, "juillet" to 7,
        "aout" to 8, "août" to 8,
        "sept" to 9, "sep" to 9, "septembre" to 9,
        "oct" to 10, "octobre" to 10,
        "nov" to 11, "novembre" to 11,
        "dec" to 12, "déc" to 12, "decembre" to 12, "décembre" to 12,
    )

    fun normalizeClubCode(raw: String): String = raw.trim().uppercase(Locale.ROOT)

    fun formatTunisHour(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(TUNIS_ZONE).format(TIME_LABEL_FMT)

    /**
     * Parse un libellé français comme "sam. 2 janv. 2027 • 14h00" en epoch millis (Africa/Tunis).
     * Retourne null si la date ou l'heure n'est pas confirmée.
     */
    fun parseKickoffLabelMillis(kickoffLabel: String): Long? {
        if (kickoffLabel.isBlank()) return null
        val normalized = kickoffLabel.lowercase(Locale.FRENCH)
        if (normalized.contains("à confirmer") || normalized.contains("a confirmer")) {
            return null
        }
        val match = FULL_DATE_TIME_REGEX.find(normalized) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val rawMonth = match.groupValues[2].trimEnd('.')
        val month = MONTH_MAP[rawMonth] ?: return null
        val year = match.groupValues[3].toIntOrNull() ?: return null
        val hour = match.groupValues[4].toIntOrNull() ?: return null
        val minute = match.groupValues[5].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return runCatching {
            ZonedDateTime.of(year, month, day, hour, minute, 0, 0, TUNIS_ZONE)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }

    private fun isLiveFixture(fixture: FixtureEntity): Boolean {
        val status = fixture.statusLabel.trim().uppercase(Locale.ROOT)
        return status.contains("LIVE") || status.contains("EN DIRECT") || status.contains("MI-TEMPS")
    }

    private fun isFinishedFixture(fixture: FixtureEntity): Boolean {
        val status = fixture.statusLabel.trim().uppercase(Locale.ROOT)
        return status.contains("TERMIN") || status.contains("FINI") || status == "FT" || status == "AET" || status == "PEN"
    }

    /**
     * Calcule l'état de verrouillage indépendant de chacun des 16 clubs.
     * Priorité : configuration serveur Firestore (`/app_config/club_locks`) si présente pour un club,
     * sinon prochain match du calendrier officiel.
     */
    fun evaluateAllClubs(
        fixtures: List<FixtureEntity>,
        nowMillis: Long,
        remoteConfig: RemoteClubLockConfig? = null,
    ): Map<String, ClubMatchLockInfo> {
        val result = LinkedHashMap<String, ClubMatchLockInfo>()

        // Indexer tous les clubs connus + ceux présents dans les fixtures
        val clubDisplayCodes = LinkedHashMap<String, String>()
        ALL_CLUB_CODES.forEach { clubDisplayCodes[it] = if (it == "USMO") "USMo" else it }
        fixtures.forEach { fx ->
            clubDisplayCodes.putIfAbsent(normalizeClubCode(fx.homeCode), fx.homeCode)
            clubDisplayCodes.putIfAbsent(normalizeClubCode(fx.awayCode), fx.awayCode)
        }

        // Pré-calculer les matchs actifs/à venir par club
        val liveByClub = HashMap<String, FixtureEntity>()
        val nextScheduledByClub = HashMap<String, Pair<FixtureEntity, Long>>()

        fixtures.forEach { fx ->
            val homeNorm = normalizeClubCode(fx.homeCode)
            val awayNorm = normalizeClubCode(fx.awayCode)
            if (isLiveFixture(fx)) {
                liveByClub.putIfAbsent(homeNorm, fx)
                liveByClub.putIfAbsent(awayNorm, fx)
                return@forEach
            }
            if (isFinishedFixture(fx)) return@forEach

            val kickoffMs = parseKickoffLabelMillis(fx.kickoffLabel) ?: return@forEach
            // Ignorer les matchs manifestement très anciens (> 3h après le coup d'envoi)
            if (kickoffMs < nowMillis - (3L * 60L * 60L * 1000L)) return@forEach

            listOf(homeNorm, awayNorm).forEach { clubNorm ->
                val current = nextScheduledByClub[clubNorm]
                if (current == null || kickoffMs < current.second) {
                    nextScheduledByClub[clubNorm] = fx to kickoffMs
                }
            }
        }

        clubDisplayCodes.forEach { (normCode, displayCode) ->
            val remoteLockMs = remoteConfig?.lockAtMillisByClub?.get(normCode)
            val remoteKickoffMs = remoteConfig?.kickoffAtMillisByClub?.get(normCode)
            val liveFx = liveByClub[normCode]
            val scheduledPair = nextScheduledByClub[normCode]

            if (remoteLockMs != null || remoteKickoffMs != null) {
                val effectiveKickoffMs = remoteKickoffMs ?: remoteLockMs?.plus(LOCK_LEAD_TIME_MS)
                val effectiveLockMs = remoteLockMs ?: effectiveKickoffMs?.minus(LOCK_LEAD_TIME_MS)
                val isLocked = effectiveLockMs != null && nowMillis >= effectiveLockMs
                val kickoffLabel = effectiveKickoffMs?.let(::formatTunisHour)
                val lockLabel = effectiveLockMs?.let(::formatTunisHour)
                val opponent = scheduledPair?.first?.let { fx ->
                    if (normalizeClubCode(fx.homeCode) == normCode) fx.awayCode else fx.homeCode
                }
                result[normCode] = ClubMatchLockInfo(
                    clubCode = displayCode,
                    normalizedClubCode = normCode,
                    fixtureId = scheduledPair?.first?.id,
                    opponentCode = opponent,
                    matchweekNumber = scheduledPair?.first?.matchweekNumber,
                    kickoffAtMillis = effectiveKickoffMs,
                    lockAtMillis = effectiveLockMs,
                    isLive = liveFx != null,
                    isLocked = isLocked,
                    source = "server",
                    kickoffTimeLabel = kickoffLabel,
                    lockTimeLabel = lockLabel,
                    reasonFr = if (isLocked) buildLockedMessage(displayCode, kickoffLabel, lockLabel, liveFx != null) else null,
                )
            } else if (liveFx != null) {
                val opponent = if (normalizeClubCode(liveFx.homeCode) == normCode) liveFx.awayCode else liveFx.homeCode
                result[normCode] = ClubMatchLockInfo(
                    clubCode = displayCode,
                    normalizedClubCode = normCode,
                    fixtureId = liveFx.id,
                    opponentCode = opponent,
                    matchweekNumber = liveFx.matchweekNumber,
                    isLive = true,
                    isLocked = true,
                    source = "schedule",
                    reasonFr = buildLockedMessage(displayCode, null, null, true),
                )
            } else if (scheduledPair != null) {
                val (fx, kickoffMs) = scheduledPair
                val lockMs = kickoffMs - LOCK_LEAD_TIME_MS
                val isLocked = nowMillis >= lockMs
                val kickoffLabel = formatTunisHour(kickoffMs)
                val lockLabel = formatTunisHour(lockMs)
                val opponent = if (normalizeClubCode(fx.homeCode) == normCode) fx.awayCode else fx.homeCode
                result[normCode] = ClubMatchLockInfo(
                    clubCode = displayCode,
                    normalizedClubCode = normCode,
                    fixtureId = fx.id,
                    opponentCode = opponent,
                    matchweekNumber = fx.matchweekNumber,
                    kickoffAtMillis = kickoffMs,
                    lockAtMillis = lockMs,
                    isLive = false,
                    isLocked = isLocked,
                    source = "schedule",
                    kickoffTimeLabel = kickoffLabel,
                    lockTimeLabel = lockLabel,
                    reasonFr = if (isLocked) buildLockedMessage(displayCode, kickoffLabel, lockLabel, false) else null,
                )
            } else {
                result[normCode] = ClubMatchLockInfo(
                    clubCode = displayCode,
                    normalizedClubCode = normCode,
                    isLocked = false,
                    source = "schedule",
                )
            }
        }

        return result
    }

    fun getLockInfo(clubLocks: Map<String, ClubMatchLockInfo>, clubCode: String): ClubMatchLockInfo? =
        clubLocks[normalizeClubCode(clubCode)]

    fun isClubLocked(clubLocks: Map<String, ClubMatchLockInfo>, clubCode: String): Boolean =
        getLockInfo(clubLocks, clubCode)?.isLocked == true

    fun buildLockedMessage(
        clubCode: String,
        kickoffTimeLabel: String?,
        lockTimeLabel: String?,
        isLive: Boolean,
    ): String = when {
        isLive -> "$clubCode verrouillé : match en cours. Les autres clubs restent modifiables."
        kickoffTimeLabel != null && lockTimeLabel != null ->
            "$clubCode verrouillé (match à $kickoffTimeLabel, limite dépassée à $lockTimeLabel). Les autres clubs restent modifiables."
        lockTimeLabel != null ->
            "$clubCode verrouillé depuis $lockTimeLabel (6h avant le match). Les autres clubs restent modifiables."
        else -> "$clubCode verrouillé (6h avant le coup d'envoi). Les autres clubs restent modifiables."
    }

    /**
     * Reconstruit la composition pour une nouvelle formation SANS jamais déplacer
     * un joueur d'un club verrouillé entre titulaires et remplaçants.
     */
    fun resolveFormationWithLocks(
        formation: Formation,
        members: List<TeamMemberEntity>,
        playersById: Map<String, PlayerEntity>,
        clubLocks: Map<String, ClubMatchLockInfo>,
    ): FormationLockResolution {
        if (members.size != FormationEngine.REQUIRED_SQUAD_SIZE) {
            return FormationLockResolution.Allowed(members)
        }

        val lockedStarterIds = HashSet<String>()
        val lockedBenchIds = HashSet<String>()
        val lockedClubsInSquad = LinkedHashMap<String, ClubMatchLockInfo>()

        members.forEach { m ->
            val player = playersById[m.playerId] ?: return@forEach
            val lockInfo = getLockInfo(clubLocks, player.clubCode)
            if (lockInfo?.isLocked == true) {
                lockedClubsInSquad[lockInfo.normalizedClubCode] = lockInfo
                if (m.isStarter) lockedStarterIds.add(m.playerId) else lockedBenchIds.add(m.playerId)
            }
        }

        // Aucun club verrouillé dans l'effectif : comportement normal
        if (lockedStarterIds.isEmpty() && lockedBenchIds.isEmpty()) {
            val reconciled = FormationEngine.reconcile(
                formation = formation,
                items = members,
                getId = { it.playerId },
                getPosition = { playersById[it.playerId]?.let { p -> Position.fromName(p.position) } ?: Position.MID },
                getIsStarter = { it.isStarter },
                getFantasyPoints = { playersById[it.playerId]?.fantasyPoints },
                getPriceTnd = { playersById[it.playerId]?.priceTnd },
                getName = { playersById[it.playerId]?.name ?: it.playerId },
                captainId = "",
                viceCaptainId = "",
            )
            val updated = reconciled.starters.mapIndexed { idx, m ->
                m.copy(isStarter = true, slotOrder = idx)
            } + reconciled.bench.mapIndexed { idx, m ->
                m.copy(isStarter = false, slotOrder = reconciled.starters.size + idx)
            }
            return FormationLockResolution.Allowed(updated)
        }

        val requiredByPos = mapOf(
            Position.GK to formation.gk,
            Position.DEF to formation.def,
            Position.MID to formation.mid,
            Position.FWD to formation.fwd,
        )

        val currentOrdered = members.sortedWith(
            compareByDescending<TeamMemberEntity> { it.isStarter }
                .thenBy { it.slotOrder }
                .thenBy { it.playerId },
        )

        val newStarterIds = LinkedHashSet<String>()
        val blockingClubs = LinkedHashMap<String, ClubMatchLockInfo>()

        for ((pos, requiredCount) in requiredByPos) {
            val posMembers = currentOrdered.filter { m ->
                playersById[m.playerId]?.let { Position.fromName(it.position) } == pos
            }
            val lockedStarters = posMembers.filter { it.playerId in lockedStarterIds }
            val lockedBench = posMembers.filter { it.playerId in lockedBenchIds }
            val unlockedStarters = posMembers.filter { it.isStarter && it.playerId !in lockedStarterIds }
            val unlockedBench = posMembers.filter { !it.isStarter && it.playerId !in lockedBenchIds }

            // Trop de titulaires verrouillés pour ce poste dans la formation cible
            if (lockedStarters.size > requiredCount) {
                lockedStarters.forEach { m ->
                    playersById[m.playerId]?.let { p ->
                        getLockInfo(clubLocks, p.clubCode)?.let { blockingClubs[it.normalizedClubCode] = it }
                    }
                }
                continue
            }

            // Garder tous les titulaires verrouillés
            lockedStarters.forEach { newStarterIds.add(it.playerId) }

            val remainingNeeded = requiredCount - lockedStarters.size
            val availableUnlocked = unlockedStarters + unlockedBench

            // Pas assez de joueurs déverrouillés pour compléter ce poste sans toucher un remplaçant verrouillé
            if (availableUnlocked.size < remainingNeeded) {
                lockedBench.forEach { m ->
                    playersById[m.playerId]?.let { p ->
                        getLockInfo(clubLocks, p.clubCode)?.let { blockingClubs[it.normalizedClubCode] = it }
                    }
                }
                continue
            }

            availableUnlocked.take(remainingNeeded).forEach { newStarterIds.add(it.playerId) }
        }

        if (blockingClubs.isNotEmpty() || newStarterIds.size != FormationEngine.REQUIRED_STARTERS_SIZE) {
            val clubs = if (blockingClubs.isNotEmpty()) blockingClubs.values.toList() else lockedClubsInSquad.values.toList()
            val names = clubs.joinToString(", ") { info ->
                if (info.lockTimeLabel != null) "${info.clubCode} (${info.lockTimeLabel})" else info.clubCode
            }
            return FormationLockResolution.Blocked(
                blockedClubs = clubs,
                messageFr = "Formation ${formation.displayName} impossible : joueur(s) verrouillé(s) pour $names. Les autres clubs restent modifiables.",
            )
        }

        // Réassigner les slotOrder propres (11 titulaires + 4 remplaçants)
        val starters = currentOrdered.filter { it.playerId in newStarterIds }
            .sortedWith(
                compareBy<TeamMemberEntity> { m ->
                    playersById[m.playerId]?.let { Position.fromName(it.position).ordinal } ?: 99
                }.thenBy { it.slotOrder },
            )
            .mapIndexed { idx, m -> m.copy(isStarter = true, slotOrder = idx) }

        val bench = currentOrdered.filter { it.playerId !in newStarterIds }
            .sortedWith(
                compareBy<TeamMemberEntity> { m ->
                    if (m.playerId in lockedBenchIds) 0 else 1
                }.thenBy { it.slotOrder },
            )
            .mapIndexed { idx, m -> m.copy(isStarter = false, slotOrder = starters.size + idx) }

        return FormationLockResolution.Allowed(starters + bench)
    }

    /**
     * Représentation canonique par club utilisée par les règles Firestore pour empêcher
     * toute modification serveur d'un club verrouillé en une seule lecture `get()`.
     * Format de chaque entrée : `"<playerId>:<1|0>"` (trié).
     */
    fun buildMembersByClub(
        members: List<TeamMemberEntity>,
        playersById: Map<String, PlayerEntity>,
    ): Map<String, List<String>> {
        val grouped = HashMap<String, MutableList<String>>()
        members.forEach { m ->
            val player = playersById[m.playerId] ?: return@forEach
            val key = normalizeClubCode(player.clubCode)
            val entry = "${m.playerId}:${if (m.isStarter) 1 else 0}"
            grouped.getOrPut(key) { mutableListOf() }.add(entry)
        }
        val result = LinkedHashMap<String, List<String>>()
        grouped.keys.sorted().forEach { key ->
            result[key] = grouped.getValue(key).sorted()
        }
        return result
    }
}
