package com.idealismo.watercube.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

data class Tile(val id: Int, val rank: Int, val variant: String? = null)

data class GameState(
    val cells: List<Tile?>,
    val score: Int,
    val moves: Int,
    val nextId: Int,
    val won: Boolean,
    val trueWon: Boolean,
    val buffs: List<Buff>,
    val over: Boolean,
)

data class Slide(val id: Int, val rank: Int, val from: Int, val to: Int)

data class Merge(
    val sources: List<Int>,
    val targetId: Int,
    val rank: Int,
    val cell: Int,
    val gained: Int,
    val variant: String? = null,
)

data class Spawn(val id: Int, val rank: Int, val cell: Int)

data class CodexDraw(val entryId: String, val name: String, val cell: Int)

data class MoveResult(
    val moved: Boolean,
    val state: GameState,
    val slides: List<Slide>,
    val merges: List<Merge>,
    val spawn: Spawn?,
    val scoreGain: Int,
    val justWon: Boolean,
    val justTrueWon: Boolean,
    val codexDraws: List<CodexDraw>,
)

/* ------------------------------------------------------------------ */
/* 配置派生                                                            */
/* ------------------------------------------------------------------ */

internal fun canMergeRank(config: GameConfig, rank: Int): Boolean {
    if (rank < 0) return false
    if (rank + 1 < config.tiers.size) return true
    if (rank == config.tiers.size - 1) return config.codex != null
    if (rank == config.codexRank) return config.codex != null
    return isMythRank(config, rank)
}

internal fun mergedRankOf(config: GameConfig, rank: Int): Int {
    if (isMythRank(config, rank)) return config.mythRank
    return if (rank >= config.tiers.size - 1) config.codexRank else rank + 1
}

internal fun pointsForRank(config: GameConfig, rank: Int): Int {
    if (isMythRank(config, rank)) return config.codex?.mythPoints ?: 512
    if (rank == config.codexRank) return config.codex?.points ?: 0
    return config.tiers.getOrNull(rank)?.points ?: 0
}

/* ------------------------------------------------------------------ */
/* 增益                                                                */
/* ------------------------------------------------------------------ */

internal fun buffMultiplier(buffs: List<Buff>): Double {
    var mult = 1.0
    for (buff in buffs) if (buff.mult > 0) mult *= buff.mult
    return mult
}

internal fun tickBuffs(buffs: List<Buff>): List<Buff> {
    val out = ArrayList<Buff>(buffs.size)
    for (buff in buffs) {
        if (buff.movesLeft < 0) {
            out.add(buff.copy())
        } else if (buff.movesLeft > 1) {
            out.add(buff.copy(movesLeft = buff.movesLeft - 1))
        }
    }
    return out
}

internal fun cloneBuffs(buffs: List<Buff>): List<Buff> = buffs.map { it.copy() }

/* ------------------------------------------------------------------ */
/* 配对判定                                                            */
/* ------------------------------------------------------------------ */

internal sealed interface PairResult {
    data class Special(val product: SpecialProduct) : PairResult
    object Myth : PairResult
    object Codex : PairResult
    data class Rank(val rank: Int) : PairResult
}

internal fun matches(matcher: TileMatcher, tile: Tile): Boolean = when (matcher) {
    is TileMatcher.Variant -> tile.variant == matcher.variant
    is TileMatcher.Rank -> tile.rank == matcher.rank && tile.variant == null
}

private fun matchRecipe(a: Tile, b: Tile): SpecialProduct? {
    for (recipe in Content.RECIPES) {
        if (
            (matches(recipe.a, a) && matches(recipe.b, b)) ||
            (matches(recipe.a, b) && matches(recipe.b, a))
        ) {
            return Content.PRODUCTS[recipe.product]
        }
    }
    return null
}

private fun matchMythRecipe(a: Tile, b: Tile): MythRecipe? {
    for (recipe in Content.MYTH_RECIPES) {
        if (
            (matches(recipe.a, a) && matches(recipe.b, b)) ||
            (matches(recipe.a, b) && matches(recipe.b, a))
        ) {
            return recipe
        }
    }
    return null
}

/** 记赢赢的词条 id（真通关产物，v4.1.0 规则三的主角） */
private const val JI_YING_YING = "ji-ying-ying"
/** 「记赢赢 + 会成」的产物 id：规则三里唯一放行的例外（B 方案） */
private const val JI_HUI_CHENG = "ji-hui-cheng"

internal fun pairResult(config: GameConfig, a: Tile, b: Tile): PairResult? {
    // 记赢赢 × 记赢赢 → 随机传奇（v3.0，优先于一切普通判定；未配置传奇池的自定义配置不启用）
    if ((config.codex?.myths?.size ?: 0) > 0 && matchMythRecipe(a, b) != null) return PairResult.Myth
    val product = matchRecipe(a, b)
    // v4.1.0 规则三：记赢赢只认记赢赢（上面已接住）和「会成」（→ 记会成，B 例外）；
    // 与其它任何方块（含普通词条）相撞都不合成。判负会因此提前，这是预期效果。
    if (a.variant == JI_YING_YING || b.variant == JI_YING_YING) {
        return if (product != null && product.entry.id == JI_HUI_CHENG) PairResult.Special(product) else null
    }
    if (product != null) return PairResult.Special(product)
    if (a.rank != b.rank || !canMergeRank(config, a.rank)) return null
    val rank = mergedRankOf(config, a.rank)
    if (isMythRank(config, rank)) return PairResult.Myth
    return if (isCodexRank(config, rank)) PairResult.Codex else PairResult.Rank(rank)
}

/* ------------------------------------------------------------------ */
/* 随机与生成                                                          */
/* ------------------------------------------------------------------ */

internal fun drawCodexEntry(
    entries: List<CodexEntry>,
    rng: Rng,
    weightOfEntry: (CodexEntry) -> Double = ::baseWeightOf,
): CodexEntry {
    if (entries.isEmpty()) throw IllegalStateException("词条池为空")
    var total = 0.0
    for (entry in entries) total += weightOfEntry(entry)
    var roll = min(max(rng(), 0.0), 0.999999999) * total
    for (entry in entries) {
        roll -= weightOfEntry(entry)
        if (roll < 0) return entry
    }
    return entries.last()
}

internal fun clamp01(value: Double): Double {
    if (!value.isFinite()) return 0.0
    if (value <= 0) return 0.0
    if (value >= 1) return 0.999999999
    return value
}

internal fun pickSpawnRank(config: GameConfig, rng: Rng): Int {
    val rules = config.spawn
    if (rules.isEmpty()) return 0
    var total = 0.0
    for (rule in rules) total += rule.weight
    var roll = clamp01(rng()) * total
    for (rule in rules) {
        roll -= rule.weight
        if (roll < 0) return rule.rank
    }
    return rules.last().rank
}

private fun emptyCells(cells: List<Tile?>): List<Int> {
    val out = ArrayList<Int>()
    for (i in cells.indices) if (cells[i] == null) out.add(i)
    return out
}

/** 随机挑一个空格放上新方块；返回生成信息与更新后的 nextId */
private fun spawnRandom(
    cells: MutableList<Tile?>,
    nextId: Int,
    config: GameConfig,
    rng: Rng,
): Pair<Spawn?, Int> {
    val empties = emptyCells(cells)
    if (empties.isEmpty()) return null to nextId
    val cell = empties[floor(clamp01(rng()) * empties.size).toInt()]
    val rank = pickSpawnRank(config, rng)
    val tile = Tile(id = nextId, rank = rank)
    cells[cell] = tile
    return Spawn(id = tile.id, rank = tile.rank, cell = cell) to (nextId + 1)
}

/**
 * v4.1.0 规则二：棋盘上「等着配对」的词条，它的伙伴如果在随机抽取池里就加权。
 * 只认两件事：等着配对的必须是词条方块（含特殊产物），等级方块不参与；
 * 伙伴必须是随机抽取池里的词条，等级方块与隐藏产物不在池子里、不加权。
 */
fun wantedPartners(config: GameConfig, state: GameState): Set<String> {
    val wanted = LinkedHashSet<String>()
    val pool = config.codex?.entries
    if (pool.isNullOrEmpty()) return wanted
    val inPool = pool.mapTo(HashSet()) { it.id }
    for (tile in state.cells) {
        if (tile == null || tile.variant == null) continue
        for (recipe in Content.RECIPES) {
            val other = when {
                matches(recipe.a, tile) -> recipe.b
                matches(recipe.b, tile) -> recipe.a
                else -> null
            } ?: continue
            if (other is TileMatcher.Variant && other.variant in inPool) wanted.add(other.variant)
        }
    }
    return wanted
}

/** 随机词条抽取：v4.1.0 起按「已收录降权 + 伙伴加权」后的动态权重抽 */
private fun drawEntry(
    config: GameConfig,
    rng: Rng,
    collected: Set<String>,
    wanted: Set<String>,
): CodexEntry {
    val entries = config.codex?.entries ?: emptyList()
    // 图鉴全收录时所有条目同乘系数等于没变，直接跳过（省浮点误差）
    val allCollected = entries.isNotEmpty() && entries.all { it.id in collected }
    val known = if (allCollected) emptySet() else collected
    return drawCodexEntry(entries, rng) { weightOf(it, known, wanted) }
}

private fun drawMythEntry(config: GameConfig, rng: Rng): CodexEntry {
    val entries = mythEntries(config)
    if (entries.isEmpty()) throw IllegalStateException("传奇池为空")
    return drawCodexEntry(entries, rng)
}

/* ------------------------------------------------------------------ */
/* 棋盘格线                                                            */
/* ------------------------------------------------------------------ */

internal fun linesFor(size: Int, dir: Direction): List<List<Int>> {
    val rowsFirst = dir == Direction.LEFT || dir == Direction.RIGHT
    val forward = dir == Direction.LEFT || dir == Direction.UP
    val lines = ArrayList<List<Int>>(size)
    for (a in 0 until size) {
        val line = ArrayList<Int>(size)
        for (b in 0 until size) {
            val step = if (forward) b else size - 1 - b
            val row = if (rowsFirst) a else step
            val col = if (rowsFirst) step else a
            line.add(row * size + col)
        }
        lines.add(line)
    }
    return lines
}

/* ------------------------------------------------------------------ */
/* 开局 / 移动 / 判负                                                  */
/* ------------------------------------------------------------------ */

fun createGame(config: GameConfig = Content.DEFAULT_CONFIG, rng: Rng = Math::random): GameState {
    val cells = MutableList<Tile?>(config.size * config.size) { null }
    var nextId = 1
    repeat(2) {
        val spawned = spawnRandom(cells, nextId, config, rng)
        nextId = spawned.second
    }
    val state = GameState(
        cells = cells.toList(),
        score = 0,
        moves = 0,
        nextId = nextId,
        won = false,
        trueWon = false,
        buffs = emptyList(),
        over = false,
    )
    return state.copy(over = !canMove(state, config))
}

private class Entry(
    val tile: Tile,
    var merge: Merge?,
    val srcIds: List<Int>,
    val srcRanks: List<Int>,
    val from: List<Int>,
)

fun move(
    state: GameState,
    dir: Direction,
    config: GameConfig = Content.DEFAULT_CONFIG,
    rng: Rng = Math::random,
    collected: Set<String> = emptySet(),
): MoveResult {
    val noop = MoveResult(
        moved = false,
        state = state,
        slides = emptyList(),
        merges = emptyList(),
        spawn = null,
        scoreGain = 0,
        justWon = false,
        justTrueWon = false,
        codexDraws = emptyList(),
    )
    if (state.over) return noop

    val cells = state.cells.toMutableList()
    val slides = ArrayList<Slide>()
    val merges = ArrayList<Merge>()
    val codexDraws = ArrayList<CodexDraw>()
    val newBuffs = ArrayList<Buff>()
    var nextId = state.nextId
    var scoreGain = 0
    var justTrueWon = false
    val mult = buffMultiplier(state.buffs)
    // v4.1.0 规则一 / 规则二：按移动开始时的图鉴与棋盘算抽取权重
    val wanted = wantedPartners(config, state)

    for (line in linesFor(config.size, dir)) {
        val entries = ArrayList<Entry>()
        val packed = ArrayList<Pair<Tile, Int>>()
        for (cell in line) {
            val tile = cells[cell]
            if (tile != null) packed.add(tile to cell)
        }

        var i = 0
        while (i < packed.size) {
            val firstTile = packed[i].first
            val firstFrom = packed[i].second
            val second = if (i + 1 < packed.size) packed[i + 1] else null
            val pair = if (second != null) pairResult(config, firstTile, second.first) else null
            if (second != null && pair != null) {
                val targetId = nextId
                nextId += 1
                val resultTile: Tile
                val gained: Int
                when (pair) {
                    is PairResult.Special -> {
                        val product = pair.product
                        resultTile = Tile(targetId, config.codexRank, product.entry.id)
                        gained = Math.round(product.points * mult).toInt()
                        newBuffs.add(
                            Buff(
                                id = product.buff.id,
                                label = product.buff.label,
                                mult = product.buff.mult,
                                movesLeft = product.buff.moves,
                            )
                        )
                        if (product.trueWin && !state.trueWon) justTrueWon = true
                    }
                    PairResult.Myth -> {
                        val entry = drawMythEntry(config, rng)
                        resultTile = Tile(targetId, config.mythRank, entry.id)
                        gained = Math.round(pointsForRank(config, config.mythRank) * mult).toInt()
                    }
                    PairResult.Codex -> {
                        val entry = drawEntry(config, rng, collected, wanted)
                        resultTile = Tile(targetId, config.codexRank, entry.id)
                        gained = Math.round((config.codex?.points ?: 0) * mult).toInt()
                    }
                    is PairResult.Rank -> {
                        resultTile = Tile(targetId, pair.rank)
                        gained = Math.round(pointsForRank(config, pair.rank) * mult).toInt()
                    }
                }
                val merge = Merge(
                    sources = listOf(firstTile.id, second.first.id),
                    targetId = targetId,
                    rank = resultTile.rank,
                    cell = -1,
                    gained = gained,
                    variant = null,
                )
                entries.add(
                    Entry(
                        tile = resultTile,
                        merge = merge,
                        srcIds = listOf(firstTile.id, second.first.id),
                        srcRanks = listOf(firstTile.rank, second.first.rank),
                        from = listOf(firstFrom, second.second),
                    )
                )
                scoreGain += gained
                i += 2
            } else {
                entries.add(
                    Entry(
                        tile = firstTile,
                        merge = null,
                        srcIds = listOf(firstTile.id),
                        srcRanks = listOf(firstTile.rank),
                        from = listOf(firstFrom),
                    )
                )
                i += 1
            }
        }

        for (cell in line) cells[cell] = null
        for (k in entries.indices) {
            val entry = entries[k]
            val to = line[k]
            cells[to] = entry.tile
            for (s in entry.srcIds.indices) {
                val from = entry.from[s]
                if (from == to) continue
                slides.add(
                    Slide(
                        id = entry.srcIds[s],
                        rank = entry.srcRanks[s],
                        from = from,
                        to = to,
                    )
                )
            }
            val merge = entry.merge
            if (merge != null) {
                var updated = merge.copy(cell = to)
                val variant = entry.tile.variant
                if (variant != null) {
                    updated = updated.copy(variant = variant)
                    if (specialProduct(variant) == null) {
                        val found = entryById(config, variant)
                        codexDraws.add(
                            CodexDraw(
                                entryId = variant,
                                name = found?.name ?: variant,
                                cell = to,
                            )
                        )
                    }
                }
                entry.merge = updated
                merges.add(updated)
            }
        }
    }

    if (slides.isEmpty()) return noop

    val spawned = spawnRandom(cells, nextId, config, rng)
    val spawn = spawned.first
    val nextNextId = max(spawned.second, nextId)
    val justWon = !state.won && merges.any { merge ->
        merge.rank >= config.winRank && !isVariantRank(config, merge.rank)
    }
    val next = GameState(
        cells = cells.toList(),
        score = state.score + scoreGain,
        moves = state.moves + 1,
        nextId = nextNextId,
        won = state.won || justWon,
        trueWon = state.trueWon || justTrueWon,
        buffs = tickBuffs(state.buffs) + newBuffs,
        over = false,
    )
    val nextWithOver = next.copy(over = !canMove(next, config))
    return MoveResult(
        moved = true,
        state = nextWithOver,
        slides = slides,
        merges = merges,
        spawn = spawn,
        scoreGain = scoreGain,
        justWon = justWon,
        justTrueWon = justTrueWon,
        codexDraws = codexDraws,
    )
}

fun canMove(state: GameState, config: GameConfig): Boolean {
    val size = config.size
    val cells = state.cells
    for (tile in cells) if (tile == null) return true
    for (row in 0 until size) {
        for (col in 0 until size) {
            val tile = cells.getOrNull(row * size + col) ?: continue
            if (col + 1 < size) {
                val right = cells.getOrNull(row * size + col + 1)
                if (right != null && pairResult(config, tile, right) != null) return true
            }
            if (row + 1 < size) {
                val down = cells.getOrNull((row + 1) * size + col)
                if (down != null && pairResult(config, tile, down) != null) return true
            }
        }
    }
    return false
}

/* ------------------------------------------------------------------ */
/* 存档                                                                */
/* ------------------------------------------------------------------ */

data class SavedGame(
    val v: Int,
    val size: Int,
    val sig: String,
    val ranks: List<Int?>,
    val variants: List<String?>,
    val score: Int,
    val moves: Int,
    val won: Boolean,
    val trueWon: Boolean,
    val buffs: List<Buff>,
)

fun serialize(state: GameState, config: GameConfig = Content.DEFAULT_CONFIG): SavedGame {
    return SavedGame(
        v = 3,
        size = config.size,
        sig = config.tiersSignature,
        ranks = state.cells.map { it?.rank },
        variants = state.cells.map { it?.variant },
        score = state.score,
        moves = state.moves,
        won = state.won,
        trueWon = state.trueWon,
        buffs = cloneBuffs(state.buffs),
    )
}

fun savedGameToJson(saved: SavedGame): String {
    val sb = StringBuilder()
    sb.append("{\"v\":").append(saved.v)
    sb.append(",\"size\":").append(saved.size)
    sb.append(",\"sig\":").append(jsonQuote(saved.sig))
    sb.append(",\"ranks\":[")
    saved.ranks.forEachIndexed { index, rank ->
        if (index > 0) sb.append(',')
        if (rank == null) sb.append("null") else sb.append(rank)
    }
    sb.append("],\"variants\":[")
    saved.variants.forEachIndexed { index, variant ->
        if (index > 0) sb.append(',')
        if (variant == null) sb.append("null") else sb.append(jsonQuote(variant))
    }
    sb.append("],\"score\":").append(saved.score)
    sb.append(",\"moves\":").append(saved.moves)
    sb.append(",\"won\":").append(saved.won)
    sb.append(",\"trueWon\":").append(saved.trueWon)
    sb.append(",\"buffs\":[")
    saved.buffs.forEachIndexed { index, buff ->
        if (index > 0) sb.append(',')
        sb.append("{\"id\":").append(jsonQuote(buff.id))
        sb.append(",\"label\":").append(jsonQuote(buff.label))
        sb.append(",\"mult\":").append(jsonNumber(buff.mult))
        sb.append(",\"movesLeft\":").append(buff.movesLeft)
        sb.append('}')
    }
    sb.append("]}")
    return sb.toString()
}

private fun parseBuffObject(value: Any?): Buff? {
    val obj = value as? JSONObject ?: return null
    val id = obj.opt("id") as? String ?: return null
    val label = obj.opt("label") as? String ?: return null
    val mult = asFiniteDouble(obj.opt("mult")) ?: return null
    if (mult < 1) return null
    val movesLeftNum = asFiniteDouble(obj.opt("movesLeft")) ?: return null
    if (movesLeftNum != floor(movesLeftNum) || movesLeftNum < -1 || movesLeftNum > Int.MAX_VALUE) {
        return null
    }
    return Buff(
        id = id,
        label = label,
        mult = mult,
        movesLeft = movesLeftNum.toInt(),
    )
}

private fun parseBuffsArray(value: Any?): List<Buff> {
    val array = value as? JSONArray ?: return emptyList()
    val out = ArrayList<Buff>()
    for (index in 0 until array.length()) {
        val buff = parseBuffObject(array.opt(index))
        if (buff != null) out.add(buff)
    }
    return out
}

private fun refreshBuffLabels(buffs: List<Buff>): List<Buff> {
    return buffs.map { buff ->
        val label = specialProduct(buff.id)?.buff?.label
        if (label != null && label != buff.label) buff.copy(label = label) else buff
    }
}

fun parseSavedGame(raw: String): SavedGame? {
    val obj = parseJsonValue(raw) as? JSONObject ?: return null
    val vNum = asFiniteDouble(obj.opt("v")) ?: return null
    if (vNum != floor(vNum) || vNum < 1 || vNum > 3) return null
    val v = vNum.toInt()
    val sizeNum = asFiniteDouble(obj.opt("size")) ?: return null
    if (sizeNum != floor(sizeNum) || sizeNum < 0 || sizeNum > Int.MAX_VALUE) return null
    val size = sizeNum.toInt()
    val sig = obj.opt("sig") as? String ?: return null
    val ranksArray = obj.opt("ranks") as? JSONArray ?: return null
    val ranks = ArrayList<Int?>(ranksArray.length())
    for (index in 0 until ranksArray.length()) {
        if (ranksArray.isNull(index)) {
            ranks.add(null)
        } else {
            val rankNum = asFiniteDouble(ranksArray.opt(index)) ?: return null
            if (rankNum != floor(rankNum) || rankNum < Int.MIN_VALUE || rankNum > Int.MAX_VALUE) return null
            ranks.add(rankNum.toInt())
        }
    }
    val variants: List<String?>
    if (obj.has("variants") && !obj.isNull("variants")) {
        val variantsArray = obj.opt("variants") as? JSONArray ?: return null
        val list = ArrayList<String?>(variantsArray.length())
        for (index in 0 until variantsArray.length()) {
            if (variantsArray.isNull(index)) {
                list.add(null)
            } else {
                val variant = variantsArray.opt(index) as? String ?: return null
                list.add(variant)
            }
        }
        variants = list
    } else {
        variants = List(ranks.size) { null }
    }
    val scoreNum = asFiniteDouble(obj.opt("score")) ?: return null
    if (scoreNum < 0 || scoreNum > Int.MAX_VALUE) return null
    val score = floor(scoreNum).toInt()
    val movesNum = asFiniteDouble(obj.opt("moves")) ?: return null
    if (movesNum != floor(movesNum) || movesNum < 0 || movesNum > Int.MAX_VALUE) return null
    val moves = movesNum.toInt()
    if (!obj.has("won") || obj.isNull("won")) return null
    val won = obj.opt("won") as? Boolean ?: return null
    val trueWon = if (obj.has("trueWon") && !obj.isNull("trueWon")) {
        obj.opt("trueWon") as? Boolean ?: return null
    } else {
        false
    }
    val buffs: List<Buff>
    if (obj.has("buffs") && !obj.isNull("buffs")) {
        val buffsArray = obj.opt("buffs") as? JSONArray ?: return null
        val list = ArrayList<Buff>(buffsArray.length())
        for (index in 0 until buffsArray.length()) {
            val buff = parseBuffObject(buffsArray.opt(index)) ?: return null
            list.add(buff)
        }
        buffs = list
    } else {
        buffs = emptyList()
    }
    return SavedGame(
        v = v,
        size = size,
        sig = sig,
        ranks = ranks,
        variants = variants,
        score = score,
        moves = moves,
        won = won,
        trueWon = trueWon,
        buffs = buffs,
    )
}

fun deserialize(
    saved: SavedGame,
    config: GameConfig = Content.DEFAULT_CONFIG,
    rng: Rng = Math::random,
): GameState? {
    if (saved.v != 1 && saved.v != 2 && saved.v != 3) return null
    if (saved.size != config.size || saved.sig != config.tiersSignature) return null
    if (saved.ranks.size != config.size * config.size) return null
    if (saved.score < 0) return null
    if (saved.moves < 0) return null

    val variants = saved.variants
    val cells = MutableList<Tile?>(config.size * config.size) { null }
    var nextId = 1
    for (index in saved.ranks.indices) {
        val rank = saved.ranks[index] ?: continue
        if (rank < 0 || rank > config.maxRank) return null
        val variant = variants.getOrNull(index)
        if (isVariantRank(config, rank)) {
            if (variant == null || variant.isEmpty()) return null
            val entry = entryById(config, variant) ?: return null
            if (isCodexRank(config, rank) && entry.rarity == "myth") return null
            var resolvedVariant = variant
            if (isMythRank(config, rank) && entry.rarity != "myth") {
                val legacy = variant in Content.LEGACY_MISLABELED_MYTH_IDS
                if (!legacy || mythEntries(config).isEmpty()) return null
                resolvedVariant = drawMythEntry(config, rng).id
            }
            cells[index] = Tile(id = nextId, rank = rank, variant = resolvedVariant)
        } else {
            cells[index] = Tile(id = nextId, rank = rank)
        }
        nextId += 1
    }
    val validBuffs = saved.buffs.filter { buff ->
        buff.mult.isFinite() && buff.mult >= 1 && buff.movesLeft >= -1
    }
    val state = GameState(
        cells = cells.toList(),
        score = saved.score,
        moves = saved.moves,
        nextId = nextId,
        won = saved.won,
        trueWon = saved.trueWon,
        buffs = refreshBuffLabels(validBuffs),
        over = false,
    )
    return state.copy(over = !canMove(state, config))
}

fun deserialize(
    raw: String,
    config: GameConfig = Content.DEFAULT_CONFIG,
    rng: Rng = Math::random,
): GameState? {
    val obj = parseJsonValue(raw) as? JSONObject ?: return null
    val vNum = asFiniteDouble(obj.opt("v")) ?: return null
    if (vNum != floor(vNum)) return null
    val v = vNum.toInt()
    if (v != 1 && v != 2 && v != 3) return null
    val sizeNum = asFiniteDouble(obj.opt("size")) ?: return null
    if (sizeNum != config.size.toDouble()) return null
    val sig = obj.opt("sig") as? String ?: return null
    if (sig != config.tiersSignature) return null
    val ranksArray = obj.opt("ranks") as? JSONArray ?: return null
    if (ranksArray.length() != config.size * config.size) return null
    val scoreNum = asFiniteDouble(obj.opt("score")) ?: return null
    if (scoreNum < 0 || scoreNum > Int.MAX_VALUE) return null
    val score = floor(scoreNum).toInt()
    val movesNum = asFiniteDouble(obj.opt("moves")) ?: return null
    if (movesNum != floor(movesNum) || movesNum < 0 || movesNum > Int.MAX_VALUE) return null
    val moves = movesNum.toInt()
    val variantsArray = obj.opt("variants") as? JSONArray
    val cells = MutableList<Tile?>(config.size * config.size) { null }
    var nextId = 1
    for (index in 0 until ranksArray.length()) {
        if (ranksArray.isNull(index)) continue
        val rankNum = asFiniteDouble(ranksArray.opt(index)) ?: return null
        if (rankNum != floor(rankNum) || rankNum < Int.MIN_VALUE || rankNum > Int.MAX_VALUE) return null
        val rank = rankNum.toInt()
        if (rank < 0 || rank > config.maxRank) return null
        val variant: String? = if (variantsArray != null && index < variantsArray.length()) {
            if (variantsArray.isNull(index)) null else variantsArray.opt(index) as? String
        } else {
            null
        }
        if (isVariantRank(config, rank)) {
            if (variant == null || variant.isEmpty()) return null
            val entry = entryById(config, variant) ?: return null
            if (isCodexRank(config, rank) && entry.rarity == "myth") return null
            var resolvedVariant = variant
            if (isMythRank(config, rank) && entry.rarity != "myth") {
                val legacy = variant in Content.LEGACY_MISLABELED_MYTH_IDS
                if (!legacy || mythEntries(config).isEmpty()) return null
                resolvedVariant = drawMythEntry(config, rng).id
            }
            cells[index] = Tile(id = nextId, rank = rank, variant = resolvedVariant)
        } else {
            cells[index] = Tile(id = nextId, rank = rank)
        }
        nextId += 1
    }
    val buffs = refreshBuffLabels(parseBuffsArray(obj.opt("buffs")))
    val won = (obj.opt("won") as? Boolean) == true
    val trueWon = (obj.opt("trueWon") as? Boolean) == true
    val state = GameState(
        cells = cells.toList(),
        score = score,
        moves = moves,
        nextId = nextId,
        won = won,
        trueWon = trueWon,
        buffs = buffs,
        over = false,
    )
    return state.copy(over = !canMove(state, config))
}

fun needsLegacyMythMigration(
    raw: String,
    config: GameConfig = Content.DEFAULT_CONFIG,
): Boolean {
    if (config.mythRank < 0) return false
    val obj = parseJsonValue(raw) as? JSONObject ?: return false
    val sizeNum = asFiniteDouble(obj.opt("size")) ?: return false
    if (sizeNum != config.size.toDouble()) return false
    val sig = obj.opt("sig") as? String ?: return false
    if (sig != config.tiersSignature) return false
    val ranks = obj.opt("ranks") as? JSONArray ?: return false
    val variants = obj.opt("variants") as? JSONArray ?: return false
    for (index in 0 until ranks.length()) {
        if (ranks.isNull(index)) continue
        val rankNum = asFiniteDouble(ranks.opt(index)) ?: continue
        if (rankNum != config.mythRank.toDouble()) continue
        if (index >= variants.length() || variants.isNull(index)) continue
        val variant = variants.opt(index) as? String ?: continue
        if (variant in Content.LEGACY_MISLABELED_MYTH_IDS) return true
    }
    return false
}
