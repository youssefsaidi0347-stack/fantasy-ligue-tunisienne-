package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.news.NewsArticle
import com.example.news.NewsCategory
import com.example.news.NewsFetchResult
import com.example.news.NewsRepository
import com.example.news.NewsVerificationStatus
import com.example.notifications.MatchweekNotificationHelper
import com.example.notifications.NewsNotificationHelper
import com.example.ui.components.SurfaceCard
import com.example.ui.components.clubLogoResId
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSubtle
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.update.AppVersionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NEWS_DATE_FMT = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.FRANCE)
private val NEWS_TIME_FMT = SimpleDateFormat("HH:mm", Locale.FRANCE)
private const val AUTO_REFRESH_INTERVAL_MS = 15L * 60L * 1000L

@Composable
fun NewsScreen(
    userEmail: String?,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = remember(userEmail) { AppVersionManager.isAdminEmail(userEmail) }

    var articles by remember { mutableStateOf<List<NewsArticle>>(NewsRepository.loadCache(context)) }
    var selectedCategory by remember { mutableStateOf(NewsCategory.ALL) }
    var isLoading by remember { mutableStateOf(articles.isEmpty()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var offlineBanner by remember { mutableStateOf<String?>(null) }
    var sourceSummary by remember { mutableStateOf("Mosaïque FM • La Presse • Google Actualités TN") }
    var lastUpdatedAt by remember { mutableLongStateOf(0L) }
    var showPublishSheet by remember { mutableStateOf(false) }
    var hasNotifPermission by remember {
        mutableStateOf(MatchweekNotificationHelper.hasNotificationPermission(context))
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted || MatchweekNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            NewsNotificationHelper.ensureChannel(context)
            onShowMessage("Alertes actualités importantes activées.")
        } else {
            onShowMessage("Autorisation de notifications refusée.")
        }
    }

    suspend fun loadNews(force: Boolean) {
        if (articles.isEmpty()) isLoading = true else isRefreshing = true
        try {
            when (val res = NewsRepository.fetchNews(context.applicationContext, forceRefresh = force)) {
                is NewsFetchResult.Success -> {
                    articles = res.articles
                    sourceSummary = res.sourceSummary.ifBlank { "Sources vérifiées" }
                    offlineBanner = null
                    lastUpdatedAt = System.currentTimeMillis()
                    NewsNotificationHelper.notifyImportantNewsIfNew(context.applicationContext, res.articles)
                }
                is NewsFetchResult.Error -> {
                    if (res.cachedArticles.isNotEmpty()) {
                        articles = res.cachedArticles
                    }
                    offlineBanner = res.messageFr
                }
            }
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    // Initial load + automatic periodic refresh every 15 minutes while screen stays open
    LaunchedEffect(Unit) {
        loadNews(force = false)
        while (true) {
            delay(AUTO_REFRESH_INTERVAL_MS)
            loadNews(force = true)
        }
    }

    val filteredArticles = remember(articles, selectedCategory) {
        when (selectedCategory) {
            NewsCategory.ALL -> articles
            NewsCategory.BREAKING -> articles.filter { it.isBreaking }
            else -> articles.filter { it.category == selectedCategory }
        }
    }

    val breakingCount = remember(articles) { articles.count { it.isBreaking } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground)
            .testTag("news_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header banner
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NavyDeep,
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    NavyDeep,
                                    RoyalBlue.copy(alpha = 0.55f),
                                    NavyDeep,
                                ),
                            ),
                        )
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GoldAccent.copy(alpha = 0.18f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Newspaper,
                                    contentDescription = stringResource(R.string.home_nav_news),
                                    tint = GoldAccent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTUALITÉS",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    color = TextWhite,
                                )
                                Text(
                                    text = "Ligue 1 Tunisienne • Flux vérifiés en direct",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldSoft,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { showPublishSheet = true },
                                    modifier = Modifier.testTag("news_admin_publish_button"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(GoldAccent),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Publier un communiqué officiel",
                                            tint = NavyDeep,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { scope.launch { loadNews(force = true) } },
                                enabled = !isRefreshing && !isLoading,
                                modifier = Modifier.testTag("news_refresh_button"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(RoyalBlue),
                                ) {
                                    if (isRefreshing) {
                                        CircularProgressIndicator(
                                            color = GoldAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Actualiser les actualités",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = sourceSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (lastUpdatedAt > 0L) {
                                Text(
                                    text = "MAJ ${NEWS_TIME_FMT.format(Date(lastUpdatedAt))}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SuccessGreen,
                                )
                            }
                        }

                        // Verification legend
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VerificationLegendDot(color = SuccessGreen, label = "Confirmé")
                            VerificationLegendDot(color = WarningAmber, label = "Rumeur")
                            VerificationLegendDot(color = Color(0xFF4CA5F5), label = "Presse")
                            if (breakingCount > 0) {
                                Spacer(modifier = Modifier.weight(1f))
                                BreakingPill(compact = true)
                            }
                        }
                    }
                }
            }
        }

        // Optional notifications prompt on Android 13+
        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                SurfaceCard(
                    color = NavySurfaceElevated,
                    borderColor = GoldAccent.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alertes Breaking News & blessures",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextWhite,
                            )
                            Text(
                                text = "Recevez une notification uniquement pour les infos urgentes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = NavyDeep,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("news_enable_notifications_button"),
                        ) {
                            Text("Activer", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                NewsCategory.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    val isBreakingChip = cat == NewsCategory.BREAKING
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = {
                            val label = if (isBreakingChip && breakingCount > 0) {
                                "${cat.labelFr} ($breakingCount)"
                            } else {
                                cat.labelFr
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                            )
                        },
                        leadingIcon = if (isBreakingChip) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = NavySurface,
                            labelColor = if (isBreakingChip) ErrorRed else TextMuted,
                            iconColor = if (isBreakingChip) ErrorRed else TextMuted,
                            selectedContainerColor = if (isBreakingChip) ErrorRed else GoldAccent,
                            selectedLabelColor = if (isBreakingChip) TextWhite else NavyDeep,
                            selectedLeadingIconColor = if (isBreakingChip) TextWhite else NavyDeep,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = if (isBreakingChip) ErrorRed.copy(alpha = 0.6f) else BorderSubtle,
                            selectedBorderColor = if (isBreakingChip) ErrorRed else GoldAccent,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("news_cat_${cat.name}"),
                    )
                }
            }
        }

        // Offline / error banner (still shows verified cache if available)
        if (offlineBanner != null) {
            item {
                Surface(
                    color = WarningAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = offlineBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWhite,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Loading / Empty / Articles
        when {
            isLoading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = GoldAccent)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Chargement des actualités vérifiées…",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            filteredArticles.isEmpty() -> {
                item {
                    SurfaceCard(
                        color = NavySurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Newspaper,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = if (selectedCategory == NewsCategory.ALL) {
                                    "Aucune actualité disponible pour le moment."
                                } else {
                                    "Aucun article vérifié dans la catégorie « ${selectedCategory.labelFr} »."
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextWhite,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Seules les informations issues de sources fiables et autorisées sont affichées — aucune fausse actualité n'est générée.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                textAlign = TextAlign.Center,
                            )
                            OutlinedButton(
                                onClick = {
                                    if (selectedCategory != NewsCategory.ALL) {
                                        selectedCategory = NewsCategory.ALL
                                    } else {
                                        scope.launch { loadNews(force = true) }
                                    }
                                },
                                border = BorderStroke(1.dp, GoldAccent),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(
                                    text = if (selectedCategory != NewsCategory.ALL) "Voir tout" else "Réessayer",
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                items(filteredArticles, key = { it.id }) { article ->
                    NewsArticleCard(
                        article = article,
                        onOpenSource = { url ->
                            if (url.startsWith("https://")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    onShowMessage("Impossible d'ouvrir l'article dans le navigateur.")
                                }
                            } else {
                                onShowMessage("Lien de source externe indisponible.")
                            }
                        },
                    )
                }
            }
        }

        // Source attribution disclaimer
        item {
            Text(
                text = "Sources autorisées : Mosaïque FM, La Presse de Tunisie, Google Actualités TN et communiqués officiels publiés par l'administrateur. Actualisation automatique toutes les 15 minutes.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSubtle,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }

    if (showPublishSheet && isAdmin) {
        AdminPublishNewsSheet(
            onPublished = {
                showPublishSheet = false
                onShowMessage("Communiqué officiel publié.")
                scope.launch { loadNews(force = true) }
            },
            onDismiss = { showPublishSheet = false },
        )
    }
}

@Composable
private fun VerificationLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun BreakingPill(compact: Boolean = false) {
    val pulse = rememberInfiniteTransition(label = "breaking_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breaking_alpha",
    )

    Surface(
        color = ErrorRed,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, TextWhite.copy(alpha = 0.5f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(TextWhite),
            )
            Text(
                text = "BREAKING NEWS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                ),
                color = TextWhite,
            )
        }
    }
}

@Composable
private fun NewsArticleCard(
    article: NewsArticle,
    onOpenSource: (String) -> Unit,
) {
    val hasValidLink = article.sourceUrl.startsWith("https://")
    val verificationColor = when (article.verificationStatus) {
        NewsVerificationStatus.CONFIRMED -> SuccessGreen
        NewsVerificationStatus.RUMOR -> WarningAmber
        NewsVerificationStatus.PRESS -> Color(0xFF4CA5F5)
    }
    val verificationIcon = when (article.verificationStatus) {
        NewsVerificationStatus.CONFIRMED -> Icons.Rounded.Verified
        NewsVerificationStatus.RUMOR -> Icons.Rounded.ReportProblem
        NewsVerificationStatus.PRESS -> Icons.Rounded.CheckCircle
    }

    SurfaceCard(
        color = NavySurface,
        borderColor = if (article.isBreaking) ErrorRed.copy(alpha = 0.75f) else BorderSubtle,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = hasValidLink) { onOpenSource(article.sourceUrl) }
            .testTag("news_card_${article.id}"),
    ) {
        Column {
            // Image header (real RSS image -> club crest -> floodlit stadium)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.5f)
                    .background(NavyDeep),
            ) {
                NewsImageBanner(imageUrl = article.imageUrl, clubCode = article.clubCode)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    NavyDeep.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    NavyDeep.copy(alpha = 0.85f),
                                ),
                            ),
                        ),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    if (article.isBreaking) {
                        BreakingPill()
                    }
                    Surface(
                        color = NavyDeep.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = article.category.labelFr,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldSoft,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Verification badge at bottom-left
                Surface(
                    color = NavyDeep.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, verificationColor.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = verificationIcon,
                            contentDescription = null,
                            tint = verificationColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = article.verificationStatus.labelFr,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                            ),
                            color = verificationColor,
                        )
                    }
                }
            }

            // Content body
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp),
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextWhite,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = article.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = article.sourceName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = NEWS_DATE_FMT.format(Date(article.publishedAtMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSubtle,
                        )
                    }
                    if (hasValidLink) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Lire la source",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldSoft,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Ouvrir l'article source",
                                tint = GoldSoft,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsImageBanner(imageUrl: String?, clubCode: String?) {
    val context = LocalContext.current
    if (!imageUrl.isNullOrBlank() && imageUrl.startsWith("https://")) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            error = { NewsFallbackBanner(clubCode = clubCode) },
            loading = { NewsFallbackBanner(clubCode = clubCode) },
        )
    } else {
        NewsFallbackBanner(clubCode = clubCode)
    }
}

@Composable
private fun NewsFallbackBanner(clubCode: String?) {
    val logoRes = clubCode?.let(::clubLogoResId)
    if (logoRes != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            RoyalBlue,
                            NavyDeep,
                        ),
                        radius = 420f,
                    ),
                ),
        ) {
            Image(
                painter = painterResource(logoRes),
                contentDescription = clubCode,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(86.dp)
                    .padding(6.dp),
            )
        }
    } else {
        Image(
            painter = painterResource(R.drawable.img_hero_stadium_1798407399483),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminPublishNewsSheet(
    onPublished: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var sourceName by remember { mutableStateOf("Communiqué Officiel") }
    var sourceUrl by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var clubCode by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NewsCategory.CLUBS) }
    var verification by remember { mutableStateOf(NewsVerificationStatus.CONFIRMED) }
    var isBreaking by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "PUBLIER UN COMMUNIQUÉ",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = GoldAccent,
            )
            Text(
                text = "Réservé à l'administrateur • Publiez uniquement des informations vérifiées.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre (min 3 caractères)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description vérifiée") },
                minLines = 3,
                maxLines = 5,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = sourceName,
                    onValueChange = { sourceName = it },
                    label = { Text("Source officielle") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = clubCode,
                    onValueChange = { clubCode = it.uppercase().take(6) },
                    label = { Text("Club (ex: EST)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.width(120.dp),
                )
            }
            OutlinedTextField(
                value = sourceUrl,
                onValueChange = { sourceUrl = it },
                label = { Text("URL source https://... (optionnel)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = imageUrl,
                onValueChange = { imageUrl = it },
                label = { Text("URL image https://... (optionnel)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Catégorie", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                NewsCategory.entries.filter { it != NewsCategory.ALL }.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.labelFr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldAccent,
                            selectedLabelColor = NavyDeep,
                        ),
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Text("Statut de vérification", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                NewsVerificationStatus.entries.forEach { st ->
                    FilterChip(
                        selected = verification == st,
                        onClick = { verification = st },
                        label = { Text(st.labelFr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldAccent,
                            selectedLabelColor = NavyDeep,
                        ),
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Surface(
                color = NavySurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Marquer comme BREAKING NEWS",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextWhite,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = isBreaking,
                        onCheckedChange = { isBreaking = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextWhite,
                            checkedTrackColor = ErrorRed,
                        ),
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }

            Button(
                onClick = {
                    val t = title.trim()
                    val d = description.trim()
                    val s = sourceName.trim()
                    val su = sourceUrl.trim()
                    val iu = imageUrl.trim()
                    if (t.length < 3 || d.length < 3 || s.length < 2) {
                        errorMsg = "Veuillez renseigner un titre, une description et une source valides."
                        return@Button
                    }
                    if ((su.isNotEmpty() && !su.startsWith("https://")) ||
                        (iu.isNotEmpty() && !iu.startsWith("https://"))
                    ) {
                        errorMsg = "Les URLs doivent commencer par https://"
                        return@Button
                    }
                    errorMsg = null
                    isSaving = true
                    scope.launch {
                        val res = NewsRepository.publishVerifiedNewsAsAdmin(
                            context = context,
                            title = t,
                            description = d,
                            sourceName = s,
                            sourceUrl = su,
                            imageUrl = iu,
                            category = category,
                            verificationStatus = verification,
                            isBreaking = isBreaking,
                            clubCode = clubCode.takeIf { it.isNotBlank() },
                        )
                        isSaving = false
                        res.onSuccess { onPublished() }
                            .onFailure { err ->
                                errorMsg = err.localizedMessage ?: "Échec de la publication (droits admin requis)."
                            }
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = NavyDeep, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Publier", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}
