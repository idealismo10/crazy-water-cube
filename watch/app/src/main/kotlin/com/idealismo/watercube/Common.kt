package com.idealismo.watercube

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton

/** 水主题背景：纵向渐变 + 三团静态散景光斑（手表端不做持续动画，省电） */
@Composable
fun WaterBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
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

/** Material 3 主按钮 / 文字按钮的薄封装；用于弹层里的次要操作与紧凑场景。 */
@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (primary) {
        Button(onClick = onClick, modifier = modifier, enabled = enabled) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        TextButton(onClick = onClick, modifier = modifier, enabled = enabled) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 游戏界面用的紧凑圆形图标按钮（28dp）：Material 3 的填充色 + 按压弹簧缩放。
 * 标准 IconButton 是 52dp，四个放不下圆屏底部，所以这里用同样的色板与 expressive 动效自绘。
 */
@Composable
fun IconAction(
    painter: Painter,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.86f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "icon-press",
    )
    Box(
        modifier = modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                if (enabled) colors.surfaceContainerHigh else colors.surfaceContainerLow,
                CircleShape,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(16.dp),
        )
    }
}
