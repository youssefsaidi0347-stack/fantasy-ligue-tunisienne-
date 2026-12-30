package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.ClubMatchLockInfo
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
                    MiniStat("Clean sheet", player.cleanSheets?.toString() ?: "À vérif.")
                    MiniStat("Jaunes", player.yellowCards?.toString() ?: "À vérif.")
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
