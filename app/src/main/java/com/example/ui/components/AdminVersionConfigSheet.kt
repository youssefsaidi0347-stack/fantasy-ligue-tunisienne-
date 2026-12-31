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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.update.AppVersionConfig
import com.example.update.AppVersionManager
import com.example.update.DEFAULT_MANDATORY_UPDATE_MESSAGE
import com.example.update.OFFICIAL_ANDROID_UPDATE_URL
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminVersionConfigSheet(
    currentConfig: AppVersionConfig?,
    onSaved: (AppVersionConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var latestVersion by remember(currentConfig) {
        mutableStateOf(currentConfig?.latestVersion ?: BuildConfig.VERSION_NAME)
    }
    var minVersion by remember(currentConfig) {
        mutableStateOf(currentConfig?.minSupportedVersion ?: BuildConfig.VERSION_NAME)
    }
    var latestCode by remember(currentConfig) {
        mutableStateOf((currentConfig?.latestVersionCode ?: BuildConfig.VERSION_CODE).toString())
    }
    var minCode by remember(currentConfig) {
        mutableStateOf((currentConfig?.minSupportedVersionCode ?: BuildConfig.VERSION_CODE).toString())
    }
    var androidUrl by remember(currentConfig) {
        mutableStateOf(
            currentConfig?.androidUpdateUrl?.takeIf { it.isNotBlank() } ?: OFFICIAL_ANDROID_UPDATE_URL
        )
    }
    var webUrl by remember(currentConfig) {
        mutableStateOf(currentConfig?.webUpdateUrl.orEmpty())
    }
    var forceUpdate by remember(currentConfig) {
        mutableStateOf(currentConfig?.forceUpdate ?: false)
    }
    var message by remember(currentConfig) {
        mutableStateOf(currentConfig?.message ?: DEFAULT_MANDATORY_UPDATE_MESSAGE)
    }

    var isSaving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "VERSIONS & MISES À JOUR",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextWhite,
                    )
                    Text(
                        text = "Configuration distante sécurisée (Admin uniquement)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }

            Surface(
                color = if (currentConfig == null) {
                    com.example.ui.theme.WarningAmber.copy(alpha = 0.14f)
                } else {
                    SuccessGreen.copy(alpha = 0.12f)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (currentConfig == null) {
                        com.example.ui.theme.WarningAmber.copy(alpha = 0.55f)
                    } else {
                        SuccessGreen.copy(alpha = 0.45f)
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (currentConfig == null) {
                        "Statut Firestore : document /app_config/version absent. Tant qu'il n'est pas publié avec une version minimale supérieure à la version installée (v${BuildConfig.VERSION_NAME}, code ${BuildConfig.VERSION_CODE}), l'écran de mise à jour obligatoire ne s'affiche pas."
                    } else {
                        "Statut Firestore : /app_config/version actif — min. v${currentConfig.minSupportedVersion} (code ${currentConfig.minSupportedVersionCode}), dernière v${currentConfig.latestVersion} (code ${currentConfig.latestVersionCode}), forcer : ${if (currentConfig.forceUpdate) "OUI" else "NON"}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (currentConfig == null) com.example.ui.theme.GoldSoft else SuccessGreen,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = latestVersion,
                    onValueChange = { latestVersion = it },
                    label = { Text("Dernière version") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = latestCode,
                    onValueChange = { latestCode = it.filter(Char::isDigit) },
                    label = { Text("Code max") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = minVersion,
                    onValueChange = { minVersion = it },
                    label = { Text("Min. supportée") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = minCode,
                    onValueChange = { minCode = it.filter(Char::isDigit) },
                    label = { Text("Code min") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = androidUrl,
                onValueChange = { androidUrl = it },
                label = { Text("URL officielle Android (GitHub Releases)") },
                placeholder = { Text(OFFICIAL_ANDROID_UPDATE_URL) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = webUrl,
                onValueChange = { webUrl = it },
                label = { Text("URL officielle Web PWA (GitHub Pages)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                color = NavySurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Forcer la mise à jour",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextWhite,
                        )
                        Text(
                            text = "Bloque tout appareil inférieur à la dernière version",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    Switch(
                        checked = forceUpdate,
                        onCheckedChange = { forceUpdate = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NavyDeep,
                            checkedTrackColor = GoldAccent,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = NavyDeep,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Message affiché aux utilisateurs") },
                minLines = 3,
                maxLines = 6,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            feedback?.let { (isSuccess, text) ->
                Surface(
                    color = (if (isSuccess) SuccessGreen else ErrorRed).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, (if (isSuccess) SuccessGreen else ErrorRed).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSuccess) SuccessGreen else ErrorRed,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = {
                    val newConfig = AppVersionConfig(
                        latestVersion = latestVersion.trim(),
                        minSupportedVersion = minVersion.trim(),
                        latestVersionCode = latestCode.toIntOrNull() ?: 1,
                        minSupportedVersionCode = minCode.toIntOrNull() ?: 1,
                        androidUpdateUrl = androidUrl.trim(),
                        webUpdateUrl = webUrl.trim(),
                        forceUpdate = forceUpdate,
                        message = message.trim().ifEmpty { DEFAULT_MANDATORY_UPDATE_MESSAGE },
                    )
                    isSaving = true
                    feedback = null
                    scope.launch {
                        val res = AppVersionManager.saveVersionConfigAsAdmin(context, newConfig)
                        isSaving = false
                        res.onSuccess {
                            feedback = true to "Configuration publiée dans Firestore."
                            onSaved(newConfig)
                        }.onFailure { err ->
                            feedback = false to (err.localizedMessage ?: "Échec de la sauvegarde (droits admin requis).")
                        }
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldAccent,
                    contentColor = NavyDeep,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_save_version_config_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = NavyDeep,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Publication…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Publier la configuration", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
