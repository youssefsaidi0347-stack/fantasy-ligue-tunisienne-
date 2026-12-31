package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import com.example.data.model.ClubMatchLockEngine
import com.example.data.model.ClubMatchLockInfo
import com.example.data.model.Formation
import com.example.data.model.FormationEngine
import com.example.data.model.Position
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.PitchDark
import com.example.ui.theme.PitchLight
import com.example.ui.theme.PitchLine
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.SquadPlayerUi

@Composable
fun FootballPitchView(
    formation: Formation,
    starters: List<SquadPlayerUi>,
    swapPendingPlayerId: String?,
    onPlayerClick: (SquadPlayerUi) -> Unit,
    clubLocks: Map<String, ClubMatchLockInfo> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    val pitchRows: List<List<SquadPlayerUi>> = FormationEngine.buildPitchRows(
        formation = formation,
        starters = starters,
        getPosition = { Position.fromName(it.player.position) },
        getSlotOrder = { it.slotOrder },
    )

    val pitchHeight = if (formation == Formation.F_4231) 560.dp else 468.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A3220),
                        Color(0xFF072416),
                    )
                )
            )
            .border(
                width = 1.5.dp,
                color = GoldAccent.copy(alpha = 0.52f),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(6.dp),
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(pitchHeight)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.22f),
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        // Strictly flat 2D top-down Canvas Pitch with mowed stripes, floodlight wash & full regulation markings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stripeCount = 10
            val stripeH = h / stripeCount
            for (i in 0 until stripeCount) {
                drawRect(
                    color = if (i % 2 == 0) PitchLight else PitchDark,
                    topLeft = Offset(0f, i * stripeH),
                    size = Size(w, stripeH + 1f),
                )
            }

            // Soft 2D broadcast floodlight radial wash from top center
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFEAFCEB).copy(alpha = 0.14f),
                        Color(0xFF2DD47F).copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.12f),
                    radius = maxOf(w, h) * 0.72f,
                ),
                size = size,
            )

            // Subtle stadium-edge vignette for crisp 2D depth
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.18f),
                        Color.Transparent,
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.26f),
                    )
                ),
                size = size,
            )

            val strokeW = 1.8.dp.toPx()
            val stroke = Stroke(width = strokeW)
            val pad = 12.dp.toPx()
            val fieldW = w - pad * 2
            val fieldH = h - pad * 2

            // Outer touchlines
            drawRect(
                color = PitchLine,
                topLeft = Offset(pad, pad),
                size = Size(fieldW, fieldH),
                style = stroke,
            )

            // 4 corner arcs
            val cornerR = 11.dp.toPx()
            val cornerSize = Size(cornerR * 2f, cornerR * 2f)
            drawArc(
                color = PitchLine,
                startAngle = 0f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(pad - cornerR, pad - cornerR),
                size = cornerSize,
                style = stroke,
            )
            drawArc(
                color = PitchLine,
                startAngle = 90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w - pad - cornerR, pad - cornerR),
                size = cornerSize,
                style = stroke,
            )
            drawArc(
                color = PitchLine,
                startAngle = 270f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(pad - cornerR, h - pad - cornerR),
                size = cornerSize,
                style = stroke,
            )
            drawArc(
                color = PitchLine,
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w - pad - cornerR, h - pad - cornerR),
                size = cornerSize,
                style = stroke,
            )

            // Halfway line
            drawLine(
                color = PitchLine,
                start = Offset(pad, h / 2f),
                end = Offset(w - pad, h / 2f),
                strokeWidth = strokeW,
            )

            // Center circle & spot
            val circleRadius = fieldW * 0.16f
            drawCircle(
                color = PitchLine,
                radius = circleRadius,
                center = Offset(w / 2f, h / 2f),
                style = stroke,
            )
            drawCircle(
                color = PitchLine,
                radius = 3.2.dp.toPx(),
                center = Offset(w / 2f, h / 2f),
            )

            // Top penalty box + 6-yard box + penalty spot + D-arc
            val boxW = fieldW * 0.56f
            val boxH = fieldH * 0.155f
            val smallW = fieldW * 0.26f
            val smallH = fieldH * 0.06f
            val spotDist = fieldH * 0.11f
            val arcR = fieldW * 0.11f
            val arcSize = Size(arcR * 2f, arcR * 2f)

            drawRect(
                color = PitchLine,
                topLeft = Offset((w - boxW) / 2f, pad),
                size = Size(boxW, boxH),
                style = stroke,
            )
            drawRect(
                color = PitchLine,
                topLeft = Offset((w - smallW) / 2f, pad),
                size = Size(smallW, smallH),
                style = stroke,
            )
            drawCircle(
                color = PitchLine,
                radius = 2.6.dp.toPx(),
                center = Offset(w / 2f, pad + spotDist),
            )
            drawArc(
                color = PitchLine,
                startAngle = 36f,
                sweepAngle = 108f,
                useCenter = false,
                topLeft = Offset(w / 2f - arcR, pad + spotDist - arcR),
                size = arcSize,
                style = stroke,
            )

            // Bottom penalty box + 6-yard box + penalty spot + D-arc
            drawRect(
                color = PitchLine,
                topLeft = Offset((w - boxW) / 2f, h - pad - boxH),
                size = Size(boxW, boxH),
                style = stroke,
            )
            drawRect(
                color = PitchLine,
                topLeft = Offset((w - smallW) / 2f, h - pad - smallH),
                size = Size(smallW, smallH),
                style = stroke,
            )
            drawCircle(
                color = PitchLine,
                radius = 2.6.dp.toPx(),
                center = Offset(w / 2f, h - pad - spotDist),
            )
            drawArc(
                color = PitchLine,
                startAngle = 216f,
                sweepAngle = 108f,
                useCenter = false,
                topLeft = Offset(w / 2f - arcR, h - pad - spotDist - arcR),
                size = arcSize,
                style = stroke,
            )
        }

        // Formation Pill Watermark in top-left corner
        Surface(
            color = NavyDeep.copy(alpha = 0.84f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        ) {
            Text(
                text = formation.displayName,
                color = GoldAccent,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                ),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }

        val isTabletWide = maxWidth >= 600.dp
        // Player Nodes arranged in tactical rows (zero overlap even on 5-player rows)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 34.dp, bottom = 12.dp, start = 4.dp, end = 4.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            pitchRows.forEachIndexed { rowIndex, rowPlayers ->
                val isDenseRow = rowPlayers.size >= 5
                val isCompactPitch = formation == Formation.F_4231
                val roleLabelOverride = when {
                    formation == Formation.F_4231 && rowIndex == 1 -> "MO"
                    formation == Formation.F_4231 && rowIndex == 2 -> "MD"
                    else -> null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pitch_row_${formation.displayName}_$rowIndex"),
                    horizontalArrangement = if (rowPlayers.size >= 4) {
                        Arrangement.spacedBy(2.dp)
                    } else {
                        Arrangement.SpaceEvenly
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowPlayers.forEach { squadPlayer ->
                        val nodeModifier = if (rowPlayers.size >= 4) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.widthIn(min = 68.dp, max = if (isTabletWide) 108.dp else 88.dp)
                        }
                        PitchPlayerNode(
                            squadPlayer = squadPlayer,
                            isSelectedForSwap = squadPlayer.player.id == swapPendingPlayerId,
                            isClubLocked = ClubMatchLockEngine.isClubLocked(clubLocks, squadPlayer.player.clubCode),
                            compact = isDenseRow || isCompactPitch,
                            wideScreen = isTabletWide,
                            roleLabelOverride = roleLabelOverride,
                            onClick = { onPlayerClick(squadPlayer) },
                            modifier = nodeModifier,
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
fun PitchPlayerNode(
    squadPlayer: SquadPlayerUi,
    isSelectedForSwap: Boolean,
    isClubLocked: Boolean = false,
    compact: Boolean = false,
    wideScreen: Boolean = false,
    roleLabelOverride: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelectedForSwap) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "node_scale",
    )
    // Mobile: max 48x58dp. Tablet/desktop: max 58x68dp.
    val jerseyMaxW = if (wideScreen) 58.dp else 48.dp
    val jerseyMaxH = if (wideScreen) 68.dp else 58.dp
    val nameFontSize = if (compact && !wideScreen) 9.sp else 10.sp
    val posFontSize = if (compact && !wideScreen) 7.5.sp else 8.sp
    val playerPosition = Position.fromName(squadPlayer.player.position)
    val badgeLabel = roleLabelOverride ?: playerPosition.codeFr

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("pitch_player_${squadPlayer.player.id}"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(jerseyMaxW)
                .height(jerseyMaxH),
        ) {
            ClubKitJerseyImage(
                clubCode = squadPlayer.player.clubCode,
                fallbackColorHex = squadPlayer.player.clubColorHex,
                highlightGold = squadPlayer.isCaptain || isSelectedForSwap,
                contentDescription = "Maillot ${squadPlayer.player.club}",
                modifier = Modifier
                    .widthIn(max = jerseyMaxW)
                    .heightIn(max = jerseyMaxH)
                    .aspectRatio(48f / 58f)
                    .testTag("pitch_jersey_${squadPlayer.player.id}"),
            )

            // Lock badge on left shoulder when the player's club match is within 6h / live
            if (isClubLocked) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-4).dp, y = 0.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(ErrorRed)
                        .border(1.5.dp, NavyDeep, CircleShape)
                        .testTag("pitch_lock_${squadPlayer.player.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "${squadPlayer.player.clubCode} verrouillé",
                        tint = TextWhite,
                        modifier = Modifier.size(9.dp),
                    )
                }
            }

            // Captain (C) or Vice-Captain (V) badge positioned neatly on right shoulder
            if (squadPlayer.isCaptain || squadPlayer.isViceCaptain) {
                val badgeBg = if (squadPlayer.isCaptain) GoldAccent else Color(0xFFDDE7F2)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = 0.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(1.5.dp, NavyDeep, CircleShape),
                ) {
                    Text(
                        text = if (squadPlayer.isCaptain) "C" else "V",
                        color = NavyDeep,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }
        }

        // 4–5 dp gap between jersey and player name
        Spacer(modifier = Modifier.height(if (compact && !wideScreen) 4.dp else 5.dp))

        Surface(
            color = if (isSelectedForSwap) GoldAccent else NavyDeep.copy(alpha = 0.90f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = squadPlayer.player.shortName,
                color = if (isSelectedForSwap) NavyDeep else TextWhite,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = nameFontSize,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Player position displayed clearly directly under the player name
        Surface(
            color = if (squadPlayer.isCaptain) GoldAccent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.94f),
            shape = RoundedCornerShape(4.dp),
        ) {
            Text(
                text = badgeLabel,
                color = NavyDeep,
                fontSize = posFontSize,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}
