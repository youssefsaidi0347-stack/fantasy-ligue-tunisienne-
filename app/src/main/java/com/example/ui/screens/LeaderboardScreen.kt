package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.LeaderboardTab
import com.example.leaderboard.GlobalLeaderboardEntry
import com.example.leaderboard.GlobalLeaderboardRepository
import com.example.leaderboard.GlobalLeaderboardRules
import com.example.leaderboard.MyRankingResult
import com.example.leaderboard.RankedLeaderboardEntry
import com.example.ui.viewmodel.FantasyUiState
import com.example.update.AppVersionManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.launch

// Midnight-Navy, Brushed Gold & Subtle Tunisian Crimson broadcast palette for CLASSEMENT
private val LbBlack = Color(0xFF0E1E38)
private val LbCardDark = Color(0xFF142746)
private val LbCardElevated = Color(0xFF203B66)
private val LbRed = Color(0xFFE02835)
private val LbRedDeep = Color(0xFF8C141E)
private val LbGold = Color(0xFFF2C94C)
private val LbGoldSoft = Color(0xFFFDE69E)
private val LbSilver = Color(0xFFD5DFEA)
private val LbBronze = Color(0xFFD79460)
private val LbBorder = Color(0xFF2C4A76)
private val LbText = Color(0xFFF5F8FC)
private val LbMuted = Color(0xFFB8CAE4)

@Composable
fun LeaderboardScreen(
    state: FantasyUiState,
    onSelectTab: (LeaderboardTab) -> Unit,
    onOpenLigue1Standings: () -> Unit = {},
    currentUser: FirebaseUser? = null,
    onShowMessage: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { GlobalLeaderboardRepository.create(context.applicationContext) }
    val isAdmin = AppVersionManager.isAdminEmail(currentUser?.email)

    var selectedMatchweek by remember { mutableIntStateOf(GlobalLeaderboardRules.FANTASY_START_MATCHWEEK) }
    var loadedLimit by remember { mutableIntStateOf(GlobalLeaderboardRules.PAGE_SIZE) }
    var entries by remember { mutableStateOf<List<GlobalLeaderboardEntry>>(emptyList()) }
    var lastSnapshot by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var hasMore by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isMwValidated by remember { mutableStateOf(false) }
    var myRanking by remember { mutableStateOf(MyRankingResult(null, null, false)) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var showAdminSheet by remember { mutableStateOf(false) }
    var isSavingAdmin by remember { mutableStateOf(false) }

    // Ensure Google user profile + registration on selected matchweek (points = 0 if new)
    LaunchedEffect(currentUser?.uid, selectedMatchweek, refreshNonce) {
        val user = currentUser ?: return@LaunchedEffect
        repo.syncPublicProfile(user)
        repo.ensureLeaderboardRegistration(user, selectedMatchweek)
        myRanking = repo.fetchMyRanking(selectedMatchweek, user.uid)
    }

    // Real-time Top slice listener (auto-refreshes without sign-out)
    LaunchedEffect(selectedMatchweek, loadedLimit, refreshNonce) {
        isLoading = entries.isEmpty()
        errorMessage = null
        repo.observeTopEntries(selectedMatchweek, loadedLimit).collect { result ->
            result.onSuccess { page ->
                entries = page.entries
                lastSnapshot = page.lastSnapshot
                hasMore = page.hasMore
                isLoading = false
                errorMessage = null
                currentUser?.uid?.let { uid ->
                    myRanking = repo.fetchMyRanking(selectedMatchweek, uid)
                }
            }.onFailure {
                isLoading = false
                errorMessage = "Impossible de charger le classement mondial pour la Journée $selectedMatchweek."
            }
        }
    }

    LaunchedEffect(selectedMatchweek, refreshNonce) {
        repo.observeMatchweekValidated(selectedMatchweek).collect { validated ->
            isMwValidated = validated
        }
    }

    val rankedList = remember(entries) { GlobalLeaderboardRules.rankEntries(entries) }
    val podium = remember(rankedList) { rankedList.take(3) }
    val userInTopList = remember(rankedList, currentUser?.uid) {
        val uid = currentUser?.uid ?: return@remember null
        rankedList.firstOrNull { it.entry.userId == uid }
    }

    fun loadMoreTop500() {
        if (isLoadingMore || !hasMore || entries.size >= GlobalLeaderboardRules.TOP_LIMIT) return
        val nextLimit = (loadedLimit + GlobalLeaderboardRules.PAGE_SIZE)
            .coerceAtMost(GlobalLeaderboardRules.TOP_LIMIT)
        if (nextLimit > loadedLimit) {
            isLoadingMore = true
            scope.launch {
                val res = repo.fetchNextPage(
                    matchweek = selectedMatchweek,
                    after = lastSnapshot,
                    currentCount = entries.size,
                    pageSize = GlobalLeaderboardRules.PAGE_SIZE,
                )
                res.onSuccess { page ->
                    val merged = (entries + page.entries).distinctBy { it.userId }
                    entries = merged
                    lastSnapshot = page.lastSnapshot
                    hasMore = page.hasMore
                    loadedLimit = nextLimit
                }.onFailure {
                    onShowMessage("Erreur lors du chargement des joueurs suivants.")
                }
                isLoadingMore = false
            }
        }
    }

    val displayUserRank = userInTopList?.rank ?: myRanking.rank
    val displayUserEntry = userInTopList?.entry ?: myRanking.entry
    val isOutsideTop500 = (displayUserRank != null && displayUserRank > GlobalLeaderboardRules.TOP_LIMIT) ||
        myRanking.isOutsideTop500

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A090B), LbBlack, LbBlack),
                )
            )
            .testTag("global_leaderboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Surface(
                color = LbCardDark,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, LbRed.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(listOf(LbRed, LbRedDeep))
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Leaderboard,
                            contentDescription = "Classement mondial",
                            tint = LbGold,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "CLASSEMENT ",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = LbText,
                            )
                            Text(
                                text = "MONDIAL",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = LbGold,
                            )
                        }
                        Text(
                            text = "Top 500 officiel • Journée $selectedMatchweek • En direct",
                            style = MaterialTheme.typography.labelSmall,
                            color = LbMuted,
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAdminSheet = true },
                            modifier = Modifier.testTag("leaderboard_admin_score_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Administrer les points officiels",
                                tint = LbGold,
                            )
                        }
                    }
                    IconButton(
                        onClick = { refreshNonce += 1 },
                        modifier = Modifier.testTag("leaderboard_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Actualiser le classement",
                            tint = LbText,
                        )
                    }
                }
            }
        }

        // Matchweek selector 1..30
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "JOURNÉE (1 À 30)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = LbGold,
                    )
                    Surface(
                        color = if (isMwValidated) LbGold.copy(alpha = 0.16f) else LbRed.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isMwValidated) LbGold else LbRed),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            if (isMwValidated) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Points validés",
                                    tint = LbGold,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isMwValidated) "Officiel validé" else "En attente de validation",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isMwValidated) LbGold else Color(0xFFFF8A8E),
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leaderboard_matchweek_selector"),
                ) {
                    items((GlobalLeaderboardRules.MIN_MATCHWEEK..GlobalLeaderboardRules.MAX_MATCHWEEK).toList()) { mw ->
                        val selected = selectedMatchweek == mw
                        Surface(
                            color = if (selected) LbRed else LbCardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) LbGold else LbBorder,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (selectedMatchweek != mw) {
                                        selectedMatchweek = mw
                                        loadedLimit = GlobalLeaderboardRules.PAGE_SIZE
                                        entries = emptyList()
                                        lastSnapshot = null
                                        hasMore = false
                                    }
                                }
                                .testTag("leaderboard_mw_$mw"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Text(
                                    text = "J$mw",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                                    color = if (selected) LbText else LbMuted,
                                )
                            }
                        }
                    }
                }
            }
        }

        // MY RANKING card (always visible even if user is outside Top 500)
        item {
            MyRankingCard(
                matchweek = selectedMatchweek,
                rank = displayUserRank,
                entry = displayUserEntry,
                fallbackName = GlobalLeaderboardRules.resolveGoogleDisplayName(currentUser?.displayName),
                fallbackPhotoUrl = GlobalLeaderboardRules.sanitizeHttpsPhotoUrl(currentUser?.photoUrl?.toString()),
                isOutsideTop500 = isOutsideTop500,
                errorMessage = myRanking.errorMessage,
            )
        }

        // Ligue 1 official 16-club standings button (preserved)
        item {
            OutlinedButton(
                onClick = onOpenLigue1Standings,
                border = BorderStroke(1.dp, LbGold.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LbCardDark,
                    contentColor = LbGold,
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
                    tint = LbGold,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Voir le classement officiel Ligue 1 (16 clubs)",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Loading / Error / Empty states
        if (isLoading && rankedList.isEmpty()) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                ) {
                    CircularProgressIndicator(color = LbGold)
                }
            }
        } else if (errorMessage != null && rankedList.isEmpty()) {
            item {
                Surface(
                    color = LbCardDark,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, LbRed),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(18.dp),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color(0xFFFF8A8E),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { refreshNonce += 1 },
                            colors = ButtonDefaults.buttonColors(containerColor = LbRed),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Réessayer", color = LbText)
                        }
                    }
                }
            }
        } else if (rankedList.isEmpty()) {
            item {
                Surface(
                    color = LbCardDark,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, LbBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(22.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = LbGold.copy(alpha = 0.7f),
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = "Aucun participant classé pour la Journée $selectedMatchweek",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = LbText,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Les classements se remplissent automatiquement avec les vrais comptes Google et les points officiels validés.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LbMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            // Top 3 Podium (real users only)
            item {
                PodiumSection(podium = podium, currentUid = currentUser?.uid)
            }

            // Section header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "TOP 500 — JOURNÉE $selectedMatchweek",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                        color = LbGold,
                    )
                    Text(
                        text = "${rankedList.size} affichés",
                        style = MaterialTheme.typography.labelSmall,
                        color = LbMuted,
                    )
                }
            }

            // Rows up to #500
            itemsIndexed(
                items = rankedList,
                key = { _, item -> item.entry.userId },
            ) { _, ranked ->
                val isCurrentUser = ranked.entry.userId == currentUser?.uid
                LeaderboardRow(ranked = ranked, isCurrentUser = isCurrentUser)
            }

            // Pagination button up to 500
            if (hasMore && rankedList.size < GlobalLeaderboardRules.TOP_LIMIT) {
                item {
                    Button(
                        onClick = { loadMoreTop500() },
                        enabled = !isLoadingMore,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LbCardElevated,
                            contentColor = LbGold,
                        ),
                        border = BorderStroke(1.dp, LbGold.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("leaderboard_load_more_button"),
                    ) {
                        Text(
                            text = if (isLoadingMore) {
                                "Chargement..."
                            } else {
                                "Charger plus (${rankedList.size} / ${GlobalLeaderboardRules.TOP_LIMIT})"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showAdminSheet && isAdmin) {
        AdminLeaderboardScoreSheet(
            matchweek = selectedMatchweek,
            defaultUid = currentUser?.uid.orEmpty(),
            defaultDisplayName = GlobalLeaderboardRules.resolveGoogleDisplayName(currentUser?.displayName),
            isSaving = isSavingAdmin,
            onSave = { uid, name, pts, validateMw ->
                isSavingAdmin = true
                scope.launch {
                    val res = repo.setOfficialPointsAsAdmin(
                        matchweek = selectedMatchweek,
                        targetUid = uid,
                        targetDisplayName = name.ifBlank { null },
                        points = pts,
                        validateMatchweek = validateMw,
                    )
                    isSavingAdmin = false
                    res.onSuccess {
                        showAdminSheet = false
                        refreshNonce += 1
                        onShowMessage("Points officiels mis à jour pour J$selectedMatchweek.")
                    }.onFailure { err ->
                        onShowMessage("Échec : ${err.localizedMessage ?: "droits insuffisants"}")
                    }
                }
            },
            onDismiss = { if (!isSavingAdmin) showAdminSheet = false },
        )
    }
}

@Composable
private fun MyRankingCard(
    matchweek: Int,
    rank: Int?,
    entry: GlobalLeaderboardEntry?,
    fallbackName: String,
    fallbackPhotoUrl: String?,
    isOutsideTop500: Boolean,
    errorMessage: String?,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, if (isOutsideTop500) LbRed else LbGold),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        LbRed.copy(alpha = 0.22f),
                        LbCardDark,
                        LbGold.copy(alpha = 0.16f),
                    ),
                ),
                shape = RoundedCornerShape(18.dp),
            )
            .testTag("my_ranking_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "MY RANKING • J$matchweek",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                    color = LbGold,
                )
                if (isOutsideTop500) {
                    Surface(
                        color = LbRed,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "HORS TOP 500",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                            color = LbText,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(LbGoldSoft, LbGold))
                        ),
                ) {
                    Text(
                        text = if (rank != null) "#$rank" else "—",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                        color = LbBlack,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                UserAvatar(
                    name = entry?.displayName ?: fallbackName,
                    photoUrl = entry?.photoUrl ?: fallbackPhotoUrl,
                    ringColor = LbGold,
                    sizeDp = 38,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry?.displayName ?: fallbackName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = LbText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            errorMessage != null -> errorMessage
                            entry?.validatedByAdmin == true -> "Points officiels validés"
                            else -> "En attente de validation officielle"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LbMuted,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${entry?.points ?: 0}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                        color = LbGold,
                    )
                    Text(
                        text = "PTS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = LbMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumSection(
    podium: List<RankedLeaderboardEntry>,
    currentUid: String?,
) {
    val first = podium.getOrNull(0) ?: return
    val second = podium.getOrNull(1)
    val third = podium.getOrNull(2)

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_podium"),
    ) {
        if (second != null) {
            PodiumSpot(
                ranked = second,
                rankNumber = 2,
                accent = LbSilver,
                isChampion = false,
                isCurrentUser = second.entry.userId == currentUid,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        PodiumSpot(
            ranked = first,
            rankNumber = 1,
            accent = LbGold,
            isChampion = true,
            isCurrentUser = first.entry.userId == currentUid,
            modifier = Modifier.weight(1.18f),
        )

        if (third != null) {
            PodiumSpot(
                ranked = third,
                rankNumber = 3,
                accent = LbBronze,
                isChampion = false,
                isCurrentUser = third.entry.userId == currentUid,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PodiumMedalDisc(
    rank: Int,
    sizeDp: Int,
) {
    val brush = when (rank) {
        1 -> Brush.linearGradient(listOf(Color(0xFFFFF1BA), LbGold, Color(0xFFBE8F1F)))
        2 -> Brush.linearGradient(listOf(Color(0xFFF3F7FC), LbSilver, Color(0xFF8C9BB0)))
        else -> Brush.linearGradient(listOf(Color(0xFFF0C4A0), LbBronze, Color(0xFF91562C)))
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(brush)
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
    ) {
        Text(
            text = "$rank",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
            color = LbBlack,
            maxLines = 1,
        )
    }
}

@Composable
private fun PodiumSpot(
    ranked: RankedLeaderboardEntry,
    rankNumber: Int,
    accent: Color,
    isChampion: Boolean,
    isCurrentUser: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (isChampion) LbCardElevated else LbCardDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isChampion || isCurrentUser) 1.5.dp else 1.dp,
            color = accent.copy(alpha = if (isChampion) 0.9f else 0.72f),
        ),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (isChampion) 0.18f else 0.08f),
                            Color.Transparent,
                        )
                    )
                )
                .padding(horizontal = 8.dp, vertical = if (isChampion) 16.dp else 11.dp),
        ) {
            PodiumMedalDisc(
                rank = rankNumber,
                sizeDp = if (isChampion) 34 else 28,
            )
            UserAvatar(
                name = ranked.entry.displayName,
                photoUrl = ranked.entry.photoUrl,
                ringColor = accent,
                sizeDp = if (isChampion) 46 else 38,
            )
            Text(
                text = ranked.entry.displayName,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = LbText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${ranked.entry.points} pts",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                color = accent,
            )
        }
    }
}

@Composable
private fun LeaderboardRow(
    ranked: RankedLeaderboardEntry,
    isCurrentUser: Boolean,
) {
    val accent = when (ranked.rank) {
        1 -> LbGold
        2 -> LbSilver
        3 -> LbBronze
        else -> LbMuted
    }

    Surface(
        color = if (isCurrentUser) LbCardElevated else LbCardDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isCurrentUser) 1.5.dp else 1.dp,
            color = if (isCurrentUser) LbGold else LbBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_row_${ranked.rank}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.width(34.dp),
            ) {
                if (ranked.rank in 1..3) {
                    PodiumMedalDisc(rank = ranked.rank, sizeDp = 28)
                } else {
                    Text(
                        text = "${ranked.rank}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                        color = accent,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            UserAvatar(
                name = ranked.entry.displayName,
                photoUrl = ranked.entry.photoUrl,
                ringColor = if (isCurrentUser) LbGold else LbBorder,
                sizeDp = 36,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ranked.entry.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = LbText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCurrentUser) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = LbGold,
                            shape = RoundedCornerShape(5.dp),
                        ) {
                            Text(
                                text = "VOUS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                color = LbBlack,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                if (ranked.entry.validatedByAdmin) {
                    Text(
                        text = "Score officiel validé",
                        style = MaterialTheme.typography.labelSmall,
                        color = LbGold.copy(alpha = 0.85f),
                    )
                }
            }
            Text(
                text = "${ranked.entry.points} pts",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                color = if (isCurrentUser || ranked.rank <= 3) accent else LbText,
            )
        }
    }
}

@Composable
private fun UserAvatar(
    name: String,
    photoUrl: String?,
    ringColor: Color,
    sizeDp: Int,
) {
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "E" }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(LbCardElevated)
            .padding(1.dp)
            .clip(CircleShape)
            .background(ringColor),
    ) {
        val inner = (sizeDp - 4).dp
        if (photoUrl != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(photoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Avatar de $name",
                contentScale = ContentScale.Crop,
                error = { InitialsCircle(initials, inner) },
                loading = { InitialsCircle(initials, inner) },
                modifier = Modifier
                    .size(inner)
                    .clip(CircleShape),
            )
        } else {
            InitialsCircle(initials, inner)
        }
    }
}

@Composable
private fun InitialsCircle(initials: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF23232E)),
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
            color = LbGold,
        )
    }
}
