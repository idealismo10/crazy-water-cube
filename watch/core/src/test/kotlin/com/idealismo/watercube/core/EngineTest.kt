package com.idealismo.watercube.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class EngineTest {

    private val config = Content.DEFAULT_CONFIG
    private val emptyRow: List<Any?> = listOf(null, null, null, null)

    private fun board(
        row0: List<Any?>,
        row1: List<Any?> = emptyRow,
        row2: List<Any?> = emptyRow,
        row3: List<Any?> = emptyRow,
        score: Int = 0,
        moves: Int = 0,
        won: Boolean = false,
        trueWon: Boolean = false,
        buffs: List<Buff> = emptyList(),
        over: Boolean = false,
    ): GameState {
        val rows = listOf(row0, row1, row2, row3)
        val cells = MutableList<Tile?>(config.size * config.size) { null }
        var id = 1
        for (r in rows.indices) {
            val row = rows[r]
            for (c in 0 until config.size) {
                val spec = row.getOrNull(c) ?: continue
                cells[r * config.size + c] = when (spec) {
                    is Int -> Tile(id++, spec)
                    is Pair<*, *> -> Tile(id++, spec.first as Int, spec.second as String)
                    else -> error("未知格子：$spec")
                }
            }
        }
        return GameState(
            cells = cells.toList(),
            score = score,
            moves = moves,
            nextId = id,
            won = won,
            trueWon = trueWon,
            buffs = buffs,
            over = over,
        )
    }

    private fun fixedRng(value: Double = 0.0): Rng = { value }

    private fun sequenceRng(vararg values: Double): Rng {
        var index = 0
        return {
            val value = values[minOf(index, values.size - 1)]
            index += 1
            value
        }
    }

    private fun deadBoard(
        buffs: List<Buff> = emptyList(),
        over: Boolean = false,
    ): GameState = board(
        row0 = listOf(0, 1, 2, 3),
        row1 = listOf(4, 0, 1, 2),
        row2 = listOf(3, 4, 0, 1),
        row3 = listOf(2, 3, 4, 0),
        buffs = buffs,
        over = over,
    )

    @Test
    fun createGameStartsWithTwoTiles() {
        val state = createGame(config, fixedRng(0.0))
        assertEquals(2, state.cells.filterNotNull().size)
        assertEquals(0, state.score)
        assertEquals(0, state.moves)
        assertEquals(false, state.over)
        assertFalse(state.won)
        assertFalse(state.trueWon)
        assertTrue(state.buffs.isEmpty())
        assertEquals(2, state.cells.filterNotNull().map { it.id }.toSet().size)
        assertEquals(3, state.nextId)
        assertEquals(listOf(0, 0), state.cells.filterNotNull().map { it.rank })
    }

    @Test
    fun mergesDoNotChain() {
        val pair = move(board(listOf(0, 0, null, null)), Direction.LEFT, config, fixedRng())
        assertTrue(pair.moved)
        assertEquals(1, pair.merges.size)
        assertEquals(1, pair.merges[0].rank)
        assertEquals(0, pair.merges[0].cell)
        assertEquals(4, pair.scoreGain)
        assertEquals(4, pair.state.score)
        assertEquals(1, pair.state.moves)
        assertEquals(1, pair.state.cells[0]!!.rank)

        val four = move(board(listOf(0, 0, 0, 0)), Direction.LEFT, config, fixedRng())
        assertEquals(2, four.merges.size)
        assertEquals(8, four.scoreGain)
        assertEquals(listOf(1, 1), four.state.cells.take(2).map { it!!.rank })

        val three = move(board(listOf(0, 0, 0, null)), Direction.LEFT, config, fixedRng())
        assertEquals(1, three.merges.size)
        assertEquals(listOf(1, 0), three.state.cells.take(2).map { it!!.rank })
    }

    @Test
    fun allFourDirectionsMerge() {
        val right = move(board(listOf(1, 1, null, null)), Direction.RIGHT, config, fixedRng())
        assertTrue(right.moved)
        assertEquals(2, right.state.cells[3]!!.rank)

        val left = move(board(listOf(null, null, 1, 1)), Direction.LEFT, config, fixedRng())
        assertTrue(left.moved)
        assertEquals(2, left.state.cells[0]!!.rank)

        val up = move(board(listOf(2, null, null, null), row1 = listOf(2, null, null, null)), Direction.UP, config, fixedRng())
        assertTrue(up.moved)
        assertEquals(3, up.state.cells[0]!!.rank)

        val down = move(board(listOf(3, null, null, null), row1 = listOf(3, null, null, null)), Direction.DOWN, config, fixedRng())
        assertTrue(down.moved)
        assertEquals(4, down.state.cells[12]!!.rank)
        assertTrue(down.justWon)
    }

    @Test
    fun specialRecipesProduceExpectedProducts() {
        val cases: List<Pair<List<Any?>, String>> = listOf(
            listOf(5 to "sui", 0, null, null) to "sui-jun",
            listOf(5 to "sui-ring", 0, null, null) to "sui-jun-ring",
            listOf(5 to "sui", 5 to "gang", null, null) to "shui-gang",
            listOf(5 to "li", 5 to "na", null, null) to "lina",
            listOf(5 to "biao", 2, null, null) to "miao",
            listOf(5 to "ji", 1, null, null) to "ji-ying-ying",
            listOf(5 to "ji-ying-ying", 5 to "huicheng", null, null) to "ji-hui-cheng",
        )
        for ((row, variant) in cases) {
            val result = move(board(row), Direction.LEFT, config, fixedRng())
            assertTrue(result.moved, variant)
            assertEquals(1, result.merges.size, variant)
            val merge = result.merges[0]
            assertEquals(variant, merge.variant, variant)
            assertEquals(config.codexRank, merge.rank, variant)
            assertTrue(result.codexDraws.isEmpty(), "$variant 是特殊产物，不进入随机抽取")
            val product = specialProduct(variant)!!
            assertEquals(product.points, result.scoreGain, variant)
            assertEquals(
                listOf(
                    Buff(
                        product.buff.id,
                        product.buff.label,
                        product.buff.mult,
                        product.buff.moves,
                    )
                ),
                result.state.buffs,
                variant,
            )
            val produced = result.state.cells.filterNotNull().first { it.rank == config.codexRank }
            assertEquals(variant, produced.variant, variant)
        }

        val trueWin = move(board(listOf(5 to "ji", 1, null, null)), Direction.LEFT, config, fixedRng())
        assertTrue(trueWin.justTrueWon)
        assertTrue(trueWin.state.trueWon)
        assertFalse(trueWin.justWon)

        val reversed = move(
            board(listOf(null, 0, 5 to "sui", null)),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertEquals("sui-jun", reversed.merges[0].variant)
    }

    @Test
    fun codexAndMythDraws() {
        val oldFive = move(board(listOf(4, 4, null, null)), Direction.LEFT, config, fixedRng())
        assertEquals(config.codexRank, oldFive.merges[0].rank)
        assertEquals(64, oldFive.merges[0].gained)
        assertEquals(1, oldFive.codexDraws.size)
        assertEquals("sui", oldFive.codexDraws[0].entryId)
        assertEquals("隋", oldFive.codexDraws[0].name)
        assertEquals("sui", oldFive.state.cells[0]!!.variant)
        assertEquals(64, oldFive.scoreGain)

        val weighted = move(
            board(listOf(4, 4, null, null)),
            Direction.LEFT,
            config,
            fixedRng(0.43),
        )
        assertEquals("yanzi", weighted.codexDraws[0].entryId)

        val anyPair = move(
            board(listOf(5 to "bayi", 5 to "ji", null, null)),
            Direction.LEFT,
            config,
            fixedRng(0.43),
        )
        assertEquals(1, anyPair.merges.size)
        assertEquals("yanzi", anyPair.codexDraws[0].entryId)
        assertEquals(5, anyPair.state.cells[0]!!.rank)

        val myth = move(
            board(listOf(null, 5 to "ji-ying-ying", 5 to "ji-ying-ying", null)),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertEquals(6, myth.merges[0].rank)
        assertEquals("yingtao", myth.merges[0].variant)
        assertEquals(512, myth.merges[0].gained)
        assertEquals(1, myth.codexDraws.size)
        assertEquals("🍒", myth.codexDraws[0].name)
        assertFalse(myth.justWon)
        assertFalse(myth.justTrueWon)
        assertFalse(myth.state.trueWon)
        assertTrue(myth.state.buffs.isEmpty())

        val mythPair = move(
            board(listOf(6 to "yingtao", 6 to "jiasheng", null, null)),
            Direction.LEFT,
            config,
            fixedRng(0.3),
        )
        assertEquals(6, mythPair.merges[0].rank)
        assertEquals("666", mythPair.merges[0].variant)
        assertEquals(512, mythPair.merges[0].gained)
        assertEquals("666", mythPair.codexDraws[0].entryId)

        val mixed = move(
            board(listOf(null, 5 to "sui", 6 to "yingtao", null)),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertTrue(mixed.moved)
        assertTrue(mixed.merges.isEmpty())
        assertTrue(mixed.codexDraws.isEmpty())
    }

    @Test
    fun invalidMoveReturnsSameStateAndDoesNotTickBuffs() {
        val state = deadBoard(
            buffs = listOf(Buff("a", "a", 2.0, 3)),
            over = false,
        )
        val result = move(state, Direction.LEFT, config, fixedRng())
        assertFalse(result.moved)
        assertSame(state, result.state)
        assertNull(result.spawn)
        assertTrue(result.slides.isEmpty())
        assertTrue(result.merges.isEmpty())
        assertTrue(result.codexDraws.isEmpty())
        assertEquals(3, result.state.buffs[0].movesLeft)
        assertEquals(0, result.scoreGain)

        val overState = deadBoard(over = true)
        val overResult = move(overState, Direction.LEFT, config, fixedRng())
        assertFalse(overResult.moved)
        assertSame(overState, overResult.state)
    }

    @Test
    fun deadBoardAfterSpawnSetsOver() {
        assertFalse(canMove(deadBoard(), config))
        val state = board(
            row0 = listOf(0, 1, 2, 3),
            row1 = listOf(4, 0, 1, 2),
            row2 = listOf(3, 4, 0, 1),
            row3 = listOf(2, 3, 4, null),
        )
        assertTrue(canMove(state, config))
        val result = move(state, Direction.RIGHT, config, fixedRng())
        assertTrue(result.moved)
        assertTrue(result.state.over)
        assertFalse(canMove(result.state, config))
        assertEquals(12, result.spawn!!.cell)
        assertEquals(0, result.spawn!!.rank)

        val revived = board(
            row0 = listOf(0, 5 to "sui", 2, 3),
            row1 = listOf(4, 0, 1, 2),
            row2 = listOf(3, 4, 0, 1),
            row3 = listOf(2, 3, 4, 0),
        )
        assertTrue(canMove(revived, config))
        val codexPair = board(
            row0 = listOf(5 to "sui", 5 to "ji", 0, 1),
            row1 = listOf(2, 3, 4, 0),
            row2 = listOf(1, 2, 3, 4),
            row3 = listOf(0, 1, 2, 3),
        )
        assertTrue(canMove(codexPair, config))
        val withEmpty = board(
            row0 = listOf(0, 1, 2, 3),
            row1 = listOf(4, 0, 1, 2),
            row2 = listOf(3, 4, 0, 1),
            row3 = listOf(2, 3, null, 0),
        )
        assertTrue(canMove(withEmpty, config))
    }

    @Test
    fun buffsMultiplyTickStackAndNewBuffsStartNextMove() {
        val multiplied = move(
            board(
                listOf(0, 0, null, null),
                buffs = listOf(
                    Buff("a", "a", 2.0, 3),
                    Buff("b", "b", 3.0, 5),
                ),
            ),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertEquals(24, multiplied.scoreGain)
        assertEquals(listOf(2, 4), multiplied.state.buffs.map { it.movesLeft })

        val expire = move(
            board(
                listOf(0, 0, null, null),
                buffs = listOf(
                    Buff("a", "a", 2.0, 1),
                    Buff("p", "p", 2.0, -1),
                ),
            ),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertEquals(16, expire.scoreGain)
        assertEquals(listOf(Buff("p", "p", 2.0, -1)), expire.state.buffs)

        val created = move(
            board(
                listOf(5 to "sui", 0, null, null),
                row1 = listOf(0, 0, null, null),
            ),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertEquals(64 + 4, created.scoreGain)
        assertEquals(8, created.state.buffs[0].movesLeft)
        val next = move(
            created.state.copy(cells = board(listOf(0, 0, null, null)).cells),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertEquals(8, next.scoreGain)
        assertEquals(7, next.state.buffs[0].movesLeft)

        assertEquals(1.0, buffMultiplier(emptyList()))
        assertEquals(
            6.0,
            buffMultiplier(
                listOf(
                    Buff("a", "a", 2.0, 1),
                    Buff("b", "b", 3.0, -1),
                )
            ),
        )
        assertEquals(
            listOf(
                Buff("b", "b", 3.0, 1),
                Buff("c", "c", 2.0, -1),
            ),
            tickBuffs(
                listOf(
                    Buff("a", "a", 2.0, 1),
                    Buff("b", "b", 3.0, 2),
                    Buff("c", "c", 2.0, -1),
                )
            ),
        )
    }

    @Test
    fun wonAndTrueWonOnlyTriggerOnce() {
        val first = move(board(listOf(3, 3, null, null)), Direction.LEFT, config, fixedRng())
        assertTrue(first.justWon)
        assertTrue(first.state.won)
        assertFalse(first.state.trueWon)

        val again = move(
            board(listOf(3, 3, null, null), won = true),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertFalse(again.justWon)
        assertTrue(again.state.won)

        val trueWin = move(board(listOf(5 to "ji", 1, null, null)), Direction.LEFT, config, fixedRng())
        assertTrue(trueWin.justTrueWon)
        assertTrue(trueWin.state.trueWon)

        val trueAgain = move(
            board(listOf(5 to "ji", 1, null, null), trueWon = true),
            Direction.LEFT,
            config,
            fixedRng(),
        )
        assertFalse(trueAgain.justTrueWon)
        assertTrue(trueAgain.state.trueWon)
        assertEquals(1, trueAgain.state.buffs.size)
        assertEquals(-1, trueAgain.state.buffs[0].movesLeft)
    }

    @Test
    fun saveRoundTripPreservesState() {
        val state = board(
            row0 = listOf(5 to "sui", 6 to "yingtao", 0, null),
            row1 = listOf(null, 5 to "ji-ying-ying", 1, null),
            score = 2048,
            moves = 77,
            won = true,
            trueWon = true,
            buffs = listOf(
                Buff("sui-jun", "水军·蓄水", 2.0, 3),
                Buff("custom", "🌧️小雨", 1.5, 2),
            ),
        )
        val saved = serialize(state, config)
        assertEquals(3, saved.v)
        assertEquals(16, saved.ranks.size)
        assertEquals(16, saved.variants.size)
        val json = savedGameToJson(saved)
        assertTrue(json.contains("🌧️小雨"))
        assertTrue(json.contains("\"v\":3"))
        val parsed = parseSavedGame(json)
        assertNotNull(parsed)
        assertEquals(saved, parsed)
        val restored = deserialize(json, config, fixedRng())
        assertNotNull(restored)
        assertEquals(state.cells, restored.cells)
        assertEquals(state.score, restored.score)
        assertEquals(state.moves, restored.moves)
        assertEquals(state.nextId, restored.nextId)
        assertEquals(state.won, restored.won)
        assertEquals(state.trueWon, restored.trueWon)
        assertEquals(state.buffs, restored.buffs)
        assertEquals(state.over, restored.over)

        assertNull(deserialize("nope", config, fixedRng()))
        assertNull(deserialize("null", config, fixedRng()))
        assertNull(parseSavedGame("nope"))
        assertNull(parseSavedGame("{}"))
        assertNull(parseSavedGame("[]"))
    }

    @Test
    fun deserializeV1V2AndBadData() {
        val v1 = """{"v":1,"size":4,"sig":"jun|win|water|lec|liu","ranks":[0,0,null,null,null,null,null,null,null,null,null,null,null,null,null,null],"score":0,"moves":0,"won":false}"""
        val restored1 = deserialize(v1, config, fixedRng())
        assertNotNull(restored1)
        assertFalse(restored1.trueWon)
        assertTrue(restored1.buffs.isEmpty())
        assertEquals(2, restored1.cells.filterNotNull().size)
        assertEquals(3, restored1.nextId)

        val v2 = """{"v":2,"size":4,"sig":"jun|win|water|lec|liu","ranks":[5,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null],"variants":["sui",null,null,null,null,null,null,null,null,null,null,null,null,null,null,null],"score":10,"moves":3,"won":true}"""
        val restored2 = deserialize(v2, config, fixedRng())
        assertNotNull(restored2)
        assertTrue(restored2.won)
        assertFalse(restored2.trueWon)
        assertTrue(restored2.buffs.isEmpty())
        assertEquals("sui", restored2.cells[0]!!.variant)
        assertEquals(10, restored2.score)
        assertEquals(3, restored2.moves)

        val base = """{"v":3,"size":4,"sig":"jun|win|water|lec|liu","ranks":[5,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null],"variants":["sui",null,null,null,null,null,null,null,null,null,null,null,null,null,null,null],"score":12.9,"moves":3,"won":false,"trueWon":false,"buffs":[{"id":"sui-jun","label":"隋军·蓄水","mult":2,"movesLeft":2},{"bad":true},{"id":"custom","label":"自定义","mult":2,"movesLeft":1}]}"""
        val restored3 = deserialize(base, config, fixedRng())
        assertNotNull(restored3)
        assertEquals(12, restored3.score)
        assertEquals(
            listOf(
                Buff("sui-jun", "水军·蓄水", 2.0, 2),
                Buff("custom", "自定义", 2.0, 1),
            ),
            restored3.buffs,
        )

        assertNull(
            deserialize(base.replace("\"size\":4", "\"size\":5"), config, fixedRng())
        )
        assertNull(deserialize(base.replace("\"sig\":\"jun|win|water|lec|liu\"", "\"sig\":\"other\""), config, fixedRng()))
        assertNull(deserialize(base.replace("\"score\":12.9", "\"score\":-1"), config, fixedRng()))
        assertNull(deserialize(base.replace("\"moves\":3", "\"moves\":1.5"), config, fixedRng()))

        val unknown = base.replace("\"variants\":[\"sui\"", "\"variants\":[\"removed-entry\"")
        assertNull(deserialize(unknown, config, fixedRng()))

        val badBuffs = """{"v":2,"size":4,"sig":"jun|win|water|lec|liu","ranks":[0,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null],"score":0,"moves":0,"won":false,"buffs":"nope"}"""
        val restored4 = deserialize(badBuffs, config, fixedRng())
        assertNotNull(restored4)
        assertTrue(restored4.buffs.isEmpty())
    }

    @Test
    fun legacyMythMigrationAndBuffRefresh() {
        val raw = SavedGame(
            v = 3,
            size = 4,
            sig = config.tiersSignature,
            ranks = List(16) { index ->
                when (index) {
                    0, 1 -> 6
                    2, 3 -> 5
                    else -> null
                }
            },
            variants = List(16) { index ->
                when (index) {
                    0 -> "meihui"
                    1 -> "yingtao"
                    2 -> "meihui"
                    3 -> "xiangjun"
                    else -> null
                }
            },
            score = 1024,
            moves = 88,
            won = true,
            trueWon = true,
            buffs = listOf(Buff("ji-ying-ying", "记赢赢·长赢", 2.0, -1)),
        )
        val json = savedGameToJson(raw)
        assertTrue(needsLegacyMythMigration(json, config))
        val restored = deserialize(json, config, fixedRng(0.0))
        assertNotNull(restored)
        assertEquals(
            listOf("yingtao", "yingtao", "meihui", "xiangjun"),
            restored.cells.filterNotNull().map { it.variant },
        )
        assertEquals(1024, restored.score)
        assertEquals(88, restored.moves)
        assertTrue(restored.won)
        assertTrue(restored.trueWon)
        assertEquals(raw.buffs, restored.buffs)
        assertFalse(needsLegacyMythMigration(savedGameToJson(serialize(restored, config)), config))

        val nonLegacy = SavedGame(
            v = 3,
            size = 4,
            sig = config.tiersSignature,
            ranks = List(16) { index -> if (index == 0) 6 else null },
            variants = List(16) { index -> if (index == 0) "sui" else null },
            score = 0,
            moves = 0,
            won = false,
            trueWon = false,
            buffs = emptyList(),
        )
        assertFalse(needsLegacyMythMigration(savedGameToJson(nonLegacy), config))
        assertNull(deserialize(savedGameToJson(nonLegacy), config, fixedRng()))

        val v2Legacy = nonLegacy.copy(v = 2, variants = List(16) { index -> if (index == 0) "meihui" else null })
        assertTrue(needsLegacyMythMigration(savedGameToJson(v2Legacy), config))
        val migrated2 = deserialize(savedGameToJson(v2Legacy), config, fixedRng(0.0))
        assertNotNull(migrated2)
        assertEquals("yingtao", migrated2.cells[0]!!.variant)

        assertFalse(needsLegacyMythMigration("nope", config))
        assertFalse(needsLegacyMythMigration("[]", config))
        assertFalse(needsLegacyMythMigration("{}", config))
    }
}
