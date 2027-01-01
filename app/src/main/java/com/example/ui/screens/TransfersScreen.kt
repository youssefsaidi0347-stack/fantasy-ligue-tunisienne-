package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.Position
import com.example.data.model.SquadRules
import com.example.ui.components.ClubJerseyBadge
import com.example.ui.components.CoachCard
import com.example.ui.components.PositionBadge
import com.example.ui.components.ScreenTitleHeader
import com.example.ui.components.StatMetricTile
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.FantasyUiState

@Composable
fun TransfersScreen(
    state: FantasyUiState,
    initialCoachMode: Boolean = false,
    onSelectOutPlayer: (String?) -> Unit,
    onExecuteTransfer: (outPlayerId: String, inPlayerId: String) -> Unit,
    onSelectCoach: (String?) -> Unit = {},
) {
    var coachMode by remember(initialCoachMode) { mutableStateOf(initialCoachMode) }
    val outPlayer = state.squad.firstOrNull { it.player.id == state.transferOutPlayerId }?.player
    val squadIds = state.squadPlayerIds
    var searchQuery by remember(outPlayer?.id, coachMode) { mutableStateOf("") }
    var clubFilter by remember(outPlayer?.id) { mutableStateOf<String?>(null) }
    var affordableOnly by remember(outPlayer?.id) { mutableStateOf(false) }

    val availableClubCodes = remember(state.allPlayers, outPlayer?.id) {
        if (outPlayer == null) emptyList()
        else {
            val pos = Position.fromName(outPlayer.position)
            state.allPlayers
                .filter { it.id !in squadIds && Position.fromName(it.position) == pos }
                .map { it.clubCode }
                .distinct()
                .sorted()
        }
    }

    val replacementCandidates: List<PlayerEntity> = remember(
        state.allPlayers,
        outPlayer?.id,
        squadIds,
        searchQuery,
        clubFilter,
        affordableOnly,
        state.budgetRemainingTnd,
    ) {
        if (outPlayer != null) {
            val pos = Position.fromName(outPlayer.position)
            val q = searchQuery.trim().lowercase()
            val maxSpend = state.budgetRemainingTnd + (outPlayer.priceTnd ?: 0L)
            state.allPlayers
                .filter { p ->
                    if (p.id in squadIds || Position.fromName(p.position) != pos) return@filter false
                    if (clubFilter != null && p.clubCode != clubFilter) return@filter false
                    if (affordableOnly && (p.priceTnd ?: 0L) > maxSpend) return@filter false
                    if (q.isNotEmpty() &&
                        !p.name.lowercase().contains(q) &&
                        !p.club.lowercase().contains(q) &&
                        !p.clubCode.lowercase().contains(q)
                    ) {
                        return@filter false
                    }
                    true
                }
                .sortedWith(compareByDescending<PlayerEntity> { it.priceTnd ?: -1L }.thenBy { it.name })
        } else {
            emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitleHeader(
                title = "Transferts",
                subtitle = if (coachMode) {
                    "Entraîneur Fantasy • Hors quota ${SquadRules.MAX_PLAYERS_PER_CLUB} joueurs/club"
                } else {
                    "15 joueurs • Max ${SquadRules.MAX_PLAYERS_PER_CLUB} joueurs par club"
                },
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilterChip(
                    selected = !coachMode,
                    onClick = { coachMode = false },
                    label = { Text("Joueurs (${state.squad.size})", fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldAccent,
                        selectedLabelColor = NavyDeep,
                        containerColor = NavySurface,
                        labelColor = TextMuted,
                    ),
                    modifier = Modifier.testTag("transfers_mode_players"),
                )
                FilterChip(
                    selected = coachMode,
                    onClick = { coachMode = true },
                    label = { Text("Entraîneurs (${state.coaches.size})", fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldAccent,
                        selectedLabelColor = NavyDeep,
                        containerColor = NavySurface,
                        labelColor = TextMuted,
                    ),
                    modifier = Modifier.testTag("transfers_mode_coaches"),
                )
            }
        }

        // Budget & free transfers summary
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StatMetricTile(
                        label = "Budget restant",
                        value = BudgetFormatter.formatCompactTnd(state.budgetRemainingTnd),
                        accent = SuccessGreen,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricTile(
                        label = "Prix définis",
                        value = "${15 - state.unpricedSquadCount}/15",
                        accent = GoldAccent,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricTile(
                        label = "Gratuits",
                        value = "${state.userTeam?.freeTransfersRemaining ?: 0}",
                        accent = TextWhite,
                        modifier = Modifier.weight(0.75f),
                    )
                }

                val budgetFraction = (state.budgetRemainingTnd.toFloat() / state.budgetTotalTnd.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { budgetFraction },
                    color = if (budgetFraction < 0.1f) ErrorRed else GoldAccent,
                    trackColor = NavyDeep,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )

                if (state.clubDisplayCounts.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(state.clubDisplayCounts, key = { "quota_${it.first}" }) { (code, count) ->
                            val over = count > SquadRules.MAX_PLAYERS_PER_CLUB
                            val full = count == SquadRules.MAX_PLAYERS_PER_CLUB
                            Surface(
                                color = when {
                                    over -> ErrorRed.copy(alpha = 0.2f)
                                    full -> GoldAccent.copy(alpha = 0.16f)
                                    else -> NavySurface
                                },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        over -> ErrorRed.copy(alpha = 0.75f)
                                        full -> GoldAccent.copy(alpha = 0.6f)
                                        else -> BorderSubtle
                                    },
                                ),
                            ) {
                                Text(
                                    text = "$code $count/${SquadRules.MAX_PLAYERS_PER_CLUB}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = when {
                                        over -> ErrorRed
                                        full -> GoldAccent
                                        else -> TextMuted
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                if (state.overLimitClubs.isNotEmpty()) {
                    Surface(
                        color = ErrorRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = SquadRules.MAX_CLUB_ERROR_MESSAGE,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ErrorRed,
                            )
                        }
                    }
                }
            }
        }

        if (coachMode) {
            item {
                val activeCoach = state.selectedCoach
                val availableBudget = state.budgetRemainingTnd + (activeCoach?.priceTnd ?: 0L)
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Budget disponible pour l'entraîneur : ${BudgetFormatter.formatCompactTnd(availableBudget)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = SuccessGreen,
                        )
                        Text(
                            text = "L'entraîneur est exclu du quota de ${SquadRules.MAX_PLAYERS_PER_CLUB} joueurs par club. Changer d'entraîneur consomme 1 transfert gratuit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher un entraîneur ou un club…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldAccent,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfers_coach_search"),
                )
            }
            val currentCoach = state.selectedCoach
            val maxCoachBudget = state.budgetRemainingTnd + (currentCoach?.priceTnd ?: 0L)
            val currentCoachLocked = currentCoach != null && state.isClubLocked(currentCoach.clubCode)
            val q = searchQuery.trim().lowercase()
            val filteredCoaches = state.coaches.filter { c ->
                q.isEmpty() ||
                    c.name.lowercase().contains(q) ||
                    c.clubName.lowercase().contains(q) ||
                    c.clubCode.lowercase().contains(q)
            }
            items(filteredCoaches, key = { "coach_${it.id}" }) { coach ->
                val isSelected = coach.id == currentCoach?.id
                val targetLock = state.lockInfoFor(coach.clubCode)
                val targetLocked = targetLock?.isLocked == true
                val overBudget = !isSelected && coach.priceTnd > maxCoachBudget
                val blockedReason = when {
                    currentCoachLocked && !isSelected -> "Entraîneur actuel verrouillé (${currentCoach?.clubCode})."
                    targetLocked -> targetLock?.reasonFr ?: "${coach.clubCode} verrouillé."
                    overBudget -> "Budget insuffisant (${BudgetFormatter.formatCompactTnd(coach.priceTnd)} > ${BudgetFormatter.formatCompactTnd(maxCoachBudget)})."
                    else -> null
                }
                CoachCard(
                    coach = coach,
                    isSelected = isSelected,
                    isLocked = targetLocked || (currentCoachLocked && !isSelected),
                    blockedReason = blockedReason,
                    actionLabel = if (isSelected) "Retirer" else if (currentCoach != null) "Remplacer" else "Choisir",
                    onAction = {
                        if (isSelected) onSelectCoach(null) else onSelectCoach(coach.id)
                    },
                )
            }
        } else if (outPlayer == null) {
            item {
                Text(
                    text = "1. CHOISISSEZ LE JOUEUR SORTANT (${state.squad.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                )
            }

            items(state.squad.sortedBy { Position.fromName(it.player.position).ordinal }, key = { "out_${it.player.id}" }) { sp ->
                val outLockInfo = state.lockInfoFor(sp.player.clubCode)
                val isOutLocked = outLockInfo?.isLocked == true
                SurfaceCard(
                    borderColor = if (isOutLocked) ErrorRed.copy(alpha = 0.6f) else BorderSubtle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectOutPlayer(if (isOutLocked) null else sp.player.id) }
                        .testTag("transfer_out_${sp.player.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        ClubJerseyBadge(
                            clubCode = sp.player.clubCode,
                            colorHex = sp.player.clubColorHex,
                            shirtNumber = sp.player.shirtNumber,
                            size = 40.dp,
                            highlightGold = sp.isCaptain,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sp.player.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isOutLocked) TextMuted else TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PositionBadge(position = Position.fromName(sp.player.position))
                                Text(
                                    text = "${sp.player.clubCode} • ${if (sp.isStarter) "Titulaire" else "Banc"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                            if (isOutLocked) {
                                Text(
                                    text = "Verrouillé${outLockInfo?.lockTimeLabel?.let { " ($it)" }.orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ErrorRed,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = sp.player.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "À vérifier",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isOutLocked) TextMuted else GoldAccent,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (isOutLocked) Icons.Rounded.Lock else Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = if (isOutLocked) ErrorRed else TextMuted,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (isOutLocked) " Verrouillé" else "Replace Player",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOutLocked) ErrorRed else TextMuted,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    color = RoyalBlue,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, GoldAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "REPLACE PLAYER • ${Position.fromName(outPlayer.position).pluralFr.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = outPlayer.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                            )
                            Text(
                                text = "${outPlayer.club} • ${outPlayer.priceTnd?.let { "Libère ${BudgetFormatter.formatCompactTnd(it)}" } ?: "Prix : À vérifier"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        IconButton(
                            onClick = { onSelectOutPlayer(null) },
                            modifier = Modifier.testTag("transfer_cancel_out"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Changer le joueur sortant", tint = GoldAccent)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Rechercher un ${Position.fromName(outPlayer.position).labelFr.lowercase()} ou un club…",
                            color = TextMuted,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = GoldAccent) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer", tint = TextMuted)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = NavySurface,
                        unfocusedContainerColor = NavySurface,
                        focusedBorderColor = GoldAccent,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        cursorColor = GoldAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfers_search_input"),
                )
            }

            item {
                val maxSpend = state.budgetRemainingTnd + (outPlayer.priceTnd ?: 0L)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = affordableOnly,
                            onClick = { affordableOnly = !affordableOnly },
                            label = { Text("Budget ≤ ${BudgetFormatter.formatCompactTnd(maxSpend)}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = GoldAccent,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("transfers_affordable_chip"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = clubFilter == null,
                            onClick = { clubFilter = null },
                            label = { Text("Tous (${availableClubCodes.size})", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = GoldAccent,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                    items(availableClubCodes, key = { "tclub_$it" }) { code ->
                        val selected = clubFilter == code
                        val count = state.clubCountFor(code)
                        FilterChip(
                            selected = selected,
                            onClick = { clubFilter = if (selected) null else code },
                            label = {
                                Text(
                                    text = if (count > 0) "$code ($count/${SquadRules.MAX_PLAYERS_PER_CLUB})" else code,
                                    maxLines = 1,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = GoldAccent,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
            }

            item {
                val maxSpend = state.budgetRemainingTnd + (outPlayer.priceTnd ?: 0L)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "2. REMPLAÇANTS (${replacementCandidates.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                    )
                    Text(
                        text = "Max : ${BudgetFormatter.formatCompactTnd(maxSpend)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessGreen,
                    )
                }
            }

            if (replacementCandidates.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Text(
                                text = "Aucun remplaçant trouvé",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite,
                            )
                            Text(
                                text = "Essayez un autre filtre ou club.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                    }
                }
            }

            items(replacementCandidates, key = { "in_${it.id}" }) { candidate ->
                val outPrice = outPlayer.priceTnd ?: 0L
                val inPrice = candidate.priceTnd ?: 0L
                val priceDelta = inPrice - outPrice
                val canAfford = (state.budgetRemainingTnd - priceDelta) >= 0
                val squadClubsExcludingOut = state.squad
                    .filter { it.player.id != outPlayer.id }
                    .map { it.player.clubCode }
                val clubLimitReached = SquadRules.wouldExceedClubLimit(
                    squadClubCodesExcludingOut = squadClubsExcludingOut,
                    incomingClubCode = candidate.clubCode,
                )
                val inLockInfo = state.lockInfoFor(candidate.clubCode)
                val outLockInfo = state.lockInfoFor(outPlayer.clubCode)
                val isMatchLocked = inLockInfo?.isLocked == true || outLockInfo?.isLocked == true
                val existingClubCount = state.clubCountFor(candidate.clubCode)
                val isSelectable = canAfford && !clubLimitReached && !isMatchLocked

                SurfaceCard(
                    borderColor = when {
                        isMatchLocked || clubLimitReached -> ErrorRed.copy(alpha = 0.55f)
                        !canAfford -> ErrorRed.copy(alpha = 0.4f)
                        else -> BorderSubtle
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        ClubJerseyBadge(
                            clubCode = candidate.clubCode,
                            colorHex = candidate.clubColorHex,
                            shirtNumber = candidate.shirtNumber,
                            size = 42.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelectable) TextWhite else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${candidate.club} ($existingClubCount/${SquadRules.MAX_PLAYERS_PER_CLUB}) • ${candidate.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "Prix : À vérifier"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val projectedRemaining = state.budgetRemainingTnd - priceDelta
                            val statusText = when {
                                outLockInfo?.isLocked == true -> "${outPlayer.clubCode} verrouillé (${outLockInfo.lockTimeLabel ?: "6h"})"
                                inLockInfo?.isLocked == true -> "${candidate.clubCode} verrouillé (${inLockInfo.lockTimeLabel ?: "6h"})"
                                clubLimitReached -> SquadRules.MAX_CLUB_ERROR_MESSAGE
                                !canAfford -> "Budget insuffisant (${BudgetFormatter.formatCompactTnd(projectedRemaining)})"
                                candidate.priceTnd == null || outPlayer.priceTnd == null -> "Prix officiel fixe (en attente)"
                                priceDelta > 0 -> "Coût : +${BudgetFormatter.formatCompactTnd(priceDelta)} • Reste : ${BudgetFormatter.formatCompactTnd(projectedRemaining)}"
                                priceDelta < 0 -> "Économie : ${BudgetFormatter.formatCompactTnd(-priceDelta)} • Reste : ${BudgetFormatter.formatCompactTnd(projectedRemaining)}"
                                else -> "Même prix • Reste : ${BudgetFormatter.formatCompactTnd(projectedRemaining)}"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isMatchLocked || clubLimitReached || !canAfford -> ErrorRed
                                    candidate.priceTnd == null || outPlayer.priceTnd == null -> GoldAccent
                                    priceDelta <= 0 -> SuccessGreen
                                    else -> GoldAccent
                                },
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onExecuteTransfer(outPlayer.id, candidate.id) },
                            enabled = isMatchLocked || canAfford || clubLimitReached,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    isMatchLocked || clubLimitReached -> ErrorRed.copy(alpha = 0.22f)
                                    canAfford -> GoldAccent
                                    else -> NavySurfaceElevated
                                },
                                contentColor = when {
                                    isMatchLocked || clubLimitReached -> ErrorRed
                                    canAfford -> NavyDeep
                                    else -> TextMuted
                                },
                                disabledContainerColor = NavySurfaceElevated,
                                disabledContentColor = TextMuted,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("transfer_confirm_${candidate.id}"),
                        ) {
                            Icon(
                                imageVector = if (isMatchLocked || clubLimitReached) Icons.Rounded.Lock else Icons.Rounded.SyncAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                when {
                                    isMatchLocked -> "Match"
                                    clubLimitReached -> "Max 3"
                                    else -> "Signer"
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        if (state.transferLogs.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "HISTORIQUE DES TRANSFERTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                    )
                }
            }
            items(state.transferLogs, key = { "log_${it.id}" }) { log ->
                SurfaceCard(
                    color = NavySurface.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = log.outPlayerName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(14.dp),
                                )
                                Text(
                                    text = log.inPlayerName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = SuccessGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                            Text(
                                text = "Journée ${log.matchweekNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        Text(
                            text = log.priceDeltaTnd?.let { delta ->
                                if (delta > 0) "+${BudgetFormatter.formatCompactTnd(delta)}"
                                else BudgetFormatter.formatCompactTnd(delta)
                            } ?: "À vérifier",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                log.priceDeltaTnd == null -> TextMuted
                                log.priceDeltaTnd > 0 -> GoldAccent
                                else -> SuccessGreen
                            },
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
