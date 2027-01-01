package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ClubEntity
import com.example.data.local.PlayerEntity
import com.example.data.model.BudgetFormatter
import com.example.data.model.PlayersViewMode
import com.example.data.model.Position
import com.example.data.model.SortOption
import com.example.ui.components.ClubEmblemBadge
import com.example.ui.components.ClubKitJerseyImage
import com.example.ui.components.ClubLogoBadge
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.PlayerDetailSheet
import com.example.ui.components.PositionBadge
import com.example.ui.components.ScreenTitleHeader
import com.example.ui.components.SurfaceCard
import com.example.ui.theme.BorderSubtle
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
fun PlayersScreen(
    state: FantasyUiState,
    clubEntities: List<ClubEntity>,
    onSearchChange: (String) -> Unit,
    onSelectPosition: (Position?) -> Unit,
    onSelectClub: (String?) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onSelectViewMode: (PlayersViewMode) -> Unit,
    onAddClubPlayer: (ClubEntity, String, Position, Long?) -> Unit,
    onSetCaptain: (String) -> Unit,
    onTransferPlayer: (String) -> Unit,
    onOpenTransfers: () -> Unit,
) {
    var inspectedPlayer by remember { mutableStateOf<PlayerEntity?>(null) }
    var addPlayerClub by remember { mutableStateOf<ClubEntity?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val squadIds = state.squadPlayerIds
    val filtered = state.filteredPlayers
    val grouped = state.groupedFilteredPlayers
    val clubsByName = remember(clubEntities) { clubEntities.associateBy { it.name } }
    val clubCount = if (clubEntities.isNotEmpty()) clubEntities.size else state.clubs.size
    val showAllSelectedClubs = state.playersViewMode == PlayersViewMode.BY_CLUB &&
        state.searchQuery.isBlank() &&
        state.selectedPositionFilter == null
    val visibleClubs = remember(clubEntities, state.selectedClubFilter) {
        clubEntities.filter { state.selectedClubFilter == null || it.name == state.selectedClubFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyBackground),
    ) {
        // Compact pinned header: Title + Search only for maximum player list space
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScreenTitleHeader(
                title = "Joueurs",
                subtitle = "${filtered.size} / ${state.allPlayers.size} joueurs • $clubCount clubs",
                trailing = {
                    Surface(
                        color = RoyalBlue,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { sortMenuExpanded = true }
                            .testTag("players_sort_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Trier", tint = GoldAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = state.sortOption.labelFr,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextWhite,
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                            containerColor = NavySurfaceElevated,
                        ) {
                            SortOption.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = opt.labelFr,
                                            color = if (opt == state.sortOption) GoldAccent else TextWhite,
                                            fontWeight = if (opt == state.sortOption) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        onSelectSort(opt)
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                },
            )

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Nom, club ou poste (ex. GAR, EST, Belaïli)…", color = TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = GoldAccent) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search), tint = TextMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = NavySurface,
                    unfocusedContainerColor = NavySurface,
                    focusedBorderColor = GoldAccent,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    cursorColor = GoldAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("players_search_input"),
            )
        }

        // Scrollable filters + grouped/flat players list
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("players_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // View mode toggle (Par club / Liste)
            item(key = "filter_mode") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PlayersViewMode.entries.forEach { mode ->
                        val selected = state.playersViewMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectViewMode(mode) },
                            label = {
                                Text(
                                    text = mode.labelFr,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = GoldAccent,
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
                                .testTag("players_mode_${mode.name}"),
                        )
                    }
                }
            }

            // Position filter chips
            item(key = "filter_positions") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        val selected = state.selectedPositionFilter == null
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPosition(null) },
                            label = { Text("Tous", fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurfaceElevated,
                                labelColor = TextMuted,
                                selectedContainerColor = GoldAccent,
                                selectedLabelColor = NavyBackground,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderSubtle,
                                selectedBorderColor = GoldAccent,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                    items(Position.entries) { pos ->
                        val selected = state.selectedPositionFilter == pos
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPosition(if (selected) null else pos) },
                            label = { Text(pos.pluralFr, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurfaceElevated,
                                labelColor = TextMuted,
                                selectedContainerColor = pos.badgeColor,
                                selectedLabelColor = NavyBackground,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderSubtle,
                                selectedBorderColor = pos.badgeColor,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("players_filter_${pos.codeFr}"),
                        )
                    }
                }
            }

            // Club filter chips (16 official clubs)
            item(key = "filter_clubs") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        val selected = state.selectedClubFilter == null
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectClub(null) },
                            label = { Text("Tous ($clubCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = GoldAccent,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                    items(clubEntities, key = { "chip_${it.code}" }) { club ->
                        val selected = state.selectedClubFilter == club.name
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectClub(if (selected) null else club.name) },
                            label = { Text(club.name, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = GoldAccent,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("players_club_${club.code}"),
                        )
                    }
                }
            }

            item(key = "banner") {
                DemoModeBanner(
                    text = "16 clubs officiels. Prix officiels fixes (administrateur uniquement). Points et stats : « À vérifier ».",
                )
            }

            if (showAllSelectedClubs && visibleClubs.isNotEmpty()) {
                visibleClubs.forEach { club ->
                    val clubPlayers = grouped[club.name].orEmpty()

                    item(key = "club_hdr_${club.code}") {
                        ClubHeaderCard(
                            club = club,
                            playerCount = clubPlayers.size,
                            onAddClick = { addPlayerClub = club },
                        )
                    }

                    if (clubPlayers.isEmpty()) {
                        item(key = "club_empty_${club.code}") {
                            EmptyRosterClubCard(
                                club = club,
                                onAddClick = { addPlayerClub = club },
                            )
                        }
                    } else {
                        val byPosition = Position.entries.mapNotNull { pos ->
                            val group = clubPlayers.filter { Position.fromName(it.position) == pos }
                            if (group.isEmpty()) null else pos to group
                        }
                        byPosition.forEach { (pos, posPlayers) ->
                            item(key = "pos_hdr_${club.code}_${pos.name}") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                                ) {
                                    PositionBadge(position = pos)
                                    Text(
                                        text = "${pos.pluralFr} (${posPlayers.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextMuted,
                                    )
                                }
                            }
                            items(posPlayers, key = { "grp_${it.id}" }) { player ->
                                PlayerListCard(
                                    player = player,
                                    isInSquad = player.id in squadIds,
                                    onClick = { inspectedPlayer = player },
                                )
                            }
                        }
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(
                                text = "Aucun joueur trouvé",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Essayez un autre nom, poste ou club.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                    }
                }
            } else if (state.playersViewMode == PlayersViewMode.BY_CLUB) {
                grouped.forEach { (clubName, clubPlayers) ->
                    val fallbackCode = clubPlayers.firstOrNull()?.clubCode ?: "TN"
                    val fallbackColor = clubPlayers.firstOrNull()?.clubColorHex ?: 0xFF29466D
                    val club = clubsByName[clubName] ?: ClubEntity(
                        code = fallbackCode,
                        name = clubName,
                        shortName = fallbackCode,
                        primaryColorHex = fallbackColor,
                        secondaryColorHex = 0xFFE5B94C,
                    )

                    item(key = "club_hdr_${club.code}") {
                        ClubHeaderCard(
                            club = club,
                            playerCount = clubPlayers.size,
                            onAddClick = { addPlayerClub = club },
                        )
                    }

                    val byPosition = Position.entries.mapNotNull { pos ->
                        val group = clubPlayers.filter { Position.fromName(it.position) == pos }
                        if (group.isEmpty()) null else pos to group
                    }
                    byPosition.forEach { (pos, posPlayers) ->
                        item(key = "pos_hdr_${club.code}_${pos.name}") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            ) {
                                PositionBadge(position = pos)
                                Text(
                                    text = "${pos.pluralFr} (${posPlayers.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextMuted,
                                )
                            }
                        }
                        items(posPlayers, key = { "grp_${it.id}" }) { player ->
                            PlayerListCard(
                                player = player,
                                isInSquad = player.id in squadIds,
                                onClick = { inspectedPlayer = player },
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { player ->
                    PlayerListCard(
                        player = player,
                        isInSquad = player.id in squadIds,
                        onClick = { inspectedPlayer = player },
                    )
                }
            }
        }
    }

    inspectedPlayer?.let { player ->
        val freshPlayer = state.allPlayers.firstOrNull { it.id == player.id } ?: player
        val squadEntry = state.squad.firstOrNull { it.player.id == freshPlayer.id }
        PlayerDetailSheet(
            player = freshPlayer,
            isInSquad = squadEntry != null,
            isStarter = squadEntry?.isStarter == true,
            isCaptain = squadEntry?.isCaptain == true,
            lockInfo = state.lockInfoFor(freshPlayer.clubCode),
            historyEntries = state.historyForPlayer(freshPlayer.id),
            playedMatchweeks = state.playedMatchweeks,
            onDismiss = { inspectedPlayer = null },
            onSetCaptain = if (squadEntry?.isStarter == true) {
                { onSetCaptain(freshPlayer.id) }
            } else {
                null
            },
            onTransferPlayer = {
                if (squadEntry != null) {
                    onTransferPlayer(freshPlayer.id)
                } else {
                    onOpenTransfers()
                }
            },
        )
    }

    addPlayerClub?.let { club ->
        AddClubPlayerDialog(
            club = club,
            onDismiss = { addPlayerClub = null },
            onConfirm = { name, position, priceTnd ->
                onAddClubPlayer(club, name, position, priceTnd)
                addPlayerClub = null
            },
        )
    }
}

@Composable
private fun ClubHeaderCard(
    club: ClubEntity,
    playerCount: Int,
    onAddClick: () -> Unit,
) {
    Surface(
        color = RoyalBlue,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("club_header_${club.code}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        ) {
            ClubEmblemBadge(
                clubCode = club.code,
                primaryColorHex = club.primaryColorHex,
                secondaryColorHex = club.secondaryColorHex,
                logoUrl = club.logoUrl,
                size = 38.dp,
                highlightGold = true,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = club.name.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (playerCount == 0 || !club.isRosterVerified) {
                    Text(
                        text = club.rosterNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (playerCount == 0) GoldAccent else WarningAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                color = NavyDeep,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = if (playerCount > 0) "$playerCount j." else "À vérif.",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (playerCount > 0) GoldAccent else WarningAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            IconButton(
                onClick = onAddClick,
                modifier = Modifier.testTag("header_add_player_${club.code}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Ajouter un joueur à ${club.name}",
                    tint = GoldAccent,
                )
            }
        }
    }
}

@Composable
private fun EmptyRosterClubCard(
    club: ClubEntity,
    onAddClick: () -> Unit,
) {
    SurfaceCard(
        borderColor = WarningAmber.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_club_card_${club.code}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Effectif non fourni — À vérifier",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextWhite,
                )
            }
            Text(
                text = "Aucun joueur, poste ou statistique n'a été inventé pour ${club.name}. Ajoutez les joueurs officiels manuellement ou importez la liste.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalBlue,
                    contentColor = GoldAccent,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_player_${club.code}"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ajouter un joueur", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AddClubPlayerDialog(
    club: ClubEntity,
    onDismiss: () -> Unit,
    onConfirm: (name: String, position: Position, priceTnd: Long?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedPosition by remember { mutableStateOf(Position.MID) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClubEmblemBadge(
                    clubCode = club.code,
                    primaryColorHex = club.primaryColorHex,
                    secondaryColorHex = club.secondaryColorHex,
                    logoUrl = club.logoUrl,
                    size = 34.dp,
                    highlightGold = true,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Ajouter un joueur",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextWhite,
                    )
                    Text(
                        text = club.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Nom complet du joueur", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldAccent,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        cursorColor = GoldAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_player_name_input"),
                )

                Text(
                    text = "Poste",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Position.entries.forEach { pos ->
                        val selected = selectedPosition == pos
                        FilterChip(
                            selected = selected,
                            onClick = { selectedPosition = pos },
                            label = {
                                Text(
                                    text = pos.codeFr,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavySurface,
                                labelColor = TextMuted,
                                selectedContainerColor = pos.badgeColor,
                                selectedLabelColor = NavyBackground,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_player_pos_${pos.codeFr}"),
                        )
                    }
                }

                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Prix officiel défini par l'administrateur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }
                }

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningAmber,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.length < 2) {
                        errorMessage = "Saisissez le nom officiel du joueur."
                        return@Button
                    }
                    onConfirm(trimmed, selectedPosition, null)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldAccent,
                    contentColor = NavyDeep,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_player_confirm_button"),
            ) {
                Text("Enregistrer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text("Annuler", color = TextMuted)
            }
        },
    )
}

@Composable
private fun PlayerListCard(
    player: PlayerEntity,
    isInSquad: Boolean,
    onClick: () -> Unit,
) {
    val hasNoteWarning = player.verificationNote.contains("homonyme", ignoreCase = true) ||
        player.verificationNote.contains("également présent", ignoreCase = true) ||
        player.verificationNote.contains("orthographe proche", ignoreCase = true)
    val pos = Position.fromName(player.position)

    SurfaceCard(
        color = NavySurface,
        borderColor = if (isInSquad) GoldAccent.copy(alpha = 0.72f) else BorderSubtle.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("player_card_${player.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Flat 2D vertical position accent bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(pos.badgeColor),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp, vertical = 10.dp),
            ) {
                // Dark-navy jersey showcase stage with micro club crest
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 50.dp, height = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NavyDeep),
                ) {
                    ClubKitJerseyImage(
                        clubCode = player.clubCode,
                        fallbackColorHex = player.clubColorHex,
                        highlightGold = isInSquad,
                        contentDescription = "Maillot ${player.club}",
                        modifier = Modifier
                            .size(width = 40.dp, height = 48.dp)
                            .aspectRatio(48f / 58f),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp),
                    ) {
                        ClubLogoBadge(
                            clubCode = player.clubCode,
                            primaryColorHex = player.clubColorHex,
                            size = 18.dp,
                            highlightGold = false,
                            contentDescription = "Logo ${player.club}",
                        )
                    }
                }
                Spacer(modifier = Modifier.width(11.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = player.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isInSquad) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Dans mon équipe",
                                tint = GoldAccent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (hasNoteWarning) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "À vérifier",
                                tint = WarningAmber,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PositionBadge(position = pos)
                        Text(
                            text = player.club,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        color = if (player.priceTnd != null) GoldAccent.copy(alpha = 0.16f) else NavyDeep,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (player.priceTnd != null) GoldAccent.copy(alpha = 0.55f) else BorderSubtle,
                        ),
                    ) {
                        Text(
                            text = player.priceTnd?.let { BudgetFormatter.formatCompactTnd(it) } ?: "À vérif.",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (player.priceTnd != null) GoldAccent else TextMuted,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = player.fantasyPoints?.let { "$it pts" } ?: "À vérifier",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (player.fantasyPoints != null) SuccessGreen else TextMuted,
                    )
                }
            }
        }
    }
}
