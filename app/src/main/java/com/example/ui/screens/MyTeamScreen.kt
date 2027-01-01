package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BudgetFormatter
import com.example.data.model.Formation
import com.example.data.model.Position
import com.example.data.model.SquadRules
import com.example.ui.components.ClubKitJerseyImage
import com.example.ui.components.CoachCard
import com.example.ui.components.FootballPitchView
import com.example.ui.components.PlayerDetailSheet
import com.example.ui.components.PositionBadge
import com.example.ui.components.ScreenTitleHeader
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
import com.example.ui.viewmodel.SquadPlayerUi

@Composable
fun MyTeamScreen(
    state: FantasyUiState,
    onSelectFormation: (Formation) -> Unit,
    onSetCaptain: (String) -> Unit,
    onSetViceCaptain: ((String) -> Unit)? = null,
    onSwapPlayerTap: (String) -> Unit,
    onCancelSwap: () -> Unit,
    onOpenTransferForPlayer: (String) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenCoachPicker: () -> Unit = {},
    onUpdateTeamName: (String) -> Unit,
    onResetDemoTeam: () -> Unit,
    onOpenReminders: () -> Unit,
) {
    var inspectedPlayer by remember { mutableStateOf<SquadPlayerUi?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val spentFraction = (state.teamValueTnd.toFloat() / state.budgetTotalTnd.toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitleHeader(
                title = "Mon équipe",
                subtitle = "${state.userTeam?.teamName ?: "Mon Équipe"} • ${state.squad.size}/15 joueurs",
                trailing = {
                    Row {
                        IconButton(
                            onClick = { showRenameDialog = true },
                            modifier = Modifier.testTag("team_rename_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Renommer l'équipe", tint = TextWhite)
                        }
                        IconButton(
                            onClick = onOpenReminders,
                            modifier = Modifier.testTag("team_reminders_button"),
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = "Rappels de journée",
                                tint = GoldAccent,
                            )
                        }
                    }
                },
            )
        }

        // Virtual Budget & Points Summary Card
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Budget virtuel : ${BudgetFormatter.formatFullTnd(state.budgetTotalTnd)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                            Text(
                                text = "Restant : ${BudgetFormatter.formatFullTnd(state.budgetRemainingTnd)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SuccessGreen,
                            )
                        }
                        Surface(
                            color = GoldAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = if (state.hasVerifiedPoints) "${state.totalPoints} pts" else "À vérifier",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GoldAccent,
                                )
                                Text(
                                    text = "Capitaine x2",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { spentFraction },
                        color = GoldAccent,
                        trackColor = NavyDeep,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (state.unpricedSquadCount > 0) {
                                "${state.unpricedSquadCount} prix à vérifier"
                            } else {
                                "Dépensé : ${BudgetFormatter.formatCompactTnd(state.teamValueTnd)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.unpricedSquadCount > 0) GoldAccent else TextMuted,
                        )
                        val cap = state.squad.firstOrNull { it.isCaptain }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "C : ${cap?.player?.shortName ?: "-"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent,
                            )
                        }
                    }

                    if (state.clubDisplayCounts.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            item {
                                Text(
                                    text = "MAX ${SquadRules.MAX_PLAYERS_PER_CLUB}/CLUB :",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextMuted,
                                )
                            }
                            items(state.clubDisplayCounts, key = { "team_quota_${it.first}" }) { (code, count) ->
                                val over = count > SquadRules.MAX_PLAYERS_PER_CLUB
                                val full = count == SquadRules.MAX_PLAYERS_PER_CLUB
                                Surface(
                                    color = when {
                                        over -> ErrorRed.copy(alpha = 0.2f)
                                        full -> GoldAccent.copy(alpha = 0.16f)
                                        else -> NavyDeep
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
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.overLimitClubs.isNotEmpty()) {
            item {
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

        if (state.lockedClubsInSquad.isNotEmpty()) {
            item {
                Surface(
                    color = ErrorRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("locked_clubs_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Clubs verrouillés",
                            tint = ErrorRed,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val lockedSummary = state.lockedClubsInSquad.joinToString(" • ") { info ->
                            if (info.lockTimeLabel != null) "${info.clubCode} (${info.lockTimeLabel})" else info.clubCode
                        }
                        Text(
                            text = "Verrouillés : $lockedSummary — Les autres clubs restent modifiables.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextWhite,
                        )
                    }
                }
            }
        }

        // Formation Selector Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "FORMATION TACTIQUE",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                    )
                    Text(
                        text = "${state.starters.size} tit. • ${state.bench.size} remp.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(Formation.entries, key = { it.name }) { formation ->
                        val selected = state.formation == formation
                        Surface(
                            onClick = { onSelectFormation(formation) },
                            color = if (selected) RoyalBlue else NavySurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) GoldAccent else BorderSubtle,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("formation_chip_${formation.displayName}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Text(
                                    text = formation.displayName,
                                    color = if (selected) GoldAccent else TextMuted,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = state.swapPendingPlayerId != null) {
                val pendingName = state.squad.firstOrNull { it.player.id == state.swapPendingPlayerId }?.player?.shortName ?: ""
                Surface(
                    color = GoldAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Échange actif : touchez un joueur du même poste que $pendingName.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWhite,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onCancelSwap) {
                            Icon(Icons.Rounded.Close, contentDescription = "Annuler l'échange", tint = GoldAccent)
                        }
                    }
                }
            }
        }

        // Football Pitch View
        item {
            FootballPitchView(
                formation = state.formation,
                starters = state.starters,
                swapPendingPlayerId = state.swapPendingPlayerId,
                clubLocks = state.clubLocks,
                onPlayerClick = { sp ->
                    if (state.swapPendingPlayerId != null) {
                        onSwapPlayerTap(sp.player.id)
                    } else {
                        inspectedPlayer = sp
                    }
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Touchez un joueur pour modifier son prix, le nommer capitaine (x2), le remplacer ou le transférer.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Bench (4 substitutes) inside an elevated 2D dugout tray
        item {
            SurfaceCard(
                color = NavyDeep.copy(alpha = 0.92f),
                borderColor = GoldAccent.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "REMPLAÇANTS (${state.bench.size})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = GoldAccent,
                            modifier = Modifier.testTag("bench_section_header"),
                        )
                        Text(
                            text = "1G • 3 CHAMP",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                    }
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWideBench = maxWidth >= 600.dp
                        val benchJerseyW = if (isWideBench) 58.dp else 48.dp
                        val benchJerseyH = if (isWideBench) 68.dp else 58.dp
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bench_row"),
                        ) {
                            state.bench.forEach { sp ->
                                val isSelected = sp.player.id == state.swapPendingPlayerId
                                val isLocked = state.isClubLocked(sp.player.clubCode)
                                Surface(
                                    color = if (isSelected) GoldAccent.copy(alpha = 0.2f) else NavySurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSelected || isLocked) 1.5.dp else 1.dp,
                                        color = when {
                                            isSelected -> GoldAccent
                                            isLocked -> ErrorRed.copy(alpha = 0.7f)
                                            else -> BorderSubtle.copy(alpha = 0.85f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (state.swapPendingPlayerId != null) {
                                                onSwapPlayerTap(sp.player.id)
                                            } else {
                                                inspectedPlayer = sp
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 3.dp)
                                        .testTag("bench_player_${sp.player.id}"),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(0.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .width(benchJerseyW)
                                                .height(benchJerseyH),
                                        ) {
                                            ClubKitJerseyImage(
                                                clubCode = sp.player.clubCode,
                                                fallbackColorHex = sp.player.clubColorHex,
                                                highlightGold = isSelected,
                                                contentDescription = "Maillot ${sp.player.club}",
                                                modifier = Modifier
                                                    .widthIn(max = benchJerseyW)
                                                    .heightIn(max = benchJerseyH)
                                                    .aspectRatio(48f / 58f)
                                                    .testTag("bench_jersey_${sp.player.id}"),
                                            )
                                            if (isLocked) {
                                                Surface(
                                                    color = ErrorRed,
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .size(16.dp)
                                                        .testTag("bench_lock_${sp.player.id}"),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Lock,
                                                            contentDescription = "${sp.player.clubCode} verrouillé",
                                                            tint = TextWhite,
                                                            modifier = Modifier.size(9.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = sp.player.shortName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isLocked) TextMuted else TextWhite,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        PositionBadge(position = Position.fromName(sp.player.position))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Coach Fantasy slot (hors quota 3 joueurs/club)
        item {
            SurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_coach_slot"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "ENTRAÎNEUR FANTASY",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldAccent,
                        )
                        Text(
                            text = "Hors quota 3/club",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SuccessGreen,
                        )
                    }
                    val coach = state.selectedCoach
                    if (coach != null) {
                        CoachCard(
                            coach = coach,
                            isSelected = true,
                            isLocked = state.isClubLocked(coach.clubCode),
                            blockedReason = state.lockInfoFor(coach.clubCode)
                                ?.takeIf { it.isLocked }
                                ?.reasonFr,
                            actionLabel = "Changer d'entraîneur",
                            onAction = onOpenCoachPicker,
                        )
                    } else {
                        Text(
                            text = "Aucun entraîneur sélectionné. Choisissez parmi les 16 entraîneurs vérifiés de Ligue 1 (inclus dans le budget de 100 M TND).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                        OutlinedButton(
                            onClick = onOpenCoachPicker,
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("team_pick_coach_button"),
                        ) {
                            Text(
                                text = "Choisir mon entraîneur",
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onOpenTransfers,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalBlue,
                        contentColor = TextWhite,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("team_go_transfers_button"),
                ) {
                    Icon(Icons.Rounded.SyncAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Transferts", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("team_reset_demo_button"),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Réinitialiser", tint = TextMuted, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Réinit.", color = TextMuted)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    inspectedPlayer?.let { sp ->
        val freshPlayer = state.allPlayers.firstOrNull { it.id == sp.player.id } ?: sp.player
        PlayerDetailSheet(
            player = freshPlayer,
            isInSquad = true,
            isStarter = sp.isStarter,
            isCaptain = sp.isCaptain,
            isViceCaptain = sp.isViceCaptain,
            lockInfo = state.lockInfoFor(freshPlayer.clubCode),
            historyEntries = state.historyForPlayer(freshPlayer.id),
            playedMatchweeks = state.playedMatchweeks,
            onDismiss = { inspectedPlayer = null },
            onSetCaptain = { onSetCaptain(freshPlayer.id) },
            onSetViceCaptain = onSetViceCaptain?.let { fn -> { fn(freshPlayer.id) } },
            onStartSwap = { onSwapPlayerTap(freshPlayer.id) },
            onTransferPlayer = { onOpenTransferForPlayer(freshPlayer.id) },
        )
    }

    if (showRenameDialog) {
        var nameInput by remember { mutableStateOf(state.userTeam?.teamName ?: "") }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = NavySurface,
            titleContentColor = TextWhite,
            textContentColor = TextMuted,
            title = { Text("Nom de votre équipe") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nouveau nom") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_team_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTeamName(nameInput)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDeep),
                    modifier = Modifier.testTag("rename_team_confirm"),
                ) {
                    Text("Enregistrer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Annuler", color = TextMuted)
                }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = NavySurface,
            titleContentColor = TextWhite,
            textContentColor = TextMuted,
            title = { Text("Réinitialiser l'équipe ?") },
            text = {
                Text("Votre effectif reviendra à la sélection initiale de 15 joueurs issue des 8 clubs fournis.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetDemoTeam()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDeep),
                ) {
                    Text("Réinitialiser", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Annuler", color = TextMuted)
                }
            },
        )
    }
}
