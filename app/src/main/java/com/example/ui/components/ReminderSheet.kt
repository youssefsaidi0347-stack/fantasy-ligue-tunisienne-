package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.notifications.ReminderSettings
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsSheet(
    settings: ReminderSettings,
    hasPermission: Boolean,
    upcomingMatchweekLabel: String,
    onPermissionResult: () -> Unit,
    onUpdateSettings: ((ReminderSettings) -> ReminderSettings) -> Unit,
    onSendTest: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onPermissionResult()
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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (settings.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RAPPELS DE JOURNÉE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite,
                    )
                    Text(
                        text = "Notifications locales avant chaque coup d'envoi",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }

            // Runtime permission prompt card on Android 13+
            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Surface(
                    color = GoldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Autorisation requise pour recevoir vos rappels de transferts et de capitaine.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWhite,
                        )
                        Button(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = NavyDeep,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_notifications_button"),
                        ) {
                            Text("Autoriser les notifications", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Master toggle
            ReminderToggleRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Activer les rappels",
                subtitle = "Alerte locale avant chaque journée du championnat",
                checked = settings.enabled,
                onCheckedChange = { enabled ->
                    onUpdateSettings { it.copy(enabled = enabled) }
                },
                testTag = "toggle_reminders_master",
            )

            // Specific toggles
            ReminderToggleRow(
                icon = Icons.Rounded.SyncAlt,
                title = "Rappel de transferts",
                subtitle = "Vérifier votre budget et vos changements d'effectif",
                checked = settings.remindTransfers,
                enabled = settings.enabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(remindTransfers = checked) }
                },
                testTag = "toggle_reminders_transfers",
            )

            ReminderToggleRow(
                icon = Icons.Rounded.Star,
                title = "Rappel de capitaine (x2)",
                subtitle = "Confirmer le joueur qui doublera ses points",
                checked = settings.remindCaptain,
                enabled = settings.enabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(remindCaptain = checked) }
                },
                testTag = "toggle_reminders_captain",
            )

            // Lead time selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Délai avant le début de la journée",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextWhite,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(2 to "2h avant", 6 to "6h avant", 24 to "24h avant").forEach { (hours, label) ->
                        val selected = settings.leadHours == hours
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateSettings { it.copy(leadHours = hours) } },
                            enabled = settings.enabled,
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurfaceElevated,
                                labelColor = TextMuted,
                                selectedContainerColor = GoldAccent,
                                selectedLabelColor = NavyDeep,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = settings.enabled,
                                selected = selected,
                                borderColor = BorderSubtle,
                                selectedBorderColor = GoldAccent,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lead_chip_$hours"),
                        )
                    }
                }
            }

            // Status summary
            Surface(
                color = NavyDeep.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = if (settings.enabled) {
                            "Prochain rappel programmé pour $upcomingMatchweekLabel (${settings.leadHours}h avant le coup d'envoi — horaire démo)."
                        } else {
                            "Aucun rappel programmé actuellement."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.enabled) SuccessGreen else TextMuted,
                    )
                }
            }

            // Send immediate test notification
            Button(
                onClick = {
                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTest()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalBlue,
                    contentColor = TextWhite,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_test_notification_button"),
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Envoyer une notification test",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ReminderToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Surface(
        color = NavySurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled && checked) GoldAccent else TextMuted,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) TextWhite else TextMuted,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = NavyDeep,
                    checkedTrackColor = GoldAccent,
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = NavyDeep,
                ),
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}
