package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AppDrawableImage
import com.example.ui.components.ScreenTitleHeader
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.FantasyUiState
import com.example.ui.viewmodel.PrivateLeagueUi

@Composable
fun FriendsLeaguesScreen(
    state: FantasyUiState,
    onCreateLeague: (String) -> Unit,
    onJoinLeague: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenTitleHeader(
                title = "Ligues privées",
                subtitle = "Créez une ligue, invitez vos amis et comparez vos scores",
            )
        }

        // Banner Card with generated trophy graphic
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                color = NavyDeep,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppDrawableImage(
                        resId = R.drawable.img_league_banner_1798407400610,
                        contentDescription = stringResource(R.string.cd_league_trophy),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        NavyDeep.copy(alpha = 0.94f),
                                        NavyBackground.copy(alpha = 0.65f),
                                        Color.Transparent,
                                    )
                                )
                            ),
                    )
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "DÉFIEZ VOS AMIS",
                            style = MaterialTheme.typography.headlineLarge,
                            color = GoldAccent,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Partagez votre code d'invitation et suivez vos points chaque semaine.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWhite,
                            modifier = Modifier.fillMaxWidth(0.68f),
                        )
                    }
                }
            }
        }

        // Create / Join Buttons
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldAccent,
                        contentColor = NavyDeep,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("create_league_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Créer une ligue", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { showJoinDialog = true },
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("join_league_button"),
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rejoindre", color = GoldAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }

        // League Cards
        items(state.privateLeagues, key = { it.league.id }) { leagueUi ->
            PrivateLeagueCard(
                leagueUi = leagueUi,
                onCopyCode = { code ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Code de ligue", code))
                    onShowMessage("Code $code copié !")
                },
                onShareCode = { name, code ->
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Rejoins ma ligue privée « $name » sur Fantasy Ligue Tunisienne avec le code : $code",
                        )
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Inviter des amis"))
                },
            )
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showCreateDialog) {
        var leagueName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = NavySurface,
            titleContentColor = TextWhite,
            textContentColor = TextMuted,
            title = { Text("Créer une ligue privée") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Un code d'invitation unique sera généré automatiquement pour vos amis.")
                    OutlinedTextField(
                        value = leagueName,
                        onValueChange = { leagueName = it },
                        label = { Text("Nom de la ligue") },
                        placeholder = { Text("Ex. Bureau Tunis, Amis Sousse…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_league_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateLeague(leagueName)
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDeep),
                    modifier = Modifier.testTag("create_league_confirm_button"),
                ) {
                    Text("Créer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Annuler", color = TextMuted)
                }
            },
        )
    }

    if (showJoinDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            containerColor = NavySurface,
            titleContentColor = TextWhite,
            textContentColor = TextMuted,
            title = { Text("Rejoindre une ligue") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Saisissez le code partagé par un ami (ex. TUN2026).")
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase() },
                        label = { Text("Code d'invitation") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_league_code_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onJoinLeague(codeInput)
                        showJoinDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDeep),
                    modifier = Modifier.testTag("join_league_confirm_button"),
                ) {
                    Text("Rejoindre", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) {
                    Text("Annuler", color = TextMuted)
                }
            },
        )
    }
}

@Composable
private fun PrivateLeagueCard(
    leagueUi: PrivateLeagueUi,
    onCopyCode: (String) -> Unit,
    onShareCode: (String, String) -> Unit,
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = leagueUi.league.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${leagueUi.members.size} participant(s) • Admin : ${leagueUi.league.adminName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                Surface(
                    color = RoyalBlue,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                    ) {
                        Text(
                            text = leagueUi.league.inviteCode,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                            color = GoldAccent,
                        )
                        IconButton(onClick = { onCopyCode(leagueUi.league.inviteCode) }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_code),
                                tint = TextWhite,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(onClick = { onShareCode(leagueUi.league.name, leagueUi.league.inviteCode) }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.cd_share_code),
                                tint = GoldAccent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))

            // Standings inside private league
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                leagueUi.members.forEachIndexed { idx, member ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (idx == 0) GoldAccent else TextMuted,
                            modifier = Modifier.width(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (member.isCurrentUser) "${member.teamName} (Vous)" else member.teamName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (member.isCurrentUser) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (member.isCurrentUser) GoldAccent else TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = member.managerName,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${member.totalPoints} pts",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (member.isCurrentUser) GoldAccent else TextWhite,
                            )
                            Text(
                                text = "+${member.weeklyPoints} sem.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}
