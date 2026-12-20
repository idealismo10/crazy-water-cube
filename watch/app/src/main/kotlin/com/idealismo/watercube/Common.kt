package com.idealismo.watercube

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

/** 水主题背景：纵向渐变 + 三团静态散景光斑（手表端不做持续动画，省电） */
@Composable
fun WaterBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.background, colors.surfaceContainerLow)))
            .drawBehind {
                val radius = size.minDimension * 0.42f
                drawCircle(WaterPalette.Accent.copy(alpha = 0.10f), radius, Offset(size.width * 0.85f, size.height * 0.12f))
                drawCircle(Color(0xFF14C8BE).copy(alpha = 0.08f), radius * 0.8f, Offset(size.width * 0.08f, size.height * 0.82f))
                drawCircle(WaterPalette.Gold.copy(alpha = 0.07f), radius * 0.6f, Offset(size.width * 0.15f, size.height * 0.15f))
            },
    ) {
        content()
    }
}

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val brush = if (primary) {
        Brush.linearGradient(listOf(Color(0xFF4CC2FF), Color(0xFF0C8CE9)))
    } else {
        Brush.linearGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainer))
    }
    val contentColor = if (primary) Color(0xFF03202F) else colors.onSurface
    Box(
        modifier = modifier
            .heightIn(min = 26.dp)
            .clip(shape)
            .background(brush, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = text }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

/** 底部/顶部栏用的小按钮（手表小圆屏，尺寸压到 26dp） */
@Composable
fun MiniAction(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(9.dp)
    val bg = if (primary) {
        Brush.linearGradient(listOf(Color(0xFF4CC2FF), Color(0xFF0C8CE9)))
    } else {
        Brush.linearGradient(listOf(colors.surfaceContainerHigh, colors.surfaceContainer))
    }
    val ink = if (primary) Color(0xFF03202F) else colors.onSurface
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = ink.copy(alpha = if (enabled) 1f else 0.35f),
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
