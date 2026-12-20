package com.idealismo.watercube

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberOverscrollEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

@Composable
fun DialogLayer(vm: WaterCubeViewModel) {
    val dialog = vm.dialog ?: return
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val focusRequester = remember { FocusRequester() }
    val overscroll = rememberOverscrollEffect()

    val primaryIndex = dialog.actions.indexOfFirst { it.primary }
    val primary = if (primaryIndex >= 0) dialog.actions[primaryIndex] else null
    val secondary = dialog.actions.filterIndexed { index, _ -> index != primaryIndex }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenScaffold(
            scrollState = columnState,
            edgeButton = {
                if (primary != null) {
                    EdgeButton(
                        onClick = { vm.onDialogAction(primary) },
                        modifier = Modifier.scrollable(
                            state = columnState,
                            orientation = Orientation.Vertical,
                            reverseDirection = true,
                            overscrollEffect = overscroll,
                        ),
                    ) {
                        Text(text = primary.label, style = typography.labelLarge)
                    }
                }
            },
        ) { contentPadding ->
            TransformingLazyColumn(
                state = columnState,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester),
                contentPadding = contentPadding,
                flingBehavior = TransformingLazyColumnDefaults.snapFlingBehavior(columnState),
                rotaryScrollableBehavior = RotaryScrollableDefaults.snapBehavior(columnState),
            ) {
                if (dialog.eyebrow.isNotEmpty()) {
                    item {
                        DialogTextCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec),
                            transformation = SurfaceTransformation(transformationSpec),
                        ) {
                            Text(
                                text = dialog.eyebrow,
                                color = colors.primary,
                                style = typography.labelSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    DialogTextCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(2.dp),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(
                            text = dialog.title,
                            color = colors.onBackground,
                            style = typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (dialog.text.isNotEmpty()) {
                    item {
                        DialogTextCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec),
                            transformation = SurfaceTransformation(transformationSpec),
                        ) {
                            Text(
                                text = dialog.text,
                                color = colors.onSurface.copy(alpha = 0.92f),
                                style = typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (dialog.stats.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                                .minimumVerticalContentPadding(2.dp),
                            colors = CardDefaults.cardColors(),
                            transformation = SurfaceTransformation(transformationSpec),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                for ((label, value) in dialog.stats) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = label,
                                            color = colors.onSurfaceVariant,
                                            style = typography.labelSmall,
                                        )
                                        Text(
                                            text = value,
                                            color = colors.onSurface,
                                            style = typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                when (val extra = dialog.extra) {
                    is DialogExtra.ExportCode -> {
                        item {
                            DialogTextCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec),
                                transformation = SurfaceTransformation(transformationSpec),
                            ) {
                                Text(
                                    text = "存档码已生成（${extra.code.length} 字符）。点按钮复制，或逐行抄录。",
                                    color = colors.onSurfaceVariant,
                                    style = typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        item {
                            PillButton(
                                text = "复制存档码",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec)
                                    .minimumVerticalContentPadding(4.dp),
                                primary = true,
                                onClick = { vm.copyToClipboard(extra.code) },
                            )
                        }
                        items(extra.code.chunked(44)) { line ->
                            DialogTextCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec),
                                transformation = SurfaceTransformation(transformationSpec),
                            ) {
                                Text(
                                    text = line,
                                    color = colors.onSurfaceVariant,
                                    style = typography.bodyExtraSmall,
                                    textAlign = TextAlign.Center,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    DialogExtra.ImportCode -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec),
                            ) {
                                ImportEditor(vm)
                            }
                        }
                    }

                    null -> Unit
                }

                items(secondary) { action ->
                    Card(
                        onClick = { vm.onDialogAction(action) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(2.dp),
                        colors = CardDefaults.cardColors(),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(
                            text = action.label,
                            color = colors.onSurface,
                            style = typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(dialog) {
        runCatching { focusRequester.requestFocus() }
    }
}

@Composable
private fun DialogTextCard(
    modifier: Modifier,
    transformation: SurfaceTransformation,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = colors.onBackground,
        ),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        transformation = transformation,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@Composable
private fun ImportEditor(vm: WaterCubeViewModel) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "把导出的存档码粘贴到下面（JWC1. 开头）。",
            color = colors.onSurfaceVariant,
            style = typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        BasicTextField(
            value = vm.importText,
            onValueChange = { vm.updateImportText(it) },
            textStyle = typography.bodySmall.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(colors.surfaceContainerHigh)
                .padding(8.dp),
        )
        val error = vm.importError
        if (error != null) {
            Text(
                text = error,
                color = colors.error,
                style = typography.bodyExtraSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                text = "从剪贴板粘贴",
                modifier = Modifier.weight(1.4f),
                onClick = { vm.pasteFromClipboard() },
            )
            PillButton(
                text = "导入",
                modifier = Modifier.weight(0.6f),
                primary = true,
                onClick = { vm.importSaveCode() },
            )
        }
    }
}
