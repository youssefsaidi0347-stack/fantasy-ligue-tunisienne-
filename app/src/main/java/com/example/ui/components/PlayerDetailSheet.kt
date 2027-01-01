package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerEntity
import com.example.data.local.PlayerMatchweekHistoryEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.ClubMatchLockInfo
import com.example.data.model.MatchweekHistoryStatus
import com.example.data.model.Position
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDetailSheet(
    player: PlayerEntity,
    isInSquad: Boolean,
    isStarter: Boolean,
    isCaptain: Boolean,
    isViceCaptain: Boolean = false,
    lockInfo: ClubMatchLockInfo? = null,
    historyEntries: List<PlayerMatchweekHistoryEntity> = emptyList(),
    playedMatchweeks: List<Int> = (1..12).toList(),
    onDismiss: () -> Unit,
    onSetCaptain: (() -> Unit)? = null,
    onSetViceCaptain: (() -> Unit)? = null,
    onStartSwap: (() -> Unit)? = null,
    onTransferPlayer: (() -> Unit)? = null,
) {
    val isClubLocked = lockInfo?.isLocked == true
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pos = Position.fromName(player.position)

    val pointsText = player.fantasyPoints?.let {
        if (isCaptain) "${it * 2} pts" else "$it pts"
    } ?: "À vérifier"

    val priceText = player.priceTnd?.let {
        BudgetFormatter.formatCompactTnd(it)
    } ?: "À vérifier"

    val lastWeekText = player.lastWeekPoints?.let {
        "${if (isCaptain) it * 2 else it} pts"
    } ?: "À vérifier"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NavySurface,
        contentColor = TextWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ClubJerseyBadge(
                    clubCode = player.clubCode,
                    colorHex = player.clubColorHex,
                    shirtNumber = player.shirtNumber,
                    size = 56.dp,
                    highlightGold = isCaptain,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PositionBadge(position = pos)
                        Text(
                            text = player.club,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = pointsText,
                        style = if (player.fantasyPoints != null) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        },
                        color = GoldAccent,
                    )
                    Text(
                        text = if (isCaptain) "Capitaine x2" else "Points fantasy",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }

            if (isClubLocked) {
                Surface(
                    color = ErrorRed.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_club_locked_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Club verrouillé",
                            tint = ErrorRed,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lockInfo?.reasonFr ?: "${player.clubCode} est verrouillé (6h avant le match).",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TextWhite,
                        )
                    }
                }
            }

            // Verification status banner
            Surface(
                color = GoldAccent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = player.verificationNote.ifBlank { "Informations officielles à vérifier" },
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldSoft,
                    )
                }
            }

            // Key attributes
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                StatMetricTile(
                    label = "Prix",
                    value = priceText,
                    accent = if (player.priceTnd != null) SuccessGreen else GoldAccent,
                    modifier = Modifier.weight(1f),
                )
                StatMetricTile(
                    label = "Journée préc.",
                    value = lastWeekText,
                    accent = TextWhite,
                    modifier = Modifier.weight(1f),
                )
                StatMetricTile(
                    label = "Statut",
                    value = player.verificationStatus,
                    accent = GoldAccent,
                    modifier = Modifier.weight(1f),
                )
            }

            // Fixed official price indicator (read-only)
            Surface(
                color = NavyDeep.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_fixed_price_notice"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Prix officiel fixe (administrateur uniquement)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }

            // Stats breakdown (À vérifier when null)
            Surface(
                color = NavyDeep.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    MiniStat("Buts", player.goals?.toString() ?: "À vérif.")
                    MiniStat("Passes", player.assists?.toString() ?: "À vérif.")
                    MiniStat("CS", player.cleanSheets?.toString() ?: "À vérif.")
                    MiniStat("Jaunes", player.yellowCards?.toString() ?: "À vérif.")
                    MiniStat("Rouges", player.redCards?.toString() ?: "À vérif.")
                }
            }

            // HISTORIQUE DES POINTS (données vérifiées uniquement — aucune donnée inventée)
            val historyRows = remember(historyEntries, playedMatchweeks) {
                val byMw = historyEntries.associateBy { it.matchweek }
                val mws = (playedMatchweeks + byMw.keys).distinct().sorted().ifEmpty { (1..12).toList() }
                mws.map { mw -> mw to byMw[mw] }
            }
            val verifiedEntries = remember(historyRows) {
                historyRows.mapNotNull { (mw, entry) ->
                    if (entry != null && entry.status == MatchweekHistoryStatus.VERIFIED.name && entry.points != null) {
                        mw to entry
                    } else null
                }
            }
            val historySeasonTotal = if (verifiedEntries.isNotEmpty()) {
                verifiedEntries.sumOf { it.second.points ?: 0 }
            } else {
                player.fantasyPoints
            }

            Surface(
                color = NavyDeep.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_points_history_section"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "HISTORIQUE DES POINTS",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = GoldSoft,
                            )
                        }
                        Text(
                            text = historySeasonTotal?.let { "Total : $it pts" } ?: "Total : À vérifier",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextWhite,
                        )
                    }

                    Text(
                        text = "Barème : Victoire confirmée +5 • But +6 • Passe +4 • Jaune -2 • Rouge -4",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )

                    if (verifiedEntries.isNotEmpty()) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            val values = verifiedEntries.map { (it.second.points ?: 0).toFloat() }
                            val minV = minOf(0f, values.minOrNull() ?: 0f)
                            val maxV = maxOf(6f, values.maxOrNull() ?: 6f)
                            val span = (maxV - minV).coerceAtLeast(1f)
                            val zeroY = size.height * (1f - (0f - minV) / span)

                            drawLine(
                                color = BorderSubtle.copy(alpha = 0.7f),
                                start = Offset(0f, zeroY),
                                end = Offset(size.width, zeroY),
                                strokeWidth = 2f,
                            )

                            val stepX = if (values.size > 1) size.width / (values.size - 1) else 0f
                            val points = values.mapIndexed { idx, v ->
                                val x = if (values.size > 1) idx * stepX else size.width / 2f
                                val y = size.height * (1f - (v - minV) / span)
                                Offset(x, y)
                            }
                            if (points.size > 1) {
                                val path = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                                }
                                drawPath(
                                    path = path,
                                    color = GoldAccent,
                                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }
                            points.forEach { pt ->
                                drawCircle(color = NavyDeep, radius = 9f, center = pt)
                                drawCircle(color = GoldAccent, radius = 6f, center = pt)
                            }
                        }
                    } else {
                        Text(
                            text = "Données indisponibles pour le graphique : aucune feuille de match vérifiée enregistrée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }

                    // Tableau par journée (strictement honnête : aucune valeur inventée)
                    historyRows.forEach { (mw, entry) ->
                        val verified = entry != null && entry.status == MatchweekHistoryStatus.VERIFIED.name && entry.points != null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                        ) {
                            Text(
                                text = "Journée $mw",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextWhite,
                            )
                            Text(
                                text = if (verified) {
                                    val pts = entry!!.points!!
                                    val tags = buildList {
                                        if (entry.goals > 0) add("${entry.goals}B")
                                        if (entry.assists > 0) add("${entry.assists}P")
                                        if (entry.teamWinBonus) add("+5V")
                                        if (entry.yellowCards > 0) add("${entry.yellowCards}J")
                                        if (entry.redCards > 0) add("${entry.redCards}R")
                                    }.joinToString(" ")
                                    if (tags.isNotEmpty()) "$pts pts ($tags)" else "$pts pts"
                                } else {
                                    "Données indisponibles"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (verified) GoldAccent else TextMuted,
                            )
                        }
                    }
                }
            }

            // Squad actions
            if (isInSquad) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isStarter && !isCaptain && onSetCaptain != null) {
                        Button(
                            onClick = {
                                onSetCaptain()
                                onDismiss()
                            },
                            enabled = !isClubLocked,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = NavyDeep,
                                disabledContainerColor = NavyDeep,
                                disabledContentColor = TextMuted,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sheet_make_captain_button"),
                        ) {
                            Icon(
                                if (isClubLocked) Icons.Rounded.Lock else Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isClubLocked) "Capitaine verrouillé" else "Nommer Capitaine (points x2)",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (isStarter && !isCaptain && !isViceCaptain && onSetViceCaptain != null) {
                        OutlinedButton(
                            onClick = {
                                onSetViceCaptain()
                                onDismiss()
                            },
                            enabled = !isClubLocked,
                            border = BorderStroke(1.dp, if (isClubLocked) BorderSubtle else GoldAccent.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sheet_make_vice_captain_button"),
                        ) {
                            Icon(
                                if (isClubLocked) Icons.Rounded.Lock else Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (isClubLocked) TextMuted else GoldSoft,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isClubLocked) "Vice-capitaine verrouillé" else "Nommer Vice-capitaine (V)",
                                color = if (isClubLocked) TextMuted else GoldSoft,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (onStartSwap != null) {
                            OutlinedButton(
                                onClick = {
                                    onStartSwap()
                                    onDismiss()
                                },
                                enabled = !isClubLocked,
                                border = BorderStroke(1.dp, if (isClubLocked) BorderSubtle else GoldAccent.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_swap_button"),
                            ) {
                                Icon(
                                    if (isClubLocked) Icons.Rounded.Lock else Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = if (isClubLocked) TextMuted else GoldAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isClubLocked) "Verrouillé" else if (isStarter) "Échanger" else "Titulariser",
                                    color = if (isClubLocked) TextMuted else GoldAccent,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (onTransferPlayer != null) {
                            Button(
                                onClick = {
                                    onTransferPlayer()
                                    onDismiss()
                                },
                                enabled = !isClubLocked,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoyalBlue,
                                    contentColor = TextWhite,
                                    disabledContainerColor = NavyDeep,
                                    disabledContentColor = TextMuted,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_transfer_button"),
                            ) {
                                Icon(
                                    if (isClubLocked) Icons.Rounded.Lock else Icons.Rounded.SyncAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isClubLocked) "Verrouillé" else "Replace Player", maxLines = 1)
                            }
                        }
                    }
                }
            } else if (onTransferPlayer != null) {
                Button(
                    onClick = {
                        onTransferPlayer()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalBlue,
                        contentColor = TextWhite,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sheet_open_market_button"),
                ) {
                    Icon(Icons.Rounded.SyncAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ouvrir le marché des transferts")
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = TextWhite,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}
