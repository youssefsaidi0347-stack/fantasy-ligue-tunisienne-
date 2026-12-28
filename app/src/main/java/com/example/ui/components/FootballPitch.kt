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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.example.data.model.Formation
import com.example.data.model.Position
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
    modifier: Modifier = Modifier,
) {
    val gks = starters.filter { Position.fromName(it.player.position) == Position.GK }
    val defs = starters.filter { Position.fromName(it.player.position) == Position.DEF }
    val mids = starters.filter { Position.fromName(it.player.position) == Position.MID }
    val fwds = starters.filter { Position.fromName(it.player.position) == Position.FWD }

    val pitchRows: List<List<SquadPlayerUi>> = when (formation) {
        Formation.F_4231 -> {
            // Split 5 mids into 3 attacking mids (top) and 2 defensive mids (bottom)
            listOf(
                fwds,
                mids.take(3),
                mids.drop(3),
                defs,
                gks,
            )
        }
        else -> listOf(fwds, mids, defs, gks)
    }

    val pitchHeight = if (formation == Formation.F_4231) 460.dp else 430.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(pitchHeight)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.5.dp,
                color = GoldAccent.copy(alpha = 0.45f),
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        // Custom Canvas Pitch with stripes & crisp markings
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

            // Subtle vignette
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.16f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.22f),
                    )
                ),
                size = size,
            )

            val stroke = Stroke(width = 2.dp.toPx())
            val pad = 12.dp.toPx()
            val fieldW = w - pad * 2
            val fieldH = h - pad * 2

            // Outer boundary
            drawRect(
                color = PitchLine,
                topLeft = Offset(pad, pad),
                size = Size(fieldW, fieldH),
                style = stroke,
            )

            // Halfway line
            drawLine(
                color = PitchLine,
                start = Offset(pad, h / 2f),
                end = Offset(w - pad, h / 2f),
                strokeWidth = 2.dp.toPx(),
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
                radius = 3.dp.toPx(),
                center = Offset(w / 2f, h / 2f),
            )

            // Top penalty box
            val boxW = fieldW * 0.56f
            val boxH = fieldH * 0.15f
            drawRect(
                color = PitchLine,
                topLeft = Offset((w - boxW) / 2f, pad),
                size = Size(boxW, boxH),
                style = stroke,
            )
            // Top 6-yard box
            val smallW = fieldW * 0.26f
            val smallH = fieldH * 0.06f
            drawRect(
                color = PitchLine,
                topLeft = Offset((w - smallW) / 2f, pad),
                size = Size(smallW, smallH),
                style = stroke,
            )

            // Bottom penalty box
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
        }

        // Formation Pill Watermark in top-left corner
        Surface(
            color = NavyDeep.copy(alpha = 0.72f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        ) {
            Text(
                text = formation.displayName,
                color = GoldAccent,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        // Player Nodes arranged in tactical rows
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 18.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            pitchRows.forEach { rowPlayers ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowPlayers.forEach { squadPlayer ->
                        PitchPlayerNode(
                            squadPlayer = squadPlayer,
                            isSelectedForSwap = squadPlayer.player.id == swapPendingPlayerId,
                            onClick = { onPlayerClick(squadPlayer) },
                        )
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelectedForSwap) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "node_scale",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .scale(scale)
            .widthIn(min = 56.dp, max = 76.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag("pitch_player_${squadPlayer.player.id}"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ClubJerseyBadge(
                clubCode = squadPlayer.player.clubCode,
                colorHex = squadPlayer.player.clubColorHex,
                shirtNumber = squadPlayer.player.shirtNumber,
                size = 38.dp,
                highlightGold = squadPlayer.isCaptain || isSelectedForSwap,
            )

            // Captain badge (C)
            if (squadPlayer.isCaptain) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-4).dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(GoldAccent)
                        .border(1.5.dp, NavyDeep, CircleShape),
                ) {
                    Text(
                        text = "C",
                        color = NavyDeep,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Surface(
            color = if (isSelectedForSwap) GoldAccent else NavyDeep.copy(alpha = 0.88f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = squadPlayer.player.shortName,
                color = if (isSelectedForSwap) NavyDeep else TextWhite,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.height(1.dp))

        Surface(
            color = if (squadPlayer.isCaptain) GoldAccent.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f),
            shape = RoundedCornerShape(4.dp),
        ) {
            val ptsLabel = squadPlayer.effectiveTotalPoints?.let { pts ->
                if (squadPlayer.isCaptain) "$pts pts (x2)" else "$pts pts"
            } ?: if (squadPlayer.isCaptain) {
                "Cap. (x2)"
            } else {
                squadPlayer.player.priceTnd?.let {
                    com.example.data.model.BudgetFormatter.formatCompactTnd(it).replace(" TND", "")
                } ?: "À vérif."
            }
            Text(
                text = ptsLabel,
                color = NavyDeep,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}
