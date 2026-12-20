package com.idealismo.watercube

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.LinearProgressIndicator
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton
import androidx.wear.compose.material3.TextToggleButton
import androidx.wear.compose.material3.TextToggleButtonDefaults
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.idealismo.watercube.core.TileMatcher
import com.idealismo.watercube.core.allEntries
import com.idealismo.watercube.core.entryById
import com.idealismo.watercube.core.loreOf
import com.idealismo.watercube.core.Content

private data class Mini(val rank: Int, val variant: String? = null)

private sealed interface CodexRow {
    data class Progress(val text: String, val fraction: Float, val complete: Boolean) : CodexRow
    data class Note(val text: String, val accent: Boolean = false) : CodexRow
    data class Chain(
        val left: List<Mini>,
        val between: String,
        val after: String?,
        val target: Mini?,
        val name: String,
    ) : CodexRow

    data class Card(val entryId: String, val count: Int) : CodexRow
    data class Mystery(val text: String) : CodexRow
}

@Composable
fun CodexScreen(vm: WaterCubeViewModel) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val counts = vm.codexCounts.toMap()
    val collected = vm.collectedCount()
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val focusRequester = remember { FocusRequester() }
    val chainRows = remember(counts) { buildChainRows(counts) }
    val codexRows = remember(counts) { buildCodexRows(counts) }

    Box(Modifier.fillMaxSize()) {
        WaterBackground()
        ScreenScaffold(
            scrollState = columnState,
            timeText = { TimeText() },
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
                item {
                    ListHeader(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = { vm.closeCodex() },
                                shapes = IconButtonDefaults.animatedShapes(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_back),
                                    contentDescription = "返回棋盘",
                                )
                            }
                            Text(
                                text = "图鉴",
                                color = colors.onBackground,
                                style = typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                item {
                    ButtonGroup(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(4.dp),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        TextToggleButton(
                            checked = vm.codexTab == CodexTab.CHAIN,
                            onCheckedChange = { vm.selectCodexTab(CodexTab.CHAIN) },
                            modifier = Modifier.weight(1f),
                            shapes = TextToggleButtonDefaults.animatedShapes(),
                        ) {
                            Text(text = "合成链", style = typography.labelLarge)
                        }
                        TextToggleButton(
                            checked = vm.codexTab == CodexTab.CODEX,
                            onCheckedChange = { vm.selectCodexTab(CodexTab.CODEX) },
                            modifier = Modifier.weight(1f),
                            shapes = TextToggleButtonDefaults.animatedShapes(),
                        ) {
                            Text(
                                text = if (collected > 0) "词条 $collected" else "词条",
                                style = typography.labelLarge,
                            )
                        }
                    }
                }

                val rows = if (vm.codexTab == CodexTab.CHAIN) chainRows else codexRows
                items(rows) { row ->
                    CodexRowView(
                        row = row,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(2.dp),
                        transformation = SurfaceTransformation(transformationSpec),
                    )
                }

                item {
                    ButtonGroup(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(6.dp),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        TextButton(
                            onClick = { vm.showAbout() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = "关于", style = typography.labelLarge)
                        }
                        TextButton(
                            onClick = { vm.showSaveMenu() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = "存档", style = typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
}

@Composable
private fun CodexRowView(
    row: CodexRow,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    when (row) {
        is CodexRow.Progress -> ProgressCard(row, modifier, transformation)
        is CodexRow.Note -> NoteCard(row, modifier, transformation)
        is CodexRow.Chain -> ChainCard(row, modifier, transformation)
        is CodexRow.Card -> EntryCard(row.entryId, row.count, modifier, transformation)
        is CodexRow.Mystery -> MysteryCard(row.text, modifier, transformation)
    }
}

@Composable
private fun ProgressCard(
    row: CodexRow.Progress,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(),
        transformation = transformation,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = row.text,
                    color = colors.onSurface,
                    style = typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (row.complete) {
                    Text(
                        text = "✦ 集齐",
                        color = WaterPalette.Gold,
                        style = typography.labelSmall,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { row.fraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            )
        }
    }
}

@Composable
private fun NoteCard(
    row: CodexRow.Note,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = if (row.accent) colors.primary else colors.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        transformation = transformation,
    ) {
        Text(
            text = row.text,
            color = if (row.accent) colors.primary else colors.onSurfaceVariant,
            style = if (row.accent) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ChainCard(
    row: CodexRow.Chain,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        transformation = transformation,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            row.left.forEachIndexed { index, mini ->
                if (index > 0) {
                    Text(
                        text = row.between,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                TileFace(
                    rank = mini.rank,
                    variant = mini.variant,
                    modifier = Modifier.size(26.dp),
                    showRecipe = false,
                )
            }
            if (row.after != null) {
                Text(
                    text = row.after,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(
                text = "→",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            if (row.target != null) {
                TileFace(
                    rank = row.target.rank,
                    variant = row.target.variant,
                    modifier = Modifier.size(26.dp),
                    showRecipe = false,
                )
            } else {
                MysteryTile(26.dp, Modifier.size(26.dp))
            }
            Text(
                text = row.name,
                modifier = Modifier.weight(1f),
                color = colors.onSurface,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun EntryCard(
    entryId: String,
    count: Int,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    val config = Content.DEFAULT_CONFIG
    val entry = entryById(config, entryId) ?: return
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val rank = if (entry.rarity == "myth") config.mythRank else config.codexRank
    val rarity = Content.RARITIES[entry.rarity]
    val rarityColor = rarity?.let {
        runCatching { Color(android.graphics.Color.parseColor(it.color)) }.getOrDefault(WaterPalette.Gold)
    } ?: colors.onSurfaceVariant
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        transformation = transformation,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TileFace(
                rank = rank,
                variant = entry.id,
                modifier = Modifier.size(34.dp),
                showRecipe = false,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = entry.name,
                        color = colors.onSurface,
                        style = typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (count > 1) {
                        Text(
                            text = "×$count",
                            color = colors.onSurfaceVariant,
                            style = typography.labelSmall,
                        )
                    }
                }
                Text(
                    text = if (entry.kind == "special") "特殊合成" else (rarity?.label ?: entry.rarity),
                    color = rarityColor,
                    style = typography.labelSmall,
                )
            }
        }
        val lore = loreOf(entry.id)
        if (lore.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = lore,
                color = colors.onSurface.copy(alpha = 0.9f),
                style = typography.bodySmall,
            )
        }
    }
}

@Composable
private fun MysteryCard(
    text: String,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        transformation = transformation,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "？",
                color = colors.onSurface.copy(alpha = 0.5f),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = text,
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* 行数据：和网页版 sheet.ts 的悬念规则保持一致                          */
/* ------------------------------------------------------------------ */

private fun toMini(matcher: TileMatcher): Mini = when (matcher) {
    is TileMatcher.Rank -> Mini(matcher.rank)
    is TileMatcher.Variant -> Mini(Content.DEFAULT_CONFIG.codexRank, matcher.variant)
}

private fun buildChainRows(counts: Map<String, Int>): List<CodexRow> {
    val config = Content.DEFAULT_CONFIG
    val rows = mutableListOf<CodexRow>()
    val tiers = config.tiers
    val top = tiers.last()
    val mythUnlocked = (counts["ji-ying-ying"] ?: 0) > 0
    var sub = "两枚同级相碰，合成下一级。${top.name} 之后没有固定名字了——每次合成都随机抽一条词条，收进图鉴。稀有度只影响出现概率，任意两条词条都能合。"
    if (mythUnlocked && !config.codex?.myths.isNullOrEmpty()) {
        sub += "传奇是当前最高的等级，只能由两枚记赢赢相撞召来。"
    }
    rows.add(CodexRow.Note(sub))

    for (rank in 0 until tiers.size - 1) {
        rows.add(
            CodexRow.Chain(
                left = listOf(Mini(rank)),
                between = "",
                after = "×2",
                target = Mini(rank + 1),
                name = tiers[rank + 1].name,
            ),
        )
    }
    rows.add(
        CodexRow.Chain(
            left = listOf(Mini(tiers.size - 1)),
            between = "",
            after = "×2",
            target = null,
            name = if (config.codex == null) "${top.name} · 终点" else "随机词条 · 图鉴收录",
        ),
    )

    val codex = config.codex ?: return rows
    rows.add(CodexRow.Note("特殊配方 · 相撞即合 · 产物首次触发前打码", accent = true))
    for (recipe in Content.RECIPES) {
        val product = Content.PRODUCTS[recipe.product] ?: continue
        val known = (counts[product.entry.id] ?: 0) > 0
        if (product.trueWin && !known) continue
        if (product.revealAfter != null && (counts[product.revealAfter] ?: 0) == 0) continue
        val buffText = if (product.buff.moves < 0) "永久" else "${product.buff.moves}步"
        val name = if (known) {
            "${product.entry.name} · ×${product.buff.mult.toInt()}/$buffText${if (product.trueWin) " · 真通关" else ""}"
        } else {
            "？？？ · 特殊合成"
        }
        rows.add(
            CodexRow.Chain(
                left = listOf(toMini(recipe.a), toMini(recipe.b)),
                between = "+",
                after = null,
                target = if (known) Mini(config.codexRank, product.entry.id) else null,
                name = name,
            ),
        )
    }

    if (mythUnlocked && codex.myths.isNotEmpty()) {
        rows.add(CodexRow.Note("传奇 · 相撞即合 · 产物随机", accent = true))
        val knownMyth = codex.myths.firstOrNull { (counts[it.id] ?: 0) > 0 }
        for (recipe in Content.MYTH_RECIPES) {
            if ((counts[recipe.revealAfter] ?: 0) == 0) continue
            rows.add(
                CodexRow.Chain(
                    left = listOf(toMini(recipe.a)),
                    between = "",
                    after = "×2",
                    target = knownMyth?.let { Mini(config.mythRank, it.id) },
                    name = "传奇词条 · 随机抽取 · +${codex.mythPoints}",
                ),
            )
        }
        rows.add(CodexRow.Note("两枚传奇相撞，也会再召来一位传奇。"))
    }
    return rows
}

private fun buildCodexRows(counts: Map<String, Int>): List<CodexRow> {
    val config = Content.DEFAULT_CONFIG
    val rows = mutableListOf<CodexRow>()
    val entries = allEntries(config)
    val total = entries.size
    val got = entries.count { (counts[it.id] ?: 0) > 0 }
    val complete = got >= total
    val progressText = when {
        complete -> "全部收录 · 共 $total 条"
        got == 0 -> "图鉴还是空白的"
        else -> "已收录 $got 条"
    }
    rows.add(CodexRow.Progress(progressText, if (total > 0) got.toFloat() / total else 0f, complete))

    val normal = entries.filter { it.rarity != "myth" }
    val myths = entries.filter { it.rarity == "myth" }
    val normalCollected = normal.filter { (counts[it.id] ?: 0) > 0 }
    for (entry in normalCollected) {
        rows.add(CodexRow.Card(entry.id, counts[entry.id] ?: 0))
    }
    if (normalCollected.size < normal.size) {
        rows.add(CodexRow.Mystery("还没收录的词条，继续合成才能揭开"))
    }

    if (myths.isNotEmpty()) {
        val mythCollected = myths.filter { (counts[it.id] ?: 0) > 0 }
        rows.add(CodexRow.Note("传奇 · 最高等级", accent = true))
        rows.add(
            CodexRow.Note(
                if (mythCollected.isNotEmpty()) "已现世 ${mythCollected.size} 位" else "藏得最深，尚未现世",
            ),
        )
        if (mythCollected.isNotEmpty()) {
            for (entry in mythCollected) {
                rows.add(CodexRow.Card(entry.id, counts[entry.id] ?: 0))
            }
        } else {
            rows.add(CodexRow.Mystery("传奇藏得最深，继续探索才有机会见到"))
        }
    }

    if (complete) {
        rows.add(CodexRow.Note("未完待续", accent = true))
        rows.add(CodexRow.Note("新的词条还在路上，先把这一页收好"))
    }
    return rows
}
