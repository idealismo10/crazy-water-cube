package com.idealismo.watercube.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v4.1.0 规则一 / 规则二 / 规则三的 Kotlin 侧断言（对照 tests/engine.test.ts）。 */
class RulesV410Test {

    private val config = Content.DEFAULT_CONFIG
    private val empty = emptySet<String>()

    private fun board(vararg cells: Tile?): GameState {
        val list = MutableList<Tile?>(config.size * config.size) { null }
        cells.forEachIndexed { index, tile -> list[index] = tile }
        return GameState(
            cells = list,
            score = 0,
            moves = 0,
            nextId = 100,
            won = false,
            trueWon = false,
            buffs = emptyList(),
            over = false,
        )
    }

    private fun fixedRng(value: Double = 0.0): Rng = { value }

    private fun rankBoard(vararg ranks: Int?): GameState {
        val tiles = ranks.mapIndexed { index, rank -> rank?.let { Tile(index + 1, it) } }
        return board(*tiles.toTypedArray())
    }

    @Test
    fun ruleOneCollectedFactorAndFloor() {
        val sui = entryById(config, "sui")!!
        val ji = entryById(config, "ji")!!
        assertEquals(0.45, Content.COLLECTED_FACTOR)
        assertEquals(0.15, Content.MIN_WEIGHT)
        assertEquals(6.0, baseWeightOf(sui))
        assertEquals(0.8, baseWeightOf(ji))
        assertEquals(6.0, weightOf(sui, empty, empty))
        assertEquals(6.0 * 0.45, weightOf(sui, setOf("sui"), empty))
        assertEquals(0.8 * 0.45, weightOf(ji, setOf("ji"), empty))
        assertEquals(Content.MIN_WEIGHT, weightOf(ji.copy(weight = 0.1), setOf("ji"), empty))
    }

    @Test
    fun ruleTwoWantedPartners() {
        assertEquals(setOf("gang"), wantedPartners(config, board(Tile(1, 5, "sui"))))
        assertEquals(emptySet(), wantedPartners(config, board(Tile(1, 5, "sui-ring"))))
        assertEquals(setOf("na"), wantedPartners(config, board(Tile(1, 5, "li"))))
        assertEquals(setOf("li"), wantedPartners(config, board(Tile(1, 5, "na"))))
        assertEquals(emptySet(), wantedPartners(config, board(Tile(1, 5, "biao"))))
        assertEquals(emptySet(), wantedPartners(config, board(Tile(1, 5, "ji"))))
        assertEquals(emptySet(), wantedPartners(config, board(Tile(1, 5, "huicheng"))))
        assertEquals(setOf("huicheng"), wantedPartners(config, board(Tile(1, 5, "ji-ying-ying"))))
        assertEquals(emptySet(), wantedPartners(config, board(Tile(1, 0))))
    }

    @Test
    fun ruleTwoWeightTakesMaxAndCaps() {
        val gang = entryById(config, "gang")!!
        val sui = entryById(config, "sui")!!
        assertEquals(3.0, Content.PARTNER_BOOST)
        assertEquals(8.0, Content.WEIGHT_CAP)
        assertEquals(6.0, weightOf(gang, empty, setOf("gang")))
        assertEquals(6.0, weightOf(gang, setOf("gang"), setOf("gang")))
        assertEquals(8.0, weightOf(sui, empty, setOf("sui")))
    }

    @Test
    fun ruleOneFullCollectedSkipsFactor() {
        val all = config.codex!!.entries.map { it.id }.toSet()
        for (roll in listOf(0.0, 0.1, 0.43, 0.7, 0.99)) {
            val emptyDraw = move(rankBoard(4, 4, null, null), Direction.LEFT, config, fixedRng(roll))
            val fullDraw = move(
                rankBoard(4, 4, null, null),
                Direction.LEFT,
                config,
                fixedRng(roll),
                all,
            )
            assertEquals(
                emptyDraw.codexDraws.firstOrNull()?.entryId,
                fullDraw.codexDraws.firstOrNull()?.entryId,
                "全收录时抽到的应与空图鉴一致（rng=$roll）",
            )
        }
    }

    @Test
    fun ruleOneAndTwoAffectDraw() {
        // 空图鉴、无伙伴：0.1 抽到 eyu-qi
        assertEquals(
            "eyu-qi",
            move(rankBoard(4, 4, null, null), Direction.LEFT, config, fixedRng(0.1))
                .codexDraws.first().entryId,
        )
        // 已收录隋：隋权重 6 → 2.7，0.1 抽到 sui-ring
        assertEquals(
            "sui-ring",
            move(rankBoard(4, 4, null, null), Direction.LEFT, config, fixedRng(0.1), setOf("sui"))
                .codexDraws.first().entryId,
        )
        // 棋盘上有隋：钢权重 2 → 6，0.6 抽到 gang（无伙伴时是 weihai）
        val withSui = arrayOf(
            Tile(1, 4), Tile(2, 4), null, null,
            null, null, null, Tile(3, 5, "sui"),
            null, null, null, null,
            null, null, null, null,
        )
        assertEquals(
            "weihai",
            move(rankBoard(4, 4, null, null), Direction.LEFT, config, fixedRng(0.6))
                .codexDraws.first().entryId,
        )
        assertEquals(
            "gang",
            move(board(*withSui), Direction.LEFT, config, fixedRng(0.6))
                .codexDraws.first().entryId,
        )
    }

    @Test
    fun ruleThreeJiYingYingOnlyMergesWithItselfAndHuicheng() {
        val jyy = Tile(1, 5, "ji-ying-ying")
        fun word(variant: String) = Tile(2, 5, variant)

        assertTrue(pairResult(config, jyy, jyy) is PairResult.Myth)
        assertTrue(pairResult(config, jyy, word("huicheng")) is PairResult.Special)
        assertTrue(pairResult(config, word("huicheng"), jyy) is PairResult.Special)
        for (variant in listOf("sui", "ji", "lina", "miao", "ji-hui-cheng", "shui-gang")) {
            assertNull(pairResult(config, jyy, word(variant)), "记赢赢 × $variant 不合成")
            assertNull(pairResult(config, word(variant), jyy), "$variant × 记赢赢 不合成")
        }
        assertNull(pairResult(config, jyy, Tile(3, 0)))
        assertNull(pairResult(config, jyy, Tile(4, 6, "yingtao")))
        assertTrue(pairResult(config, word("sui"), word("ji")) is PairResult.Codex)
    }

    @Test
    fun ruleThreeWithoutMythPoolNoMerge() {
        val codex = config.codex!!
        val noMyth = config.copy(
            codex = codex.copy(myths = emptyList()),
            mythRank = -1,
            maxRank = config.codexRank,
        )
        val jyy = Tile(1, 5, "ji-ying-ying")
        assertNull(pairResult(noMyth, jyy, jyy.copy(id = 2)))
    }

    @Test
    fun ruleThreeSlidesWithoutMerging() {
        val state = board(
            null, Tile(1, 5, "ji-ying-ying"), Tile(2, 5, "sui"), null,
        )
        val result = move(state, Direction.LEFT, config, fixedRng(0.0))
        assertTrue(result.moved)
        assertEquals(0, result.merges.size, "不相合")
        assertEquals(0, result.codexDraws.size, "也不会抽词条")
        assertEquals(listOf(5, 5), result.state.cells.take(2).map { it?.rank })
    }
}
