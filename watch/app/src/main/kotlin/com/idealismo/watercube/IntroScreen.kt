package com.idealismo.watercube

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.idealismo.watercube.core.Content

@Composable
fun IntroScreen(vm: WaterCubeViewModel) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }

    WaterBackground {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester),
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 34.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("💧", fontSize = 20.sp, lineHeight = 22.sp)
                    Text(
                        text = "水主题 2048",
                        color = colors.primary,
                        fontSize = 7.sp,
                        lineHeight = 9.sp,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = Content.GAME_NAME,
                        color = colors.onBackground,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Text(
                    text = Content.GAME_TAGLINE,
                    color = colors.onSurfaceVariant,
                    fontSize = 8.sp,
                    lineHeight = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
            item {
                Text(
                    text = "合出 OLD FIVE 只是假通关——真正的结局，藏在词条之间。",
                    color = colors.onSurface,
                    fontSize = 8.sp,
                    lineHeight = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IntroStat("最高分", vm.introBest.toString())
                    IntroStat("已收录", "${vm.introCollected} 条")
                }
            }
            item {
                PillButton(
                    text = if (vm.introHasSave) "继续游戏" else "开始合成",
                    modifier = Modifier.width(132.dp),
                    primary = true,
                    onClick = { vm.enterGame() },
                )
            }
            item {
                PillButton(
                    text = "玩法说明",
                    modifier = Modifier.width(132.dp),
                    onClick = { vm.onGuideFromIntro() },
                )
            }
            item {
                PillButton(
                    text = "存档导入 / 导出",
                    modifier = Modifier.width(132.dp),
                    onClick = { vm.showSaveMenu() },
                )
            }
            item {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "滑动棋盘 · 旋转表圈 / 触控表圈滚动列表",
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = 6.5.sp,
                    lineHeight = 8.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
}

@Composable
private fun IntroStat(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = colors.onSurfaceVariant, fontSize = 6.5.sp, lineHeight = 8.sp)
        Text(value, color = colors.onSurface, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
    }
}
