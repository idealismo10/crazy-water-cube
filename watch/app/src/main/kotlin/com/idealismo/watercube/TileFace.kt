package com.idealismo.watercube

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Text
import com.idealismo.watercube.core.CodexEntry
import com.idealismo.watercube.core.Content
import com.idealismo.watercube.core.entryById
import com.idealismo.watercube.core.huesOf
import com.idealismo.watercube.core.specialProduct

/** 方块配色：普通等级用网页版 CSS 的 tint/hi 色；词条用 hue/hue2 生成低饱和水彩渐变。 */
private data class TilePaint(
    val colors: List<Color>,
    val ink: Color,
    val border: Color,
)

private fun paintFor(rank: Int, variant: String?): TilePaint {
    val config = Content.DEFAULT_CONFIG
    val tier = Content.TIERS.getOrNull(rank)
    if (tier != null) {
        return when (rank) {
            0 -> TilePaint(listOf(Color(0xFFE4ECF8), Color(0xFFCCD9F0)), Color(0xFF0F192D), Color.White.copy(alpha = 0.55f))
            1 -> TilePaint(listOf(Color(0xFFD6E6FF), Color(0xFFF0F6FF)), Color(0xFF143478), Color.White.copy(alpha = 0.6f))
            2 -> TilePaint(listOf(Color(0xFFC2F2F6), Color(0xFFEFFEFF)), Color(0xFF06525E), Color.White.copy(alpha = 0.6f))
            3 -> TilePaint(listOf(Color(0xFFD6CCFF), Color(0xFFF4F0FF)), Color(0xFF341E8C), Color.White.copy(alpha = 0.6f))
            else -> TilePaint(
                listOf(Color(0xFFFFF7DE), Color(0xFFFFD98A), Color(0xFFFFC6E2), Color(0xFFC9F2E8), Color(0xFFFFF3C6)),
                Color(0xFF422604),
                Color.White.copy(alpha = 0.8f),
            )
        }
    }
    val entry = entryById(config, variant ?: "")
    val special = specialProduct(variant)
    val isMyth = rank == config.mythRank || entry?.rarity == "myth"
    if (isMyth || entry?.mythic == true) {
        return TilePaint(
            listOf(Color(0xFFFFF7DE), Color(0xFFFFD98A), Color(0xFFFFC6E2), Color(0xFFC9F2E8), Color(0xFFFFF3C6)),
            Color(0xFF422604),
            Color(0xFFC1903F),
        )
    }
    val (hue, hue2) = huesOf(entry, Content.CODEX_ENTRIES, variant ?: "")
    val rarity = when {
        special != null -> "legend"
        entry != null -> entry.rarity
        else -> "legend"
    }
    val sat = if (rarity == "rare") 0.50f else 0.46f
    val lightA = if (rarity == "rare") 0.84f else 0.86f
    val lightB = if (rarity == "rare") 0.73f else 0.75f
    val border = Content.RARITIES[rarity]?.let { Color(android.graphics.Color.parseColor(it.color)) } ?: Color.White
    return TilePaint(
        listOf(Color.hsl(hue.toFloat(), sat, lightA), Color.hsl(hue2.toFloat(), sat, lightB)),
        Color(0xFF28303C),
        border,
    )
}

private fun labelOf(entry: CodexEntry?): String = entry?.tileName ?: entry?.name ?: "?"

@Composable
fun TileFace(
    rank: Int,
    variant: String?,
    modifier: Modifier = Modifier,
    showRarity: Boolean = false,
    showRecipe: Boolean = true,
) {
    val config = Content.DEFAULT_CONFIG
    val tier = Content.TIERS.getOrNull(rank)
    val entry = if (tier == null) entryById(config, variant ?: "") else null
    val special = specialProduct(variant)
    val paint = paintFor(rank, variant)
    val shape = RoundedCornerShape(percent = 24)

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Brush.linearGradient(paint.colors))
                .border(BorderStroke(1.dp, paint.border.copy(alpha = 0.75f)), shape),
            contentAlignment = Alignment.Center,
        ) {
            val label: String
            val fontSize: Float
            val lineHeight: Float
            if (tier != null) {
                label = tier.label + (tier.sup ?: "")
                fontSize = side.value * when {
                    tier.label.contains(' ') -> 0.19f
                    label.length >= 4 -> 0.22f
                    label.length == 3 -> 0.27f
                    else -> 0.33f
                }
                lineHeight = side.value * if (tier.label.contains(' ')) 0.21f else 0.19f
            } else {
                label = labelOf(entry)
                fontSize = side.value * when {
                    label.length <= 2 -> 0.29f
                    label.length == 3 -> 0.23f
                    else -> 0.21f
                }
                lineHeight = side.value * 0.21f
            }
            val isTierSpace = tier != null && label.contains(' ')
            val isLongCodex = tier == null && label.length >= 4
            val text = when {
                isTierSpace -> label.replace(" ", "\n")
                isLongCodex -> label.chunked(2).joinToString("\n")
                else -> label
            }
            val ringModifier = if (entry?.ring == true) {
                Modifier.border(BorderStroke(1.dp, paint.ink.copy(alpha = 0.65f)), CircleShape).padding(1.dp)
            } else {
                Modifier
            }
            Text(
                text = text,
                modifier = ringModifier,
                color = paint.ink,
                fontSize = fontSize.sp,
                lineHeight = lineHeight.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = when {
                    isTierSpace -> 2
                    isLongCodex -> (label.length + 1) / 2
                    else -> 1
                },
            )
            val recipe = entry?.recipe
            if (recipe != null && showRecipe && fontSize > 0f) {
                Text(
                    text = recipe,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp),
                    color = paint.ink.copy(alpha = 0.66f),
                    fontSize = (side.value * 0.16f).sp,
                    lineHeight = (side.value * 0.16f).sp,
                    maxLines = 1,
                )
            }
            if (showRarity && tier == null) {
                val chip = when {
                    special != null -> "特"
                    else -> Content.RARITIES[entry?.rarity ?: "legend"]?.short ?: "稀"
                }
                Text(
                    text = chip,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 2.dp),
                    color = paint.ink.copy(alpha = 0.62f),
                    fontSize = (side.value * 0.15f).sp,
                    lineHeight = (side.value * 0.15f).sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun MysteryTile(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .wrapContentSize(Alignment.Center)
            .clip(RoundedCornerShape(percent = 24))
            .background(Brush.linearGradient(listOf(Color(0xFF284B60), Color(0xFF173447))))
            .border(1.dp, Color(0x6687B8D8), RoundedCornerShape(percent = 24)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "?",
            color = Color(0xFFCDEBFF),
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
