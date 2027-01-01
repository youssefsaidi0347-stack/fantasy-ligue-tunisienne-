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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.local.CoachEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.CoachRules
import com.example.data.repository.ActionResult
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCoachesSheet(
    coaches: List<CoachEntity>,
    onSaveCoach: suspend (
        coachId: String,
        name: String,
        clubCode: String,
        priceTnd: Long,
        wins: Int,
        draws: Int,
        losses: Int,
        statusNote: String,
    ) -> ActionResult,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var editingCoach by remember { mutableStateOf<CoachEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var clubCode by remember { mutableStateOf("") }
    var priceMillions by remember { mutableStateOf("") }
    var wins by remember { mutableStateOf("") }
    var draws by remember { mutableStateOf("") }
    var losses by remember { mutableStateOf("") }
    var statusNote by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun startEdit(coach: CoachEntity) {
        editingCoach = coach
        name = coach.name
        clubCode = coach.clubCode
        priceMillions = String.format(Locale.US, "%.1f", coach.priceTnd / 1_000_000.0)
        wins = coach.wins.toString()
        draws = coach.draws.toString()
        losses = coach.losses.toString()
        statusNote = coach.statusNote
        errorMsg = null
    }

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ADMIN ENTRAÎNEURS",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextWhite,
                    )
                    Text(
                        text = "Édition locale uniquement (prix de jeu 1,5–10 M TND)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = TextMuted)
                }
            }

            feedbackMsg?.let { (ok, msg) ->
                Surface(
                    color = (if (ok) SuccessGreen else ErrorRed).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (ok) SuccessGreen else ErrorRed),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (ok) SuccessGreen else ErrorRed,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            val current = editingCoach
            if (current != null) {
                Surface(
                    color = NavySurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Modifier : ${current.clubName} (${current.clubCode})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldSoft,
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nom de l'entraîneur") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_coach_name_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = clubCode,
                                onValueChange = { clubCode = it },
                                label = { Text("Code club") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = priceMillions,
                                onValueChange = { priceMillions = it },
                                label = { Text("Prix (M TND)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_coach_price_input"),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = wins,
                                onValueChange = { wins = it },
                                label = { Text("V") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = draws,
                                onValueChange = { draws = it },
                                label = { Text("N") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = losses,
                                onValueChange = { losses = it },
                                label = { Text("D") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = statusNote,
                            onValueChange = { statusNote = it },
                            label = { Text("Note / source") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        errorMsg?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { editingCoach = null },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Text("Annuler", color = TextMuted)
                            }
                            Button(
                                onClick = {
                                    val parsedMillions = priceMillions.trim().replace(',', '.').toDoubleOrNull()
                                    val parsedTnd = parsedMillions?.let { (it * 1_000_000.0).roundToLong() } ?: -1L
                                    val err = CoachRules.validateCoachOverride(name, parsedTnd)
                                    if (err != null) {
                                        errorMsg = err
                                        return@Button
                                    }
                                    scope.launch {
                                        val res = onSaveCoach(
                                            current.id,
                                            name.trim(),
                                            clubCode.trim(),
                                            parsedTnd,
                                            wins.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                            draws.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                            losses.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                            statusNote.trim(),
                                        )
                                        when (res) {
                                            is ActionResult.Success -> {
                                                feedbackMsg = true to res.messageFr
                                                editingCoach = null
                                            }
                                            is ActionResult.Error -> {
                                                errorMsg = res.messageFr
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldAccent,
                                    contentColor = NavyDeep,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_coach_save_button"),
                            ) {
                                Text("Enregistrer", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(coaches, key = { it.id }) { coach ->
                    Surface(
                        color = NavyDeep.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { startEdit(coach) }
                            .testTag("admin_coach_row_${coach.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = coach.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${coach.clubCode} • ${BudgetFormatter.formatCompactTnd(coach.priceTnd)} • ${coach.wins}V/${coach.draws}N/${coach.losses}D",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Modifier ${coach.name}",
                                tint = GoldAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
