package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep

@DrawableRes
fun clubLogoResId(clubCode: String): Int? = when (clubCode.uppercase()) {
    "EST" -> R.drawable.ic_club_est
    "CA" -> R.drawable.ic_club_ca
    "ESS" -> R.drawable.ic_club_ess
    "OB" -> R.drawable.ic_club_ob
    "CAB" -> R.drawable.ic_club_cab
    "ST" -> R.drawable.ic_club_st
    "CSS" -> R.drawable.ic_club_css
    "JSO" -> R.drawable.ic_club_jso
    "USMO" -> R.drawable.ic_club_usmo
    "USBG" -> R.drawable.ic_club_usbg
    "ESZ" -> R.drawable.ic_club_esz
    "ESM" -> R.drawable.ic_club_esm
    "ASM" -> R.drawable.ic_club_asm
    "CSHL" -> R.drawable.ic_club_cshl
    "ESHS" -> R.drawable.ic_club_eshs
    "PSSE" -> R.drawable.ic_club_psse
    else -> null
}

fun clubCodeByName(clubName: String): String? {
    val norm = clubName.trim().lowercase()
    return when {
        norm.contains("espérance") && norm.contains("tunis") -> "EST"
        norm.contains("club africain") -> "CA"
        norm.contains("sahel") -> "ESS"
        norm.contains("béja") || norm.contains("beja") -> "OB"
        norm.contains("bizert") -> "CAB"
        norm.contains("stade tunisien") -> "ST"
        norm.contains("sfax") -> "CSS"
        norm.contains("omrane") -> "JSO"
        norm.contains("monastir") -> "USMo"
        norm.contains("ben guerdane") -> "USBG"
        norm.contains("zarzis") -> "ESZ"
        norm.contains("métlaoui") || norm.contains("metlaoui") -> "ESM"
        norm.contains("marsa") -> "ASM"
        norm.contains("hammam-lif") || norm.contains("hammam lif") -> "CSHL"
        norm.contains("hammam-sousse") || norm.contains("hammam sousse") -> "ESHS"
        norm.contains("sakiet") -> "PSSE"
        else -> null
    }
}

/**
 * Badge affichant le logo officiel de chacun des 16 clubs de Ligue 1 tunisienne.
 * - Utilise d'abord une URL distante (si fournie) via Coil avec repli automatique.
 * - Charge sinon la ressource locale officielle (hors-ligne, haute qualité, 0 latence).
 * - Affiche enfin un monogramme coloré de secours si aucun logo n'est disponible.
 */
@Composable
fun ClubLogoBadge(
    clubCode: String,
    primaryColorHex: Long = 0xFF29466D,
    secondaryColorHex: Long = 0xFFE5B94C,
    logoUrl: String? = null,
    size: Dp = 40.dp,
    highlightGold: Boolean = false,
    contentDescription: String = "Logo $clubCode",
    modifier: Modifier = Modifier,
) {
    val localResId = remember(clubCode) { clubLogoResId(clubCode) }
    val shape = RoundedCornerShape(size * 0.26f)
    val borderColor = if (highlightGold) GoldAccent else Color.White.copy(alpha = 0.24f)
    val padding = if (size >= 40.dp) 4.dp else 3.dp

    Surface(
        shape = shape,
        color = if (localResId != null || !logoUrl.isNullOrBlank()) {
            Color.White.copy(alpha = 0.94f)
        } else {
            Color(primaryColorHex)
        },
        border = BorderStroke(if (highlightGold) 2.dp else 1.dp, borderColor),
        modifier = modifier.size(size),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                !logoUrl.isNullOrBlank() -> {
                    val context = LocalContext.current
                    val fallbackPainter = localResId?.let { painterResource(it) }
                    val request = remember(context, logoUrl) {
                        ImageRequest.Builder(context)
                            .data(logoUrl)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = contentDescription,
                        placeholder = fallbackPainter,
                        error = fallbackPainter,
                        fallback = fallbackPainter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shape),
                    )
                }
                localResId != null -> {
                    Image(
                        painter = painterResource(localResId),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    val lum = Color(primaryColorHex).let {
                        0.299 * it.red + 0.587 * it.green + 0.114 * it.blue
                    }
                    Text(
                        text = clubCode.take(4),
                        color = if (lum > 0.62) NavyDeep else Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (clubCode.length >= 4) 8.5.sp else 10.sp,
                        ),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@DrawableRes
fun clubJerseyResId(clubCode: String): Int? = when (clubCode.trim().uppercase()) {
    "EST" -> R.drawable.ic_jersey_est
    "CA" -> R.drawable.ic_jersey_ca
    "ESS" -> R.drawable.ic_jersey_ess
    "OB" -> R.drawable.ic_jersey_ob
    "CAB" -> R.drawable.ic_jersey_cab
    "ST" -> R.drawable.ic_jersey_st
    "CSS" -> R.drawable.ic_jersey_css
    "JSO" -> R.drawable.ic_jersey_jso
    "USMO" -> R.drawable.ic_jersey_usmo
    "USBG" -> R.drawable.ic_jersey_usbg
    "ESZ" -> R.drawable.ic_jersey_esz
    "ESM" -> R.drawable.ic_jersey_esm
    "ASM" -> R.drawable.ic_jersey_asm
    "CSHL" -> R.drawable.ic_jersey_cshl
    "ESHS" -> R.drawable.ic_jersey_eshs
    "PSSE" -> R.drawable.ic_jersey_psse
    else -> null
}

/**
 * Maillot réaliste à fond transparent pour chacun des 16 clubs de Ligue 1 tunisienne.
 * Respecte strictement les proportions (64:76) via ContentScale.Fit sans découpe ni étirement.
 * En cas de club inconnu, dessine un maillot générique aux couleurs du club (jamais le logo).
 */
@Composable
fun ClubKitJerseyImage(
    clubCode: String,
    fallbackColorHex: Long,
    modifier: Modifier = Modifier,
    highlightGold: Boolean = false,
    contentDescription: String = "Maillot $clubCode",
) {
    val jerseyRes = remember(clubCode) { clubJerseyResId(clubCode) }
    val glowModifier = if (highlightGold) {
        modifier.background(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(GoldAccent.copy(alpha = 0.42f), Color.Transparent),
            ),
            shape = RoundedCornerShape(14.dp),
        )
    } else {
        modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = glowModifier,
    ) {
        if (jerseyRes != null) {
            Image(
                painter = painterResource(jerseyRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val baseColor = Color(fallbackColorHex)
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.34f, h * 0.08f)
                    quadraticTo(w * 0.50f, h * 0.16f, w * 0.66f, h * 0.08f)
                    lineTo(w * 0.80f, h * 0.14f)
                    lineTo(w * 0.96f, h * 0.36f)
                    lineTo(w * 0.80f, h * 0.46f)
                    lineTo(w * 0.74f, h * 0.35f)
                    lineTo(w * 0.76f, h * 0.92f)
                    lineTo(w * 0.24f, h * 0.92f)
                    lineTo(w * 0.26f, h * 0.35f)
                    lineTo(w * 0.20f, h * 0.46f)
                    lineTo(w * 0.04f, h * 0.36f)
                    lineTo(w * 0.20f, h * 0.14f)
                    close()
                }
                drawPath(path = path, color = baseColor)
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.55f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
    }
}

