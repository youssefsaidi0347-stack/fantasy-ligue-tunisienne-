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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.ui.components.ClubJerseyBadge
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
    onSelectOutPlayer: (String?) -> Unit,
    onExecuteTransfer: (outPlayerId: String, inPlayerId: String) -> Unit,
) {
    val outPlayer = state.squad.firstOrNull { it.player.id == state.transferOutPlayerId }?.player
    val squadIds = state.squadPlayerIds

    val replacementCandidates: List<PlayerEntity> = if (outPlayer != null) {
        val pos = Position.fromName(outPlayer.position)
        state.allPlayers
            .filter { it.id !in squadIds && Position.fromName(it.position) == pos }
            .sortedWith(compareBy<PlayerEntity> { it.club }.thenBy { it.name })
    } else {
        emptyList()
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
                subtitle = "15 joueurs • Plusieurs joueurs par club autorisés",
            )
        }

        // Budget & free transfers summary
        item {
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
        }

        if (outPlayer == null) {
            item {
                Text(
                    text = "1. CHOISISSEZ LE JOUEUR SORTANT (${state.squad.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                )
            }

            items(state.squad.sortedBy { Position.fromName(it.player.position).ordinal }, key = { "out_${it.player.id}" }) { sp ->
                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectOutPlayer(sp.player.id) }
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
                                color = TextWhite,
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
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = sp.player.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "À vérifier",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Remplacer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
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
                                text = "JOUEUR SORTANT",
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
                val maxSpend = state.budgetRemainingTnd + (outPlayer.priceTnd ?: 0L)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "2. REMPLAÇANTS (${Position.fromName(outPlayer.position).pluralFr.uppercase()})",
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

            items(replacementCandidates, key = { "in_${it.id}" }) { candidate ->
                val outPrice = outPlayer.priceTnd ?: 0L
                val inPrice = candidate.priceTnd ?: 0L
                val priceDelta = inPrice - outPrice
                val canAfford = (state.budgetRemainingTnd - priceDelta) >= 0

                SurfaceCard(
                    borderColor = if (canAfford) BorderSubtle else ErrorRed.copy(alpha = 0.4f),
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
                                color = if (canAfford) TextWhite else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${candidate.club} • ${candidate.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "Prix : À vérifier"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val statusText = when {
                                !canAfford -> "Budget insuffisant (${BudgetFormatter.formatCompactTnd(state.budgetRemainingTnd - priceDelta)})"
                                candidate.priceTnd == null || outPlayer.priceTnd == null -> "Prix à vérifier • modifiable dans Joueurs"
                                priceDelta > 0 -> "Coût : +${BudgetFormatter.formatCompactTnd(priceDelta)}"
                                priceDelta < 0 -> "Économie : ${BudgetFormatter.formatCompactTnd(-priceDelta)}"
                                else -> "Même prix"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    !canAfford -> ErrorRed
                                    candidate.priceTnd == null || outPlayer.priceTnd == null -> GoldAccent
                                    priceDelta <= 0 -> SuccessGreen
                                    else -> GoldAccent
                                },
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onExecuteTransfer(outPlayer.id, candidate.id) },
                            enabled = canAfford,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (canAfford) GoldAccent else NavySurfaceElevated,
                                contentColor = NavyDeep,
                                disabledContainerColor = NavySurfaceElevated,
                                disabledContentColor = TextMuted,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("transfer_confirm_${candidate.id}"),
                        ) {
                            Icon(Icons.Rounded.SyncAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Signer", fontWeight = FontWeight.Bold)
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
