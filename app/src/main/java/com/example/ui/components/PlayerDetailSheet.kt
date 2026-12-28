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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.Position
import com.example.ui.theme.BorderSubtle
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
    onDismiss: () -> Unit,
    onEditPrice: ((Long?) -> Unit)? = null,
    onSetCaptain: (() -> Unit)? = null,
    onStartSwap: (() -> Unit)? = null,
    onTransferPlayer: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pos = Position.fromName(player.position)
    var showPriceDialog by remember { mutableStateOf(false) }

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

            // Editable Price action
            if (onEditPrice != null) {
                OutlinedButton(
                    onClick = { showPriceDialog = true },
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_edit_price_button"),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (player.priceTnd == null) {
                            "Définir le prix (TND)"
                        } else {
                            "Modifier le prix (${BudgetFormatter.formatFullTnd(player.priceTnd)})"
                        },
                        color = GoldAccent,
                        fontWeight = FontWeight.SemiBold,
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = NavyDeep,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sheet_make_captain_button"),
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Nommer Capitaine (points x2)",
                                fontWeight = FontWeight.Bold,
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
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_swap_button"),
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isStarter) "Remplacer" else "Titulariser",
                                    color = GoldAccent,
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoyalBlue,
                                    contentColor = TextWhite,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_transfer_button"),
                            ) {
                                Icon(Icons.Rounded.SyncAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Transférer", maxLines = 1)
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

    if (showPriceDialog && onEditPrice != null) {
        var priceInput by remember {
            mutableStateOf(player.priceTnd?.toString() ?: "")
        }
        AlertDialog(
            onDismissRequest = { showPriceDialog = false },
            containerColor = NavySurface,
            titleContentColor = TextWhite,
            textContentColor = TextMuted,
            title = { Text("Prix de ${player.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saisissez le prix en TND (ex. 6500000 pour 6,5 M TND). Laissez vide pour « À vérifier ».",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { raw ->
                            priceInput = raw.filter { it.isDigit() }
                        },
                        label = { Text("Prix en TND") },
                        placeholder = { Text("Ex. 5000000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_price_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = priceInput.trim().toLongOrNull()
                        onEditPrice(parsed)
                        showPriceDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDeep),
                    modifier = Modifier.testTag("edit_price_confirm_button"),
                ) {
                    Text("Enregistrer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (player.priceTnd != null) {
                        TextButton(
                            onClick = {
                                onEditPrice(null)
                                showPriceDialog = false
                                onDismiss()
                            },
                        ) {
                            Text("À vérifier", color = GoldAccent)
                        }
                    }
                    TextButton(onClick = { showPriceDialog = false }) {
                        Text("Annuler", color = TextMuted)
                    }
                }
            },
        )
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
