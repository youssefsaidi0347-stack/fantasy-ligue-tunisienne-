package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.sp
import com.example.data.model.ClubStandingRow
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun Ligue1StandingsCard(
    standings: List<ClubStandingRow>,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NavySurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BorderSubtle.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ligue1_standings_table"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Table Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyDeep)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Text("#", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                Text("CLUB", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.weight(1f))
                Text("J", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                Text("V", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("N", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("D", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("DIFF", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                Text("PTS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
            }

            standings.forEachIndexed { index, row ->
                val zoneColor = when {
                    row.rank <= 2 -> SuccessGreen
                    row.rank == 3 -> GoldAccent
                    row.rank >= 15 -> ErrorRed
                    else -> Color.Transparent
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (index % 2 == 0) Color.Transparent else NavyDeep.copy(alpha = 0.25f))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("standing_row_${row.clubCode}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.width(24.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(zoneColor),
                        )
                        Text(
                            text = "${row.rank}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (row.rank <= 3) GoldAccent else TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        ClubLogoBadge(
                            clubCode = row.clubCode,
                            primaryColorHex = row.colorHex,
                            size = 24.dp,
                            contentDescription = "Logo ${row.clubName}",
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = row.clubName,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                            color = TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text("${row.played}", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                    Text("${row.won}", style = MaterialTheme.typography.labelSmall, color = TextWhite, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                    Text("${row.drawn}", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                    Text("${row.lost}", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                    val diffStr = if (row.goalDiff > 0) "+${row.goalDiff}" else "${row.goalDiff}"
                    Text(
                        text = diffStr,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = when {
                            row.goalDiff > 0 -> SuccessGreen
                            row.goalDiff < 0 -> ErrorRed
                            else -> TextMuted
                        },
                        modifier = Modifier.width(34.dp),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${row.points}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = GoldAccent,
                        modifier = Modifier.width(32.dp),
                        textAlign = TextAlign.Center,
                    )
                }
                if (index < standings.lastIndex) {
                    HorizontalDivider(color = BorderSubtle.copy(alpha = 0.35f))
                }
            }

            // Legend
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyDeep.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                LegendDot(SuccessGreen, "Top 2 (CAF CL)")
                LegendDot(GoldAccent, "3e (CAF CC)")
                LegendDot(ErrorRed, "15e-16e (Relég.)")
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
    }
}
