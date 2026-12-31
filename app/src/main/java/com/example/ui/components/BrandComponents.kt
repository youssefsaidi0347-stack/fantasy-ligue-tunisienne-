package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Position
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun AppDrawableImage(
    resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(resId)
    } else {
        null
    }
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun ClubJerseyBadge(
    clubCode: String,
    colorHex: Long,
    shirtNumber: Int? = null,
    size: Dp = 40.dp,
    highlightGold: Boolean = false,
) {
    val baseColor = Color(colorHex)
    val luminance = (0.299 * baseColor.red + 0.587 * baseColor.green + 0.114 * baseColor.blue)
    val textColor = if (luminance > 0.62) NavyDeep else Color.White

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        baseColor.copy(alpha = 0.96f),
                        baseColor.copy(alpha = 0.70f),
                    )
                )
            )
            .border(
                width = if (highlightGold) 2.dp else 1.dp,
                color = if (highlightGold) GoldAccent else Color.White.copy(alpha = 0.35f),
                shape = CircleShape,
            ),
    ) {
        Text(
            text = shirtNumber?.toString() ?: clubCode.take(3),
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (size >= 40.dp) 12.sp else 10.sp,
            ),
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

private val ClubShieldShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.50f, h * 0.02f)
    lineTo(w * 0.94f, h * 0.16f)
    lineTo(w * 0.88f, h * 0.62f)
    quadraticTo(w * 0.80f, h * 0.84f, w * 0.50f, h * 0.98f)
    quadraticTo(w * 0.20f, h * 0.84f, w * 0.12f, h * 0.62f)
    lineTo(w * 0.06f, h * 0.16f)
    close()
}

@Composable
fun ClubEmblemBadge(
    clubCode: String,
    primaryColorHex: Long,
    secondaryColorHex: Long,
    logoUrl: String? = null,
    size: Dp = 38.dp,
    highlightGold: Boolean = false,
) {
    ClubLogoBadge(
        clubCode = clubCode,
        primaryColorHex = primaryColorHex,
        secondaryColorHex = secondaryColorHex,
        logoUrl = logoUrl,
        size = size,
        highlightGold = highlightGold,
    )
}

@Composable
fun PositionBadge(
    position: Position,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = position.badgeColor.copy(alpha = 0.18f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, position.badgeColor.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Text(
            text = position.codeFr,
            color = position.badgeColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun DemoModeBanner(
    text: String = "Mode démo : joueurs et scores fictifs, prêt pour flux en direct.",
    modifier: Modifier = Modifier,
) {
    Surface(
        color = GoldAccent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = GoldAccent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = GoldSoft,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatMetricTile(
    label: String,
    value: String,
    accent: Color = GoldAccent,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NavySurfaceElevated.copy(alpha = 0.92f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        shadowElevation = 2.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent,
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.6.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ScreenTitleHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = TextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    color: Color = NavySurface,
    borderColor: Color = BorderSubtle.copy(alpha = 0.72f),
    content: @Composable () -> Unit,
) {
    Surface(
        color = color,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 4.dp,
        modifier = modifier,
        content = {
            Box(
                modifier = Modifier.background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.045f),
                            Color.Transparent,
                        )
                    )
                )
            ) {
                content()
            }
        },
    )
}
