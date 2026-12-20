package com.idealismo.watercube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.idealismo.watercube.core.Buff
import com.idealismo.watercube.core.Content
import com.idealismo.watercube.core.Direction
import kotlin.math.abs
import kotlin.math.max

@Composable
fun GameScreen(vm: WaterCubeViewModel) {
    val state = vm.state
    WaterBackground {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val buffReserve = if (state.buffs.isNotEmpty()) 11.dp else 0.dp
            val boardSide = minOf(maxWidth * 0.66f, maxHeight - 78.dp - buffReserve).coerceAtLeast(80.dp)
            Column(
                modifier = Modifier.fillMaxSize().padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                TopHud(vm)
                Spacer(Modifier.height(2.dp))
                if (state.buffs.isNotEmpty()) {
                    BuffRow(state.buffs)
                }
                BoardView(vm, Modifier.size(boardSide))
                Spacer(Modifier.height(3.dp))
                BottomBar(vm)
            }
        }
    }
}

@Composable
private fun TopHud(vm: WaterCubeViewModel) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .height(16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainer.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "得分 ${vm.state.score}",
            color = colors.onSurface,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Text(
            text = "最高 ${vm.best}",
            color = colors.onSurfaceVariant,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun BuffRow(buffs: List<Buff>) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.height(11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (buff in buffs.take(2)) {
            val steps = if (buff.movesLeft < 0) "∞" else "${buff.movesLeft}步"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.tertiaryContainer.copy(alpha = 0.85f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "×${if (buff.mult == buff.mult.toInt().toDouble()) buff.mult.toInt().toString() else buff.mult.toString()} $steps",
                    color = colors.onTertiaryContainer,
                    fontSize = 6.sp,
                    lineHeight = 7.sp,
                    maxLines = 1,
                )
            }
        }
        if (buffs.size > 2) {
            Text("+${buffs.size - 2}", color = colors.onSurfaceVariant, fontSize = 6.sp, lineHeight = 7.sp)
        }
    }
}

@Composable
private fun BottomBar(vm: WaterCubeViewModel) {
    Row(
        modifier = Modifier.height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MiniAction(
            label = "撤",
            description = "撤销一步",
            modifier = Modifier.width(22.dp).height(24.dp),
            enabled = vm.history.isNotEmpty() && !vm.busy,
            onClick = { vm.undo() },
        )
        MiniAction(
            label = "新",
            description = "新游戏",
            modifier = Modifier.width(22.dp).height(24.dp),
            enabled = !vm.busy,
            onClick = { vm.requestNewGame() },
        )
        MiniAction(
            label = "鉴",
            description = "打开图鉴",
            modifier = Modifier.width(22.dp).height(24.dp),
            enabled = !vm.busy,
            onClick = { vm.openCodex() },
        )
        MiniAction(
            label = if (vm.soundOn) "声" else "静",
            description = if (vm.soundOn) "音效开，点击关闭" else "音效关，点击开启",
            modifier = Modifier.width(22.dp).height(24.dp),
            onClick = { vm.toggleSound() },
        )
    }
}

@Composable
private fun BoardView(vm: WaterCubeViewModel, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val tiles = vm.boardTiles
    val density = LocalDensity.current
    val pad = 3.dp
    val gap = 2.dp
    val shape = RoundedCornerShape(16.dp)

    val shake = remember { Animatable(0f) }
    LaunchedEffect(vm.nudge) {
        if (vm.nudge > 0) {
            repeat(2) {
                shake.animateTo(4f, tween(35))
                shake.animateTo(-4f, tween(35))
            }
            shake.animateTo(0f, tween(35))
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val side = maxWidth
        val cell = (side - pad * 2 - gap * 3) / 4
        var drag by remember { mutableStateOf(Offset.Zero) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = with(density) { shake.value.dp.toPx() } }
                .clip(shape)
                .background(colors.surfaceContainer.copy(alpha = 0.70f))
                .border(BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)), shape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { drag = Offset.Zero },
                        onDragCancel = { drag = Offset.Zero },
                        onDragEnd = {
                            val total = drag
                            drag = Offset.Zero
                            val threshold = 10.dp.toPx()
                            if (max(abs(total.x), abs(total.y)) >= threshold) {
                                val dir = if (abs(total.x) > abs(total.y)) {
                                    if (total.x > 0) Direction.RIGHT else Direction.LEFT
                                } else {
                                    if (total.y > 0) Direction.DOWN else Direction.UP
                                }
                                vm.input(dir)
                            }
                        },
                    ) { change, amount ->
                        change.consume()
                        drag += amount
                    }
                },
        ) {
            // 格子底
            Canvas(Modifier.fillMaxSize()) {
                val padPx = pad.toPx()
                val gapPx = gap.toPx()
                val cellPx = cell.toPx()
                val radius = CornerRadius(cellPx * 0.22f, cellPx * 0.22f)
                val color = Color.White.copy(alpha = 0.07f)
                for (row in 0 until 4) {
                    for (col in 0 until 4) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(padPx + col * (cellPx + gapPx), padPx + row * (cellPx + gapPx)),
                            size = Size(cellPx, cellPx),
                            cornerRadius = radius,
                        )
                    }
                }
            }

            for (tile in tiles) {
                key(tile.id) {
                    BoardTileView(tile, cell, gap, pad)
                }
            }

            // 「妙」增益期间的爱心粒子
            val heartToken = vm.heartToken
            for (cellIndex in vm.heartCells) {
                key(cellIndex, heartToken) {
                    HeartBurst(cellIndex, heartToken, cell, gap, pad)
                }
            }
        }
    }
}

@Composable
private fun BoardTileView(tile: BoardTile, cell: Dp, gap: Dp, pad: Dp) {
    val col = tile.cell % 4
    val row = tile.cell / 4
    val x by androidx.compose.animation.core.animateDpAsState(
        targetValue = pad + (cell + gap) * col,
        animationSpec = tween(durationMillis = WaterCubeViewModel.SLIDE_MS.toInt(), easing = FastOutSlowInEasing),
        label = "tile-x",
    )
    val y by androidx.compose.animation.core.animateDpAsState(
        targetValue = pad + (cell + gap) * row,
        animationSpec = tween(durationMillis = WaterCubeViewModel.SLIDE_MS.toInt(), easing = FastOutSlowInEasing),
        label = "tile-y",
    )
    val scale = remember(tile.id) { Animatable(1f) }
    LaunchedEffect(tile.id, tile.justMerged, tile.justSpawned) {
        when {
            tile.justSpawned -> {
                scale.snapTo(0.35f)
                scale.animateTo(1f, tween(160))
            }
            tile.justMerged -> {
                scale.snapTo(1.16f)
                scale.animateTo(1f, tween(140))
            }
        }
    }
    TileFace(
        rank = tile.rank,
        variant = tile.variant,
        modifier = Modifier
            .offset(x = x, y = y)
            .size(cell)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    )
}

@Composable
private fun HeartBurst(cellIndex: Int, token: Int, cell: Dp, gap: Dp, pad: Dp) {
    val progress = remember(token) { Animatable(0f) }
    LaunchedEffect(token) {
        progress.animateTo(1f, tween(650, easing = LinearEasing))
    }
    val p = progress.value
    val col = cellIndex % 4
    val row = cellIndex / 4
    val x = pad + (cell + gap) * col + cell / 2 - 6.dp
    val y = pad + (cell + gap) * row + cell / 2 - 10.dp - 18.dp * p
    Box(modifier = Modifier.offset(x = x, y = y).size(12.dp), contentAlignment = Alignment.Center) {
        Text(
            text = "❤",
            color = WaterPalette.Pink.copy(alpha = (1f - p).coerceIn(0f, 1f)),
            fontSize = 8.sp,
            lineHeight = 9.sp,
        )
    }
}
