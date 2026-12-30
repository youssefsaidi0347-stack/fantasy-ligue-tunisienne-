package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.leaderboard.GlobalLeaderboardRules

private val SheetBg = Color(0xFF121216)
private val SheetRed = Color(0xFFE1262C)
private val SheetGold = Color(0xFFF0C24B)
private val SheetText = Color(0xFFF8F8FA)
private val SheetMuted = Color(0xFFA0A0AD)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLeaderboardScoreSheet(
    matchweek: Int,
    defaultUid: String,
    defaultDisplayName: String,
    isSaving: Boolean,
    onSave: (targetUid: String, displayName: String, points: Int, validateMatchweek: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var uidInput by remember { mutableStateOf(defaultUid) }
    var nameInput by remember { mutableStateOf(defaultDisplayName) }
    var pointsInput by remember { mutableStateOf("") }
    var validateMw by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBg,
        contentColor = SheetText,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = "ADMIN — POINTS OFFICIELS J$matchweek",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                color = SheetGold,
            )
            Text(
                text = "Seul l'administrateur vérifié peut valider les points officiels du classement mondial.",
                style = MaterialTheme.typography.bodySmall,
                color = SheetMuted,
            )

            OutlinedTextField(
                value = uidInput,
                onValueChange = {
                    uidInput = it
                    errorMsg = null
                },
                label = { Text("UID Google du joueur") },
                singleLine = true,
                colors = adminFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_lb_uid_input"),
            )

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Nom Google (optionnel si existant)") },
                singleLine = true,
                colors = adminFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_lb_name_input"),
            )

            OutlinedTextField(
                value = pointsInput,
                onValueChange = { value ->
                    if (value.all { it.isDigit() } && value.length <= 4) {
                        pointsInput = value
                        errorMsg = null
                    }
                },
                label = { Text("Points officiels (0 – ${GlobalLeaderboardRules.MAX_POINTS})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = adminFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_lb_points_input"),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Marquer la Journée $matchweek comme validée",
                    style = MaterialTheme.typography.bodySmall,
                    color = SheetText,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = validateMw,
                    onCheckedChange = { validateMw = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SheetBg,
                        checkedTrackColor = SheetGold,
                    ),
                    modifier = Modifier.testTag("admin_lb_validate_switch"),
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SheetRed,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_lb_cancel_button"),
                ) {
                    Text("Annuler", color = SheetMuted)
                }
                Button(
                    onClick = {
                        val cleanUid = uidInput.trim()
                        val pts = pointsInput.toIntOrNull()
                        when {
                            cleanUid.isEmpty() -> errorMsg = "Saisissez un UID utilisateur valide."
                            pts == null || pts !in 0..GlobalLeaderboardRules.MAX_POINTS ->
                                errorMsg = "Points entre 0 et ${GlobalLeaderboardRules.MAX_POINTS}."
                            else -> onSave(cleanUid, nameInput.trim(), pts, validateMw)
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SheetRed,
                        contentColor = SheetText,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("admin_lb_save_button"),
                ) {
                    Text(
                        text = if (isSaving) "Validation..." else "Valider les points",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SheetGold,
    unfocusedBorderColor = Color(0xFF343440),
    focusedLabelColor = SheetGold,
    unfocusedLabelColor = SheetMuted,
    focusedTextColor = SheetText,
    unfocusedTextColor = SheetText,
    cursorColor = SheetGold,
)
