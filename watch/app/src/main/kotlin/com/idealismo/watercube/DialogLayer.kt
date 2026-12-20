package com.idealismo.watercube

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

@Composable
fun DialogLayer(vm: WaterCubeViewModel) {
    val dialog = vm.dialog ?: return
    val colors = MaterialTheme.colorScheme
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }

    Box(Modifier.fillMaxSize()) {
        // 遮罩：既压暗棋盘，也吃掉落在空白处的触摸事件
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = 0.95f))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                },
        )

        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester),
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 34.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (dialog.eyebrow.isNotEmpty()) {
                item {
                    Text(
                        text = dialog.eyebrow,
                        color = colors.primary,
                        fontSize = 7.sp,
                        lineHeight = 9.sp,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item {
                Text(
                    text = dialog.title,
                    color = colors.onBackground,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
            if (dialog.text.isNotEmpty()) {
                item {
                    Text(
                        text = dialog.text,
                        color = colors.onSurface.copy(alpha = 0.9f),
                        fontSize = 8.5.sp,
                        lineHeight = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (dialog.stats.isNotEmpty()) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((label, value) in dialog.stats) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = label,
                                    color = colors.onSurfaceVariant,
                                    fontSize = 6.5.sp,
                                    lineHeight = 8.sp,
                                )
                                Text(
                                    text = value,
                                    color = colors.onSurface,
                                    fontSize = 9.5.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            when (val extra = dialog.extra) {
                is DialogExtra.ExportCode -> {
                    item {
                        Text(
                            text = "存档码已生成（${extra.code.length} 字符）。点按钮复制，或逐行抄录。",
                            color = colors.onSurfaceVariant,
                            fontSize = 7.sp,
                            lineHeight = 10.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    item {
                        PillButton(
                            text = "复制存档码",
                            modifier = Modifier.width(100.dp),
                            primary = true,
                            onClick = { vm.copyToClipboard(extra.code) },
                        )
                    }
                    items(extra.code.chunked(44)) { line ->
                        Text(
                            text = line,
                            color = colors.onSurfaceVariant,
                            fontSize = 6.5.sp,
                            lineHeight = 8.5.sp,
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                DialogExtra.ImportCode -> {
                    item { ImportEditor(vm) }
                }

                null -> Unit
            }

            items(dialog.actions) { action ->
                PillButton(
                    text = action.label,
                    modifier = Modifier.width(150.dp),
                    primary = action.primary,
                    onClick = { vm.onDialogAction(action) },
                )
            }
        }
    }

    LaunchedEffect(dialog) {
        runCatching { focusRequester.requestFocus() }
    }
}

@Composable
private fun ImportEditor(vm: WaterCubeViewModel) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "把导出的存档码粘贴到下面（JWC1. 开头）。",
            color = colors.onSurfaceVariant,
            fontSize = 7.sp,
            lineHeight = 10.sp,
            textAlign = TextAlign.Center,
        )
        BasicTextField(
            value = vm.importText,
            onValueChange = { vm.updateImportText(it) },
            textStyle = TextStyle(
                color = colors.onSurface,
                fontSize = 8.sp,
                lineHeight = 11.sp,
            ),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier
                .width(160.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceContainerHigh)
                .padding(6.dp),
        )
        val error = vm.importError
        if (error != null) {
            Text(
                text = error,
                color = colors.error,
                fontSize = 7.sp,
                lineHeight = 9.sp,
                textAlign = TextAlign.Center,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PillButton(
                text = "从剪贴板粘贴",
                modifier = Modifier.width(70.dp),
                onClick = { vm.pasteFromClipboard() },
            )
            PillButton(
                text = "导入",
                modifier = Modifier.width(50.dp),
                primary = true,
                onClick = { vm.importSaveCode() },
            )
        }
    }
}
