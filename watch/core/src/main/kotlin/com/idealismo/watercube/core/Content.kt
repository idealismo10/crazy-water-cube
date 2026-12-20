package com.idealismo.watercube.core

/**
 * 疯狂水立方规则层：与网页版 src/game/ 逐项对应的数据模型与派生函数。
 *
 * 数据内容（TIERS / 词条 / 配方 / 文案 / 默认配置）由
 * scripts/export-watch-content.mjs 从 TS 源码自动生成到 ContentGenerated.kt，
 * 本文件只保留手写的数据类型与纯函数。
 */

enum class Direction { UP, DOWN, LEFT, RIGHT }

typealias Rng = () -> Double

data class Tier(
    val id: String,
    val label: String,
    val sup: String?,
    val name: String,
    val points: Int,
    val latin: Boolean = false,
)

data class SpawnRule(val rank: Int, val weight: Double)

data class CodexEntry(
    val id: String,
    val name: String,
    val rarity: String,
    val kind: String? = null,
    val ring: Boolean = false,
    val tileName: String? = null,
    val recipe: String? = null,
    val weight: Double = 1.0,
    val hue: Int? = null,
    val hue2: Int? = null,
    val mythic: Boolean = false,
)

data class Buff(
    val id: String,
    val label: String,
    val mult: Double,
    val movesLeft: Int,
)

data class BuffDef(
    val id: String,
    val label: String,
    val mult: Double,
    val moves: Int,
)

data class SpecialProduct(
    val entry: CodexEntry,
    val points: Int,
    val buff: BuffDef,
    val trueWin: Boolean = false,
    val revealAfter: String? = null,
)

sealed interface TileMatcher {
    data class Rank(val rank: Int) : TileMatcher
    data class Variant(val variant: String) : TileMatcher
}

data class Recipe(val a: TileMatcher, val b: TileMatcher, val product: String)

data class MythRecipe(val a: TileMatcher, val b: TileMatcher, val revealAfter: String)

data class Rarity(
    val id: String,
    val label: String,
    val short: String,
    val color: String,
)

data class CodexConfig(
    val entries: List<CodexEntry>,
    val points: Int,
    val specials: List<CodexEntry>,
    val myths: List<CodexEntry>,
    val mythPoints: Int,
)

data class GameConfig(
    val size: Int,
    val tiers: List<Tier>,
    val spawn: List<SpawnRule>,
    val winRank: Int,
    val undoLimit: Int,
    val storageKey: String,
    val codex: CodexConfig?,
    val codexRank: Int,
    val mythRank: Int,
    val maxRank: Int,
    val tiersSignature: String,
)

/** 词条解释文案：无文案或空白返回空串（与网页版 loreOf 一致） */
fun loreOf(id: String): String = Content.LORE[id]?.takeIf { it.trim().isNotEmpty() } ?: ""

/** 按 id 找词条（抽取池 + 特殊产物 + 传奇池） */
fun entryById(config: GameConfig, id: String): CodexEntry? {
    val codex = config.codex ?: return null
    return codex.entries.firstOrNull { it.id == id }
        ?: codex.specials.firstOrNull { it.id == id }
        ?: codex.myths.firstOrNull { it.id == id }
}

/** 图鉴可收录的全部词条（抽取池 + 特殊产物 + 传奇池） */
fun allEntries(config: GameConfig): List<CodexEntry> {
    val codex = config.codex ?: return emptyList()
    return codex.entries + codex.specials + codex.myths
}

/** 传奇池里的词条（没有启用传奇时为空） */
fun mythEntries(config: GameConfig): List<CodexEntry> = config.codex?.myths ?: emptyList()

/** 特殊产物定义（不存在返回 null） */
fun specialProduct(id: String?): SpecialProduct? = if (id == null) null else Content.PRODUCTS[id]

/* ------------------------------------------------------------------ */
/* v4.1.0 抽取权重：已收录降权（规则一）+ 伙伴加权（规则二）             */
/* ------------------------------------------------------------------ */

/** 词条的基础权重（没写 weight 或写坏时按 1），与 TS baseWeightOf 一致 */
fun baseWeightOf(entry: CodexEntry): Double = if (entry.weight > 0) entry.weight else 1.0

/**
 * 规则一 + 规则二合成后的抽取权重：
 * - 已收录：base × COLLECTED_FACTOR，且不低于 MIN_WEIGHT
 * - 被需要（它的伙伴在棋盘上）：取 max(当前权重, base × PARTNER_BOOST)，不相乘
 * - 最后封顶 WEIGHT_CAP
 */
fun weightOf(
    entry: CodexEntry,
    collected: Set<String>,
    wanted: Set<String>,
): Double {
    val base = baseWeightOf(entry)
    var weight = if (entry.id in collected) maxOf(Content.MIN_WEIGHT, base * Content.COLLECTED_FACTOR) else base
    if (entry.id in wanted) weight = maxOf(weight, base * Content.PARTNER_BOOST)
    return minOf(weight, Content.WEIGHT_CAP)
}

/** 这个等级是不是「随机词条级」 */
fun isCodexRank(config: GameConfig, rank: Int): Boolean =
    config.codex != null && rank == config.codexRank

/** 这个等级是不是「传奇级」 */
fun isMythRank(config: GameConfig, rank: Int): Boolean =
    config.mythRank >= 0 && rank == config.mythRank

/** 带词条 variant 的等级（普通词条级 + 传奇级） */
fun isVariantRank(config: GameConfig, rank: Int): Boolean =
    isCodexRank(config, rank) || isMythRank(config, rank)

private fun entryHue(entries: List<CodexEntry>, id: String): Int {
    val found = entries.firstOrNull { it.id == id }
    if (found?.hue != null) return found.hue
    val index = entries.indexOfFirst { it.id == id }
    if (index >= 0) return (196 + index * 67) % 360
    var hash = 0
    for (ch in id) {
        hash = (hash * 31 + ch.code) % 360
    }
    return hash
}

private fun entryHue2(entries: List<CodexEntry>, id: String): Int {
    val found = entries.firstOrNull { it.id == id }
    if (found?.hue2 != null) return found.hue2
    return (entryHue(entries, id) + 34) % 360
}

/** 从词条对象直接取两个色相（与网页版 huesOf 语义一致） */
fun huesOf(entry: CodexEntry?, entries: List<CodexEntry>, fallbackId: String): Pair<Int, Int> {
    val hue = entry?.hue ?: entryHue(entries, fallbackId)
    val hue2 = entry?.hue2 ?: entryHue2(entries, fallbackId)
    return hue to hue2
}
