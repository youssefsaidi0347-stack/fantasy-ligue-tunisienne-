package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AudioSettings
import com.example.audio.MusicPlaybackState
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    audioSettings: AudioSettings,
    audioSourceLabel: String?,
    playbackState: MusicPlaybackState = MusicPlaybackState.MISSING_FILE,
    onActivateMusic: () -> Unit = {},
    onToggleMusic: (Boolean) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onImportMp3: (Uri) -> Unit,
    onOpenReminders: () -> Unit,
    userDisplayName: String? = null,
    userEmail: String? = null,
    cloudSyncStatus: String? = null,
    isAdmin: Boolean = false,
    onOpenVersionAdmin: () -> Unit = {},
    onOpenPlayersAdmin: () -> Unit = {},
    onOpenCoachesAdmin: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val audioAvailable = audioSourceLabel != null
    val needsManualTap = audioAvailable &&
        (playbackState == MusicPlaybackState.READY_NEEDS_TAP ||
            playbackState == MusicPlaybackState.ERROR ||
            (audioSettings.musicEnabled && playbackState == MusicPlaybackState.PAUSED))

    val mp3PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportMp3(uri)
        }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PARAMÈTRES",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite,
                    )
                    Text(
                        text = "Musique d'ambiance et rappels de journée",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }

            // Track availability status card
            Surface(
                color = if (audioAvailable) SuccessGreen.copy(alpha = 0.12f) else GoldAccent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (audioAvailable) SuccessGreen.copy(alpha = 0.5f) else GoldAccent.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Icon(
                        imageVector = if (audioAvailable) Icons.Rounded.MusicNote else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (audioAvailable) SuccessGreen else WarningAmber,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = audioSourceLabel ?: "Fichier MP3 manquant",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (audioAvailable) SuccessGreen else GoldSoft,
                        )
                        Text(
                            text = when {
                                !audioAvailable -> "Importez le fichier MP3 licencié « Football Soccer Stadium – Tunetank » (aucun son simulé ni musique de remplacement)."
                                playbackState == MusicPlaybackState.PLAYING -> "En lecture continue pendant la navigation entre les pages."
                                playbackState == MusicPlaybackState.PREPARING -> "Chargement de la piste audio…"
                                playbackState == MusicPlaybackState.DISABLED -> "Musique désactivée dans vos préférences."
                                playbackState == MusicPlaybackState.ERROR -> "Erreur de lecture du fichier MP3. Vérifiez ou réimportez le fichier."
                                playbackState == MusicPlaybackState.READY_NEEDS_TAP -> "Lecture automatique bloquée par le système. Appuyez sur « Activer la musique »."
                                else -> "Transition douce active à l'ouverture et à l'arrêt."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }
            }

            if (needsManualTap) {
                Button(
                    onClick = onActivateMusic,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldAccent,
                        contentColor = NavyDeep,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_activate_music_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Activer la musique",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Import MP3 button (SAF — zero broad storage permission)
            Button(
                onClick = {
                    mp3PickerLauncher.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*"))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (audioAvailable) RoyalBlue else GoldAccent,
                    contentColor = if (audioAvailable) TextWhite else NavyDeep,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_import_mp3_button"),
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (audioAvailable) "Remplacer le fichier MP3" else "Importer le fichier MP3",
                    fontWeight = FontWeight.Bold,
                )
            }

            // Music On / Off Switch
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
                        imageVector = if (audioSettings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = null,
                        tint = if (audioSettings.musicEnabled) GoldAccent else TextMuted,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (audioSettings.musicEnabled) "Musique activée" else "Musique désactivée",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextWhite,
                        )
                        Text(
                            text = "Active pendant la navigation entre les pages",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    Switch(
                        checked = audioSettings.musicEnabled,
                        onCheckedChange = onToggleMusic,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NavyDeep,
                            checkedTrackColor = GoldAccent,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = NavyDeep,
                        ),
                        modifier = Modifier.testTag("settings_music_switch"),
                    )
                }
            }

            // Volume Slider 0..100%
            Surface(
                color = NavySurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Volume de la musique",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite,
                            )
                        }
                        Text(
                            text = "${audioSettings.volumePercent} %",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = GoldAccent,
                        )
                    }
                    Slider(
                        value = audioSettings.volumePercent.toFloat(),
                        onValueChange = { onVolumeChange(it.toInt().coerceIn(0, 100)) },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = GoldAccent,
                            activeTrackColor = GoldAccent,
                            inactiveTrackColor = NavyDeep,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_volume_slider"),
                    )
                }
            }

            // Shortcut to Local Push Notification Reminders
            Surface(
                color = RoyalBlue.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onDismiss()
                        onOpenReminders()
                    }
                    .testTag("settings_open_reminders"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rappels des journées",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextWhite,
                        )
                        Text(
                            text = "Notifications push locales (transferts & capitaine)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                }
            }

            // Google Account & Cloud Sync card
            if (userEmail != null || userDisplayName != null) {
                Surface(
                    color = NavySurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userDisplayName ?: "Compte Google",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextWhite,
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Synchronisation cloud active",
                                tint = SuccessGreen,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        if (!cloudSyncStatus.isNullOrBlank()) {
                            Text(
                                text = cloudSyncStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                            )
                        }

                        if (isAdmin) {
                            Surface(
                                color = RoyalBlue.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onOpenVersionAdmin()
                                    }
                                    .testTag("settings_open_admin_version"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Gestion des versions (Admin)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = GoldSoft,
                                        )
                                        Text(
                                            text = "Configurer la mise à jour obligatoire et les URLs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Surface(
                                color = RoyalBlue.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onOpenPlayersAdmin()
                                    }
                                    .testTag("settings_open_admin_players"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Gestion des joueurs (Admin)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = GoldSoft,
                                        )
                                        Text(
                                            text = "Modifier nom & prix (Firestore sécurisé)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Surface(
                                color = RoyalBlue.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onOpenCoachesAdmin()
                                    }
                                    .testTag("settings_open_admin_coaches"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Admin Entraîneurs (local)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = GoldSoft,
                                        )
                                        Text(
                                            text = "Modifier nom, club, prix de jeu et bilan V/N/D",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSignOut()
                            },
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = GoldSoft,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Se déconnecter",
                                color = GoldSoft,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
