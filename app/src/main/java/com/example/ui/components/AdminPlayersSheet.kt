package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.Position
import com.example.data.remote.PlayerOverride
import com.example.data.remote.PlayerOverrideValidator
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.launch
import java.util.Locale

private data class PendingPlayerChange(
    val player: PlayerEntity,
    val newName: String,
    val newShortName: String,
    val newPriceTnd: Long,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPlayersSheet(
    players: List<PlayerEntity>,
    onSaveOverride: suspend (playerId: String, name: String, shortName: String, priceTnd: Long) -> Result<PlayerOverride>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedClubCode by remember { mutableStateOf<String?>(null) }
    var editingPlayer by remember { mutableStateOf<PlayerEntity?>(null) }
    var editName by remember { mutableStateOf("") }
    var editShortName by remember { mutableStateOf("") }
    var editPriceMillions by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingPlayerChange?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val clubCodes = remember(players) {
        players.map { it.clubCode }.distinct().sorted()
    }

    val filteredPlayers = remember(players, searchQuery, selectedClubCode) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        players.filter { p ->
            val matchesClub = selectedClubCode == null || p.clubCode == selectedClubCode
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase(Locale.ROOT).contains(q) ||
                p.shortName.lowercase(Locale.ROOT).contains(q) ||
                p.club.lowercase(Locale.ROOT).contains(q) ||
                p.clubCode.lowercase(Locale.ROOT).contains(q) ||
                p.id.lowercase(Locale.ROOT).contains(q)
            matchesClub && matchesQuery
        }.sortedWith(
            compareBy<PlayerEntity> { it.clubCode }
                .thenBy { Position.fromName(it.position).ordinal }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GoldAccent,
        unfocusedBorderColor = BorderSubtle,
        focusedTextColor = TextWhite,
        unfocusedTextColor = TextWhite,
        focusedLabelColor = GoldAccent,
        unfocusedLabelColor = TextMuted,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NavySurface,
        contentColor = TextWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ADMIN • JOUEURS",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextWhite,
                    )
                    Text(
                        text = "Nom & prix uniquement • ${players.size} joueurs conservés",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("admin_players_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fermer le panneau admin",
                        tint = TextMuted,
                    )
                }
            }

            Surface(
                color = RoyalBlue.copy(alpha = 0.25f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = GoldSoft,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sécurisé Firestore : ID, club, poste, points, budgets et classements restent verrouillés. Aucune suppression ni ajout possible.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextWhite.copy(alpha = 0.9f),
                    )
                }
            }

            feedback?.let { (ok, msg) ->
                Surface(
                    color = (if (ok) SuccessGreen else ErrorRed).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, (if (ok) SuccessGreen else ErrorRed).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ok) SuccessGreen else ErrorRed,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            if (editingPlayer != null) {
                val player = editingPlayer!!
                Surface(
                    color = NavySurfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "MODIFIER LE JOUEUR",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = GoldAccent,
                                )
                                Text(
                                    text = "${player.id} • ${player.clubCode} • ${Position.fromName(player.position).name} • Pts : ${player.fantasyPoints ?: "—"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                )
                            }
                            TextButton(onClick = {
                                editingPlayer = null
                                editError = null
                            }) {
                                Text("Annuler", color = TextMuted)
                            }
                        }

                        OutlinedTextField(
                            value = editName,
                            onValueChange = {
                                editName = it
                                editShortName = PlayerOverrideValidator.deriveShortName(it)
                                editError = null
                            },
                            label = { Text("Nom et prénom complets") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_player_name_input"),
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = editShortName,
                                onValueChange = {
                                    editShortName = it
                                    editError = null
                                },
                                label = { Text("Nom maillot") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_player_short_name_input"),
                            )
                            OutlinedTextField(
                                value = editPriceMillions,
                                onValueChange = {
                                    editPriceMillions = it
                                    editError = null
                                },
                                label = { Text("Prix (M TND)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("admin_player_price_input"),
                            )
                        }

                        editError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                        }

                        Button(
                            onClick = {
                                val parsedPrice = PlayerOverrideValidator.parseMillionsToTnd(editPriceMillions)
                                val cleanName = editName.trim()
                                val cleanShort = editShortName.trim().ifEmpty {
                                    PlayerOverrideValidator.deriveShortName(cleanName)
                                }
                                if (parsedPrice == null) {
                                    editError = "Saisissez un prix valide en millions (ex. 5.5)."
                                    return@Button
                                }
                                val err = PlayerOverrideValidator.validate(player.id, cleanName, cleanShort, parsedPrice)
                                if (err != null) {
                                    editError = err
                                    return@Button
                                }
                                pendingConfirm = PendingPlayerChange(
                                    player = player,
                                    newName = cleanName,
                                    newShortName = cleanShort,
                                    newPriceTnd = parsedPrice,
                                )
                            },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = NavyDeep,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_player_review_button"),
                        ) {
                            Text(
                                text = "VÉRIFIER ET ENREGISTRER",
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher par nom, prénom ou club…", color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted)
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Effacer la recherche", tint = TextMuted)
                        }
                    }
                } else null,
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_players_search"),
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedClubCode == null,
                        onClick = { selectedClubCode = null },
                        label = { Text("Tous (${players.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldAccent,
                            selectedLabelColor = NavyDeep,
                            containerColor = NavySurfaceElevated,
                            labelColor = TextWhite,
                        ),
                    )
                }
                items(clubCodes) { code ->
                    FilterChip(
                        selected = selectedClubCode == code,
                        onClick = { selectedClubCode = if (selectedClubCode == code) null else code },
                        label = { Text(code) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldAccent,
                            selectedLabelColor = NavyDeep,
                            containerColor = NavySurfaceElevated,
                            labelColor = TextWhite,
                        ),
                    )
                }
            }

            Text(
                text = "${filteredPlayers.size} joueur(s) affiché(s)",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 380.dp),
            ) {
                items(filteredPlayers, key = { it.id }) { player ->
                    val pos = Position.fromName(player.position)
                    Surface(
                        color = NavySurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (editingPlayer?.id == player.id) GoldAccent else BorderSubtle,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingPlayer = player
                                editName = player.name
                                editShortName = player.shortName
                                editPriceMillions = String.format(
                                    Locale.US,
                                    "%.1f",
                                    (player.priceTnd ?: 2_000_000L) / 1_000_000.0,
                                )
                                editError = null
                                feedback = null
                            }
                            .testTag("admin_player_row_${player.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${player.clubCode} • ${pos.name} • ${player.id}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = player.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "—",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = GoldSoft,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Modifier ${player.name}",
                                tint = GoldAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    pendingConfirm?.let { change ->
        val oldPriceText = change.player.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "—"
        val newPriceText = BudgetFormatter.formatCompactTnd(change.newPriceTnd)
        AlertDialog(
            onDismissRequest = { if (!isSaving) pendingConfirm = null },
            containerColor = NavySurfaceElevated,
            titleContentColor = TextWhite,
            textContentColor = TextWhite,
            title = {
                Text(
                    text = "Confirmer la modification ?",
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ID conservé : ${change.player.id}", style = MaterialTheme.typography.bodySmall, color = GoldSoft)
                    Text("Nom : ${change.player.name} → ${change.newName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Maillot : ${change.player.shortName} → ${change.newShortName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Prix : $oldPriceText → $newPriceText", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Club (${change.player.clubCode}), poste (${change.player.position}), points, équipes et budgets restent inchangés.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSaving = true
                        feedback = null
                        scope.launch {
                            val result = onSaveOverride(
                                change.player.id,
                                change.newName,
                                change.newShortName,
                                change.newPriceTnd,
                            )
                            isSaving = false
                            pendingConfirm = null
                            result.onSuccess {
                                feedback = true to "Enregistré dans Firestore : ${change.newName} ($newPriceText)."
                                editingPlayer = null
                            }.onFailure { err ->
                                feedback = false to (err.message ?: "Échec de l'enregistrement Firestore.")
                            }
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldAccent,
                        contentColor = NavyDeep,
                    ),
                    modifier = Modifier.testTag("admin_player_confirm_save"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = NavyDeep,
                        )
                    } else {
                        Text("CONFIRMER", fontWeight = FontWeight.ExtraBold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingConfirm = null },
                    enabled = !isSaving,
                ) {
                    Text("ANNULER", color = TextMuted)
                }
            },
        )
    }
}
