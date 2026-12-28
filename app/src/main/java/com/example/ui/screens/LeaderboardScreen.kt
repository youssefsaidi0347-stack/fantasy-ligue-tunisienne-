package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LeaderboardEntryEntity
import com.example.data.model.LeaderboardTab
import com.example.ui.components.ClubLogoBadge
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.ScreenTitleHeader
import com.example.ui.components.SurfaceCard
import com.example.ui.components.clubCodeByName
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BronzeMedal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SilverMedal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.FantasyUiState

@Composable
fun LeaderboardScreen(
    state: FantasyUiState,
    onSelectTab: (LeaderboardTab) -> Unit,
    onOpenLigue1Standings: () -> Unit = {},
) {
    val sorted = if (state.leaderboardTab == LeaderboardTab.GLOBAL) {
        state.leaderboard.sortedByDescending { it.totalPoints }
    } else {
        state.leaderboard.sortedByDescending { it.weeklyPoints }
    }

    val topThree = sorted.take(3)
    val userIndex = sorted.indexOfFirst { it.isCurrentUser }
    val userEntry = if (userIndex >= 0) sorted[userIndex] else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitleHeader(
                title = "Classement",
                subtitle = if (state.leaderboardTab == LeaderboardTab.GLOBAL) {
                    "Classement général des entraîneurs (démo)"
                } else {
                    "Classement de la semaine (démo)"
                },
            )
        }

        // Global / Weekly segmented chips
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LeaderboardTab.entries.forEach { tab ->
                    val selected = state.leaderboardTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = tab.labelFr,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = NavySurfaceElevated,
                            labelColor = TextMuted,
                            selectedContainerColor = GoldAccent,
                            selectedLabelColor = NavyDeep,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = GoldAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("leaderboard_tab_${tab.name}"),
                    )
                }
            }
        }

        item {
            DemoModeBanner(
                text = "Aucun faux classement inventé • Votre score s'actualisera dès l'ajout des points officiels (À vérifier).",
            )
        }

        item {
            Button(
                onClick = onOpenLigue1Standings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalBlue,
                    contentColor = TextWhite,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("leaderboard_open_ligue1_standings"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Voir le classement officiel Ligue 1 (16 clubs)",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // User snapshot card
        if (userEntry != null) {
            item {
                val points = if (state.leaderboardTab == LeaderboardTab.GLOBAL) userEntry.totalPoints else userEntry.weeklyPoints
                Surface(
                    color = RoyalBlue,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, GoldAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(GoldAccent),
                        ) {
                            Text(
                                text = "#${userIndex + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = NavyDeep,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VOTRE POSITION",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent,
                            )
                            Text(
                                text = userEntry.teamName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "$points pts",
                                style = MaterialTheme.typography.headlineMedium,
                                color = GoldAccent,
                            )
                            Text(
                                text = if (state.leaderboardTab == LeaderboardTab.GLOBAL) "Total" else "Semaine",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                    }
                }
            }
        }

        // Top 3 Podium
        if (topThree.size == 3) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PodiumCard(
                        entry = topThree[1],
                        rank = 2,
                        medalColor = SilverMedal,
                        isGlobal = state.leaderboardTab == LeaderboardTab.GLOBAL,
                        modifier = Modifier.weight(1f),
                    )
                    PodiumCard(
                        entry = topThree[0],
                        rank = 1,
                        medalColor = GoldAccent,
                        isGlobal = state.leaderboardTab == LeaderboardTab.GLOBAL,
                        isChampion = true,
                        modifier = Modifier.weight(1.1f),
                    )
                    PodiumCard(
                        entry = topThree[2],
                        rank = 3,
                        medalColor = BronzeMedal,
                        isGlobal = state.leaderboardTab == LeaderboardTab.GLOBAL,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Full Ranking List
        itemsIndexed(sorted, key = { _, item -> item.id }) { index, entry ->
            val rank = index + 1
            val points = if (state.leaderboardTab == LeaderboardTab.GLOBAL) entry.totalPoints else entry.weeklyPoints
            val delta = entry.previousGlobalRank - entry.globalRank

            SurfaceCard(
                color = if (entry.isCurrentUser) RoyalBlue.copy(alpha = 0.85f) else NavySurfaceElevated,
                borderColor = if (entry.isCurrentUser) GoldAccent else BorderSubtle.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "$rank",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                        color = when (rank) {
                            1 -> GoldAccent
                            2 -> SilverMedal
                            3 -> BronzeMedal
                            else -> TextMuted
                        },
                        modifier = Modifier.width(28.dp),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val favClubCode = clubCodeByName(entry.favoriteClub)
                    if (favClubCode != null) {
                        ClubLogoBadge(
                            clubCode = favClubCode,
                            size = 32.dp,
                            contentDescription = "Logo ${entry.favoriteClub}",
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = entry.teamName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (entry.isCurrentUser) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = GoldAccent,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = "VOUS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                        color = NavyDeep,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${entry.managerName} • ${entry.favoriteClub}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Trend arrow
                    if (state.leaderboardTab == LeaderboardTab.GLOBAL) {
                        val (icon, tint) = when {
                            delta > 0 -> Icons.Rounded.ArrowUpward to SuccessGreen
                            delta < 0 -> Icons.Rounded.ArrowDownward to ErrorRed
                            else -> Icons.Rounded.Remove to TextMuted
                        }
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "$points pts",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (entry.isCurrentUser) GoldAccent else TextWhite,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun PodiumCard(
    entry: LeaderboardEntryEntity,
    rank: Int,
    medalColor: Color,
    isGlobal: Boolean,
    isChampion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pts = if (isGlobal) entry.totalPoints else entry.weeklyPoints
    SurfaceCard(
        borderColor = medalColor.copy(alpha = 0.7f),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = if (isChampion) 14.dp else 10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = "Rang $rank",
                tint = medalColor,
                modifier = Modifier.size(if (isChampion) 28.dp else 22.dp),
            )
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                color = medalColor,
            )
            Text(
                text = entry.teamName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = TextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$pts pts",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = medalColor,
            )
        }
    }
}
