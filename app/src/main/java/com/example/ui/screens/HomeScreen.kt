package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BudgetFormatter
import com.example.ui.components.AppDrawableImage
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.FantasyUiState

@Composable
fun HomeScreen(
    state: FantasyUiState,
    onNavigateMyTeam: () -> Unit,
    onNavigatePlayers: () -> Unit,
    onNavigateLeaderboard: () -> Unit,
    onNavigateMatchweeks: () -> Unit,
    onNavigateTransfers: () -> Unit,
    onNavigateFriends: () -> Unit,
    onNavigateNews: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground)
            .testTag("home_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top App Brand Bar
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyDeep,
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.65f)),
                    modifier = Modifier.size(48.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_ligue1_main_logo),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.brand_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldAccent,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(RoyalBlue),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Paramètres",
                            tint = GoldAccent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onOpenReminders,
                    modifier = Modifier.testTag("home_reminders_button"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(RoyalBlue),
                    ) {
                        Icon(
                            imageVector = if (state.reminderSettings.enabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = "Configurer les rappels",
                            tint = if (state.reminderSettings.enabled) GoldAccent else TextMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Unified Illuminated Night Stadium Hero (Premium 2D Broadcast)
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF050C19),
                border = BorderStroke(1.5.dp, GoldAccent.copy(alpha = 0.72f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_logo_showcase_card"),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Full-bleed night stadium backdrop (matched height to inner content)
                    AppDrawableImage(
                        resId = R.drawable.img_hero_stadium_1798407399483,
                        contentDescription = stringResource(R.string.cd_hero_stadium),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    // Deep obsidian broadcast scrim
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x99050C19),
                                        Color(0xBF050C19),
                                        Color(0xEB050C19),
                                    )
                                )
                            ),
                    )
                    // Dual 2D stadium floodlight glows (zero 3D)
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x40A8D2FF),
                                        Color.Transparent,
                                    ),
                                    center = androidx.compose.ui.geometry.Offset(80f, 30f),
                                    radius = 520f,
                                )
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        GoldSoft.copy(alpha = 0.28f),
                                        Color.Transparent,
                                    ),
                                    center = androidx.compose.ui.geometry.Offset(960f, 40f),
                                    radius = 540f,
                                )
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x28E02835),
                                        Color.Transparent,
                                    ),
                                    center = androidx.compose.ui.geometry.Offset(980f, 520f),
                                    radius = 520f,
                                )
                            ),
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                    ) {
                        // Top season & matchweek pill row
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                color = Color(0xCC091529),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.62f)),
                            ) {
                                Text(
                                    text = "SAISON 2026–2027 • OFFICIEL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp,
                                    ),
                                    color = GoldSoft,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                color = GoldAccent.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.72f)),
                            ) {
                                Text(
                                    text = "J${state.selectedMatchweek} • ${state.formation.displayName}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    color = GoldSoft,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        // Centered official crest with subtle radial halo
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            GoldAccent.copy(alpha = 0.26f),
                                            Color.Transparent,
                                        ),
                                        radius = 240f,
                                    )
                                )
                                .padding(vertical = 2.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_ligue1_main_logo),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(width = 128.dp, height = 160.dp)
                                    .testTag("home_main_logo"),
                            )
                        }

                        // Signature gold divider rule
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            GoldAccent,
                                            Color.Transparent,
                                        )
                                    )
                                ),
                        )

                        // Team name
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = state.userTeam?.teamName ?: "Mon Équipe",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = TextWhite,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.brand_subtitle),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    letterSpacing = 0.6.sp,
                                ),
                                color = GoldAccent,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // 3-column broadcast KPI tiles
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                color = Color(0xCC0B1A33),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = if (state.hasVerifiedPoints) "${state.totalPoints}" else "À vérif.",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = GoldAccent,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "Points totaux",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                color = Color(0xCC0B1A33),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.85f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = if (state.userGlobalRank > 0) "#${state.userGlobalRank}" else "-",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = TextWhite,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "Rang global",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                color = Color(0xCC0B1A33),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = BudgetFormatter.formatCompactTnd(state.budgetRemainingTnd),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = SuccessGreen,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "Restant",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Demo / verification disclaimer banner
        item {
            DemoModeBanner(
                text = "16 clubs officiels • ${state.allPlayers.size} joueurs enregistrés (prix officiels fixes). Stats, scores et effectifs manquants : « À vérifier ».",
            )
        }

        // 4 Main Requested Buttons: Mon équipe, Joueurs, Classement, Journées
        item {
            Text(
                text = "ACCÈS RAPIDE",
                style = MaterialTheme.typography.labelMedium,
                color = GoldAccent,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PrimaryMenuButton(
                        title = stringResource(R.string.home_nav_my_team),
                        subtitle = "${state.squad.size}/15 • ${state.formation.displayName}",
                        icon = Icons.Rounded.SportsSoccer,
                        accent = GoldAccent,
                        onClick = onNavigateMyTeam,
                        testTag = "home_btn_my_team",
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryMenuButton(
                        title = stringResource(R.string.home_nav_players),
                        subtitle = "${state.allPlayers.size} joueurs • ${state.clubs.size} clubs",
                        icon = Icons.Rounded.Groups,
                        accent = TextWhite,
                        onClick = onNavigatePlayers,
                        testTag = "home_btn_players",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PrimaryMenuButton(
                        title = stringResource(R.string.home_nav_leaderboard),
                        subtitle = "Global & hebdo",
                        icon = Icons.Rounded.Leaderboard,
                        accent = TextWhite,
                        onClick = onNavigateLeaderboard,
                        testTag = "home_btn_leaderboard",
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryMenuButton(
                        title = stringResource(R.string.home_nav_matchweeks),
                        subtitle = "Calendrier & résultats",
                        icon = Icons.Rounded.CalendarMonth,
                        accent = TextWhite,
                        onClick = onNavigateMatchweeks,
                        testTag = "home_btn_matchweeks",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Transfers & Private Leagues Cards
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SecondaryActionCard(
                    title = "Transferts",
                    subtitle = "${state.userTeam?.freeTransfersRemaining ?: 0} gratuits • ${BudgetFormatter.formatCompactTnd(state.budgetRemainingTnd)}",
                    icon = Icons.Rounded.SyncAlt,
                    onClick = onNavigateTransfers,
                    testTag = "home_btn_transfers",
                    modifier = Modifier.weight(1f),
                )
                SecondaryActionCard(
                    title = "Ligues privées",
                    subtitle = "${state.privateLeagues.size} ligue(s) active(s)",
                    icon = Icons.Rounded.EmojiEvents,
                    onClick = onNavigateFriends,
                    testTag = "home_btn_friends",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Exclusive Ligue 1 News Card ("ACTUALITÉS")
        item {
            SurfaceCard(
                color = RoyalBlue,
                borderColor = GoldAccent.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onNavigateNews)
                    .testTag("home_btn_news"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GoldAccent.copy(alpha = 0.2f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = stringResource(R.string.home_nav_news),
                            tint = GoldAccent,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTUALITÉS LIGUE 1",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextWhite,
                        )
                        Text(
                            text = "Transferts, blessures, clubs & Breaking News vérifiés",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Notification Reminder Status Card
        item {
            SurfaceCard(
                color = NavySurface,
                borderColor = if (state.reminderSettings.enabled) GoldAccent.copy(alpha = 0.45f) else BorderSubtle,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenReminders)
                    .testTag("home_reminder_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GoldAccent.copy(alpha = 0.16f)),
                    ) {
                        Icon(
                            imageVector = if (state.reminderSettings.enabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = null,
                            tint = GoldAccent,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.reminderSettings.enabled) {
                                "Rappels push locaux actifs"
                            } else {
                                "Rappels push locaux désactivés"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = TextWhite,
                        )
                        Text(
                            text = if (state.reminderSettings.enabled) {
                                "Transferts & capitaine • ${state.reminderSettings.leadHours}h avant la journée"
                            } else {
                                "Appuyez pour activer les alertes avant chaque journée"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Quick Captain Highlight
        item {
            val captain = state.squad.firstOrNull { it.isCaptain }
            if (captain != null) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CAPITAINE ACTUEL (POINTS x2)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = captain.player.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                            )
                            Text(
                                text = captain.effectiveTotalPoints?.let {
                                    "${captain.player.club} • $it pts (doublés)"
                                } ?: "${captain.player.club} • Points : À vérifier",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        Button(
                            onClick = onNavigateMyTeam,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalBlue,
                                contentColor = TextWhite,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Gérer", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun PrimaryMenuButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NavySurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (accent == GoldAccent) 1.2.dp else 1.dp,
            color = if (accent == GoldAccent) GoldAccent.copy(alpha = 0.72f) else BorderSubtle.copy(alpha = 0.85f),
        ),
        shadowElevation = 4.dp,
        modifier = modifier
            .height(96.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (accent == GoldAccent) GoldAccent.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.05f),
                            Color.Transparent,
                        )
                    )
                )
                .padding(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(25.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = if (accent == GoldAccent) GoldAccent.copy(alpha = 0.8f) else TextMuted.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SecondaryActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(
        color = NavySurfaceElevated,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = GoldAccent,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
