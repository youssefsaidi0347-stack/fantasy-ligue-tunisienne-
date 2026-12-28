package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.live.LiveLeagueApiService
import com.example.data.local.FixtureEntity
import com.example.data.model.LiveSyncState
import com.example.data.model.LiveSyncStatus
import com.example.data.model.MatchweeksTab
import com.example.ui.components.ClubLogoBadge
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.Ligue1StandingsCard
import com.example.ui.components.ScreenTitleHeader
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.FantasyUiState

@Composable
fun MatchweeksScreen(
    state: FantasyUiState,
    onSelectMatchweek: (Int) -> Unit,
    onOpenReminders: () -> Unit,
    liveSyncState: LiveSyncState = LiveSyncState(),
    onSelectTab: (MatchweeksTab) -> Unit = {},
    onRefreshLive: () -> Unit = {},
) {
    val activeMw = state.matchweeks.firstOrNull { it.number == state.selectedMatchweek }
    val fixtures = state.currentMatchweekFixtures
    val liveFixtures = state.liveFixtures
    val chipsListState = rememberLazyListState()

    LaunchedEffect(state.selectedMatchweek, state.matchweeks.size) {
        val targetIdx = state.matchweeks.indexOfFirst { it.number == state.selectedMatchweek }
        if (targetIdx >= 0) {
            chipsListState.animateScrollToItem((targetIdx - 2).coerceAtLeast(0))
        }
    }

    // Actualisation automatique silencieuse à l'ouverture si la source en direct est configurée
    LaunchedEffect(Unit) {
        if (LiveLeagueApiService.isConfigured() && liveSyncState.status != LiveSyncStatus.SYNCING) {
            onRefreshLive()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground)
            .testTag("matchweeks_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitleHeader(
                title = "Journées",
                subtitle = "Ligue 1 tunisienne • ${state.matchweeks.size} journées (16 clubs)",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefreshLive,
                            modifier = Modifier.testTag("matchweeks_refresh_button"),
                        ) {
                            if (liveSyncState.status == LiveSyncStatus.SYNCING) {
                                CircularProgressIndicator(
                                    color = GoldAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Actualiser les matchs en direct",
                                    tint = GoldAccent,
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenReminders,
                            modifier = Modifier.testTag("matchweeks_reminders_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Rappels de journée",
                                tint = GoldAccent,
                            )
                        }
                    }
                },
            )
        }

        // Live sync status bar (honest "Données indisponibles" when unconfigured/offline)
        item {
            LiveStatusBanner(
                liveSyncState = liveSyncState,
                liveCount = liveFixtures.size,
                onRefresh = onRefreshLive,
            )
        }

        // Top 3 tabs: Calendrier 30J | En direct | Classement L1
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MatchweeksTab.entries.forEach { tab ->
                    val selected = state.matchweeksTab == tab
                    val label = if (tab == MatchweeksTab.LIVE && liveFixtures.isNotEmpty()) {
                        "${tab.labelFr} (${liveFixtures.size})"
                    } else {
                        tab.labelFr
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = NavySurfaceElevated,
                            labelColor = TextMuted,
                            selectedContainerColor = if (tab == MatchweeksTab.LIVE) ErrorRed else GoldAccent,
                            selectedLabelColor = if (tab == MatchweeksTab.LIVE) TextWhite else NavyDeep,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderSubtle,
                            selectedBorderColor = if (tab == MatchweeksTab.LIVE) ErrorRed else GoldAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("matchweeks_tab_${tab.name}"),
                    )
                }
            }
        }

        when (state.matchweeksTab) {
            MatchweeksTab.CALENDAR -> {
                // Phase Aller / Phase Retour quick-switch chips
                item {
                    val isFirstLeg = state.selectedMatchweek <= 15
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PhaseToggleButton(
                            label = "Phase Aller (J1–J15)",
                            selected = isFirstLeg,
                            onClick = { if (!isFirstLeg) onSelectMatchweek(12) },
                            testTag = "phase_aller_button",
                            modifier = Modifier.weight(1f),
                        )
                        PhaseToggleButton(
                            label = "Phase Retour (J16–J30)",
                            selected = !isFirstLeg,
                            onClick = { if (isFirstLeg) onSelectMatchweek(16) },
                            testTag = "phase_retour_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Scrollable J1..J30 matchweek selector strip with status dots
                item {
                    LazyRow(
                        state = chipsListState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.matchweeks, key = { it.number }) { mw ->
                            val selected = mw.number == state.selectedMatchweek
                            val dotColor = when (mw.status) {
                                "EN_COURS" -> ErrorRed
                                "TERMINEE" -> SuccessGreen
                                else -> GoldAccent
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectMatchweek(mw.number) },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) NavyDeep else dotColor),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "J${mw.number}",
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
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
                                    .height(48.dp)
                                    .testTag("matchweek_chip_${mw.number}"),
                            )
                        }
                    }
                }

                // Active matchweek status header + Prev/Next navigation
                if (activeMw != null) {
                    item {
                        val finishedCount = fixtures.count { it.statusLabel == "Terminé" && it.homeScore != null }
                        val liveCount = fixtures.count { it.statusLabel.startsWith("LIVE") || it.statusLabel.startsWith("En direct") }
                        Surface(
                            color = RoyalBlue,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenReminders),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeMw.label.uppercase(),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = TextWhite,
                                        )
                                        Text(
                                            text = "${activeMw.dateRange} • $finishedCount/${fixtures.size} terminé(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                        )
                                    }
                                    StatusPill(
                                        label = when {
                                            liveCount > 0 -> "LIVE ($liveCount)"
                                            activeMw.status == "TERMINEE" -> "Terminée"
                                            else -> "À venir"
                                        },
                                        color = when {
                                            liveCount > 0 -> ErrorRed
                                            activeMw.status == "TERMINEE" -> SuccessGreen
                                            else -> GoldAccent
                                        },
                                        isPulsing = liveCount > 0,
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Surface(
                                        color = NavyDeep.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = state.selectedMatchweek > 1) {
                                                onSelectMatchweek(state.selectedMatchweek - 1)
                                            }
                                            .testTag("matchweek_prev_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Journée précédente",
                                                tint = if (state.selectedMatchweek > 1) GoldAccent else TextMuted,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Préc.",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (state.selectedMatchweek > 1) TextWhite else TextMuted,
                                            )
                                        }
                                    }

                                    Text(
                                        text = "${state.selectedMatchweek} / ${state.matchweeks.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = GoldAccent,
                                    )

                                    Surface(
                                        color = NavyDeep.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = state.selectedMatchweek < state.matchweeks.size) {
                                                onSelectMatchweek(state.selectedMatchweek + 1)
                                            }
                                            .testTag("matchweek_next_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        ) {
                                            Text(
                                                text = "Suiv.",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (state.selectedMatchweek < state.matchweeks.size) TextWhite else TextMuted,
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = "Journée suivante",
                                                tint = if (state.selectedMatchweek < state.matchweeks.size) GoldAccent else TextMuted,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    DemoModeBanner(
                        text = "J1–J12 vérifiés (96/96) • J13–J15 affiches confirmées • J16–J30 phase retour. Aucun score ou horaire fictif.",
                    )
                }

                // Fixtures list (8 matches per matchweek)
                items(fixtures, key = { it.id }) { fixture ->
                    FixtureCard(fixture = fixture)
                }
            }

            MatchweeksTab.LIVE -> {
                if (liveFixtures.isNotEmpty()) {
                    items(liveFixtures, key = { it.id }) { fixture ->
                        FixtureCard(fixture = fixture)
                    }
                } else {
                    item {
                        SurfaceCard(
                            color = NavySurface,
                            borderColor = if (liveSyncState.isUnavailable) WarningAmber.copy(alpha = 0.55f) else BorderSubtle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_empty_card"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                            ) {
                                Icon(
                                    imageVector = if (liveSyncState.isUnavailable) {
                                        Icons.Rounded.CloudOff
                                    } else {
                                        Icons.Rounded.SportsSoccer
                                    },
                                    contentDescription = null,
                                    tint = if (liveSyncState.isUnavailable) WarningAmber else GoldAccent,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = if (liveSyncState.isUnavailable) {
                                        "Données indisponibles"
                                    } else {
                                        "Aucun match en direct actuellement"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextWhite,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = if (liveSyncState.isUnavailable) {
                                        "Aucun direct simulé. Configurez API_FOOTBALL_KEY (Secrets AI Studio) ou vérifiez votre connexion réseau."
                                    } else {
                                        "Dès qu'un match démarre, le score et les alertes de but s'actualisent automatiquement toutes les 60 secondes."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                // Fantasy Scoring Rules Card
                item {
                    FantasyScoringRulesCard()
                }
            }

            MatchweeksTab.STANDINGS -> {
                item {
                    val finishedMatches = state.fixtures.count { it.statusLabel == "Terminé" && it.homeScore != null && it.awayScore != null }
                    DemoModeBanner(
                        text = "Classement général calculé automatiquement à partir de $finishedMatches match(s) terminé(s) et vérifié(s).",
                    )
                }
                item {
                    Ligue1StandingsCard(standings = state.ligue1Standings)
                }
                item {
                    FantasyScoringRulesCard()
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun LiveStatusBanner(
    liveSyncState: LiveSyncState,
    liveCount: Int,
    onRefresh: () -> Unit,
) {
    val accentColor = when {
        liveCount > 0 || liveSyncState.status == LiveSyncStatus.LIVE -> ErrorRed
        liveSyncState.status == LiveSyncStatus.UP_TO_DATE -> SuccessGreen
        liveSyncState.isUnavailable -> WarningAmber
        else -> GoldAccent
    }
    val isLive = liveCount > 0 || liveSyncState.status == LiveSyncStatus.LIVE
    val pulseAlpha = if (isLive) rememberLivePulseAlpha() else 1f
    val headline = when {
        liveCount > 0 -> "LIVE • $liveCount match(s) en cours"
        liveSyncState.status == LiveSyncStatus.SYNCING -> "Synchronisation en cours…"
        liveSyncState.isUnavailable -> "LIVE : Données indisponibles"
        else -> "Direct connecté • Auto 60 s"
    }

    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onRefresh)
            .testTag("matchweeks_live_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(accentColor),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextWhite,
                )
                Text(
                    text = liveSyncState.messageFr,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun rememberLivePulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "live_pulse_alpha",
    )
    return alpha
}

@Composable
private fun PhaseToggleButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) RoyalBlue else NavyDeep,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) GoldAccent else BorderSubtle.copy(alpha = 0.6f)),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) GoldAccent else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    color: Color,
    isPulsing: Boolean = false,
) {
    val dotAlpha = if (isPulsing) rememberLivePulseAlpha() else 1f
    Surface(
        color = color.copy(alpha = 0.18f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            if (isPulsing) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color,
            )
        }
    }
}

internal data class VerifiedGoalItem(
    val teamCode: String,
    val scorerName: String,
    val minuteLabel: String?,
    val assistName: String? = null,
)

/**
 * Extrait les buteurs et passeurs décisifs vérifiés (nom + minute + passe) uniquement s'ils sont
 * réellement présents dans le résumé du match (API-Football ou sources vérifiées J1–J12).
 * Ne crée jamais de buteur ni de passeur.
 */
internal fun parseVerifiedGoalItems(summary: String): List<VerifiedGoalItem> {
    if (summary.isBlank() || summary.startsWith("Statistiques fantasy") || summary.startsWith("Phase retour")) {
        return emptyList()
    }
    val segments = summary.split("•").map { it.trim() }.filter { it.contains(":") && !it.startsWith("Mi-temps") }
    if (segments.isEmpty()) return emptyList()

    val result = mutableListOf<VerifiedGoalItem>()
    val assistRegex = Regex("\\(\\s*passe\\s*:\\s*([^)]+)\\)", RegexOption.IGNORE_CASE)
    val scorerRegex = Regex("^(.+?)\\s+(\\d{1,3}(?:\\+\\d{1,2})?'(?:\\s*(?:sp|csc))?)$", RegexOption.IGNORE_CASE)

    for (seg in segments) {
        val parts = seg.split(":", limit = 2)
        if (parts.size != 2) continue
        val teamCode = parts[0].trim()
        val listPart = parts[1].trim()
        if (listPart.contains("À confirmer", ignoreCase = true) || listPart.contains("À vérifier", ignoreCase = true)) {
            continue
        }
        val entries = listPart.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        for (entry in entries) {
            val assistMatch = assistRegex.find(entry)
            val assistName = assistMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
            val cleanEntry = if (assistMatch != null) {
                entry.removeRange(assistMatch.range).replace(Regex("\\s+"), " ").trim()
            } else {
                entry
            }
            val match = scorerRegex.find(cleanEntry)
            if (match != null) {
                result += VerifiedGoalItem(
                    teamCode = teamCode,
                    scorerName = match.groupValues[1].trim(),
                    minuteLabel = match.groupValues[2].trim(),
                    assistName = assistName,
                )
            } else {
                result += VerifiedGoalItem(
                    teamCode = teamCode,
                    scorerName = cleanEntry,
                    minuteLabel = null,
                    assistName = assistName,
                )
            }
        }
    }
    return result
}

@Composable
private fun FixtureCard(fixture: FixtureEntity) {
    val isLive = fixture.statusLabel.startsWith("LIVE") || fixture.statusLabel.startsWith("En direct")
    val isFinished = fixture.statusLabel == "Terminé" && fixture.homeScore != null && fixture.awayScore != null
    val hasScore = (isFinished || isLive) && fixture.homeScore != null && fixture.awayScore != null
    val statusColor = when {
        isLive -> ErrorRed
        isFinished -> SuccessGreen
        else -> GoldAccent
    }
    val goalItems = parseVerifiedGoalItems(fixture.performancesSummary)

    SurfaceCard(
        borderColor = if (isLive) ErrorRed.copy(alpha = 0.75f) else BorderSubtle.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fixture_card_${fixture.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Stadium, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "J${fixture.matchweekNumber} • ${fixture.stadiumName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = fixture.statusLabel,
                    color = statusColor,
                    isPulsing = isLive,
                )
            }

            // Scoreline row with official club logos
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Home team
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    ClubLogoBadge(
                        clubCode = fixture.homeCode,
                        primaryColorHex = fixture.homeColorHex,
                        size = 46.dp,
                        contentDescription = "Logo ${fixture.homeClub}",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = fixture.homeClub,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextWhite,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Domicile",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }

                // Center score / kickoff date-time
                Surface(
                    color = NavyDeep,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (isLive) ErrorRed.copy(alpha = 0.7f) else BorderSubtle),
                    modifier = Modifier.padding(horizontal = 6.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        val scoreText = if (hasScore) {
                            "${fixture.homeScore}  -  ${fixture.awayScore}"
                        } else {
                            "VS"
                        }
                        Text(
                            text = scoreText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = when {
                                isLive -> ErrorRed
                                isFinished -> GoldAccent
                                else -> TextWhite
                            },
                        )
                        if (isFinished) {
                            Text(
                                text = "Score final",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                                color = SuccessGreen,
                            )
                        } else if (isLive) {
                            Text(
                                text = "En cours",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                                color = ErrorRed,
                            )
                        }
                        Text(
                            text = fixture.kickoffLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Away team
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    ClubLogoBadge(
                        clubCode = fixture.awayCode,
                        primaryColorHex = fixture.awayColorHex,
                        size = 46.dp,
                        contentDescription = "Logo ${fixture.awayClub}",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = fixture.awayClub,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextWhite,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Extérieur",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }

            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isLive) "BUTEURS EN DIRECT" else if (isFinished) "BUTEURS & DÉTAILS" else "STATUT & STATS FANTASY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isLive) ErrorRed else GoldAccent,
                )
                if (goalItems.isNotEmpty()) {
                    goalItems.forEach { goal ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsSoccer,
                                    contentDescription = "But",
                                    tint = if (isLive) ErrorRed else GoldAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                if (!goal.minuteLabel.isNullOrBlank()) {
                                    Surface(
                                        color = (if (isLive) ErrorRed else GoldAccent).copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = goal.minuteLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                            ),
                                            color = if (isLive) ErrorRed else GoldAccent,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = goal.scorerName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = "(${goal.teamCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                            if (!goal.assistName.isNullOrBlank()) {
                                Text(
                                    text = "↳ Passe décisive : ${goal.assistName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 20.dp),
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = fixture.performancesSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun FantasyScoringRulesCard() {
    SurfaceCard(
        color = NavySurfaceElevated,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "BARÈME POINTS FANTASY (ÉVÉNEMENTS VÉRIFIÉS)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = GoldAccent,
            )
            Text(
                text = "But : +6 pts (tous postes)   |   Passe décisive : +4 pts",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = TextWhite,
            )
            Text(
                text = "Clean sheet : GK/DEF +4 • MIL +1   |   Jaune : -1 • Rouge : -3 • Capitaine : x2",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = TextMuted,
            )
        }
    }
}
