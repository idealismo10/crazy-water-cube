package com.idealismo.watercube.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 差分测试：golden.json 由 scripts/export-watch-content.mjs 用网页版 TS 引擎生成，
 * 这里逐项重放并对照 Kotlin 移植结果。
 */
class GoldenTest {

    private fun loadGolden(): JSONObject {
        val stream = GoldenTest::class.java.classLoader.getResourceAsStream("golden.json")
            ?: error("golden.json 不在测试资源里")
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return JSONObject(text)
    }

    private fun rngFromSpec(spec: JSONObject): Rng {
        return when (spec.getString("kind")) {
            "mulberry32" -> {
                var a = spec.getInt("seed")
                val rng: Rng = {
                    a += 0x6D2B79F5
                    var t = a
                    t = (t xor (t ushr 15)) * (t or 1)
                    t = t xor (t + ((t xor (t ushr 7)) * (t or 61)))
                    (t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0
                }
                rng
            }
            "sequence" -> {
                val arr = spec.getJSONArray("values")
                val values = DoubleArray(arr.length()) { arr.getDouble(it) }
                var index = 0
                val rng: Rng = {
                    val value = values[minOf(index, values.size - 1)]
                    index += 1
                    value
                }
                rng
            }
            else -> error("未知 rng 类型：${spec.getString("kind")}")
        }
    }

    private fun tileFromJson(obj: JSONObject): Tile {
        val variant = if (obj.isNull("variant")) null else obj.getString("variant")
        return Tile(
            id = obj.getInt("id"),
            rank = obj.getInt("rank"),
            variant = variant,
        )
    }

    private fun buffFromJson(obj: JSONObject): Buff {
        return Buff(
            id = obj.getString("id"),
            label = obj.getString("label"),
            mult = obj.getDouble("mult"),
            movesLeft = obj.getInt("movesLeft"),
        )
    }

    private fun buffsFromJson(array: JSONArray): List<Buff> {
        return List(array.length()) { index -> buffFromJson(array.getJSONObject(index)) }
    }

    private fun stateFromJson(obj: JSONObject): GameState {
        val cellsArray = obj.getJSONArray("cells")
        val cells: List<Tile?> = List(cellsArray.length()) { index ->
            if (cellsArray.isNull(index)) null else tileFromJson(cellsArray.getJSONObject(index))
        }
        return GameState(
            cells = cells,
            score = obj.getInt("score"),
            moves = obj.getInt("moves"),
            nextId = obj.getInt("nextId"),
            won = obj.getBoolean("won"),
            trueWon = obj.getBoolean("trueWon"),
            buffs = buffsFromJson(obj.getJSONArray("buffs")),
            over = obj.getBoolean("over"),
        )
    }

    private fun slideFromJson(obj: JSONObject): Slide {
        return Slide(
            id = obj.getInt("id"),
            rank = obj.getInt("rank"),
            from = obj.getInt("from"),
            to = obj.getInt("to"),
        )
    }

    private fun mergeFromJson(obj: JSONObject): Merge {
        val sourcesArray = obj.getJSONArray("sources")
        val sources = List(sourcesArray.length()) { index -> sourcesArray.getInt(index) }
        val variant = if (obj.isNull("variant")) null else obj.getString("variant")
        return Merge(
            sources = sources,
            targetId = obj.getInt("targetId"),
            rank = obj.getInt("rank"),
            cell = obj.getInt("cell"),
            gained = obj.getInt("gained"),
            variant = variant,
        )
    }

    private fun resultFromJson(obj: JSONObject): MoveResult {
        val slidesArray = obj.getJSONArray("slides")
        val slides = List(slidesArray.length()) { index ->
            slideFromJson(slidesArray.getJSONObject(index))
        }
        val mergesArray = obj.getJSONArray("merges")
        val merges = List(mergesArray.length()) { index ->
            mergeFromJson(mergesArray.getJSONObject(index))
        }
        val spawn = if (obj.isNull("spawn")) {
            null
        } else {
            val spawnObj = obj.getJSONObject("spawn")
            Spawn(
                id = spawnObj.getInt("id"),
                rank = spawnObj.getInt("rank"),
                cell = spawnObj.getInt("cell"),
            )
        }
        val drawsArray = obj.getJSONArray("codexDraws")
        val codexDraws = List(drawsArray.length()) { index ->
            val draw = drawsArray.getJSONObject(index)
            CodexDraw(
                entryId = draw.getString("entryId"),
                name = draw.getString("name"),
                cell = draw.getInt("cell"),
            )
        }
        return MoveResult(
            moved = obj.getBoolean("moved"),
            state = stateFromJson(obj.getJSONObject("state")),
            slides = slides,
            merges = merges,
            spawn = spawn,
            scoreGain = obj.getInt("scoreGain"),
            justWon = obj.getBoolean("justWon"),
            justTrueWon = obj.getBoolean("justTrueWon"),
            codexDraws = codexDraws,
        )
    }

    private fun savedFromJson(obj: JSONObject): SavedGame {
        val ranksArray = obj.getJSONArray("ranks")
        val ranks: List<Int?> = List(ranksArray.length()) { index ->
            if (ranksArray.isNull(index)) null else ranksArray.getInt(index)
        }
        val variantsArray = obj.getJSONArray("variants")
        val variants: List<String?> = List(variantsArray.length()) { index ->
            if (variantsArray.isNull(index)) null else variantsArray.getString(index)
        }
        return SavedGame(
            v = obj.getInt("v"),
            size = obj.getInt("size"),
            sig = obj.getString("sig"),
            ranks = ranks,
            variants = variants,
            score = obj.getInt("score"),
            moves = obj.getInt("moves"),
            won = obj.getBoolean("won"),
            trueWon = obj.getBoolean("trueWon"),
            buffs = buffsFromJson(obj.getJSONArray("buffs")),
        )
    }

    private fun bundleFromJson(obj: JSONObject): SaveBundle {
        return SaveBundle(
            game = if (obj.isNull("game")) null else obj.getString("game"),
            best = if (obj.isNull("best")) null else obj.getString("best"),
            codex = if (obj.isNull("codex")) null else obj.getString("codex"),
        )
    }

    private fun directionOf(name: String): Direction = Direction.valueOf(name.uppercase())

    @Test
    fun createGameMatchesGolden() {
        val golden = loadGolden()
        val cases = golden.getJSONArray("createCases")
        assertTrue(cases.length() > 0, "golden 至少要有 create 用例")
        val config = Content.DEFAULT_CONFIG
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            val state = createGame(config, rngFromSpec(case.getJSONObject("rng")))
            assertEquals(stateFromJson(case.getJSONObject("state")), state, name)
            assertEquals(case.getBoolean("canMove"), canMove(state, config), name)
        }
    }

    @Test
    fun moveScenariosMatchGolden() {
        val golden = loadGolden()
        val scenarios = golden.getJSONArray("scenarios")
        assertTrue(scenarios.length() > 0, "golden 至少要有移动场景")
        val config = Content.DEFAULT_CONFIG
        for (i in 0 until scenarios.length()) {
            val scenario = scenarios.getJSONObject(i)
            val name = scenario.getString("name")
            var state = stateFromJson(scenario.getJSONObject("initial"))
            assertEquals(
                scenario.getBoolean("canMoveBefore"),
                canMove(state, config),
                "$name canMoveBefore",
            )
            val rng = rngFromSpec(scenario.getJSONObject("rng"))
            val collectedArray = scenario.optJSONArray("collected")
            val collected = if (collectedArray == null) {
                emptySet()
            } else {
                (0 until collectedArray.length()).map { collectedArray.getString(it) }.toSet()
            }
            val steps = scenario.getJSONArray("steps")
            for (j in 0 until steps.length()) {
                val step = steps.getJSONObject(j)
                val dir = directionOf(step.getString("dir"))
                val expected = resultFromJson(step.getJSONObject("result"))
                val actual = move(state, dir, config, rng, collected)
                assertEquals(expected, actual, "$name step $j (${step.getString("dir")})")
                state = actual.state
            }
            assertEquals(stateFromJson(scenario.getJSONObject("final")), state, "$name final")
            assertEquals(
                scenario.getBoolean("canMoveAfter"),
                canMove(state, config),
                "$name canMoveAfter",
            )
        }
    }

    @Test
    fun canMoveCasesMatchGolden() {
        val golden = loadGolden()
        val cases = golden.getJSONArray("canMoveCases")
        assertTrue(cases.length() > 0)
        val config = Content.DEFAULT_CONFIG
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            val state = stateFromJson(case.getJSONObject("state"))
            assertEquals(case.getBoolean("expected"), canMove(state, config), name)
        }
    }

    @Test
    fun serializeAndJsonMatchGolden() {
        val golden = loadGolden()
        val cases = golden.getJSONArray("serializeCases")
        assertTrue(cases.length() > 0)
        val config = Content.DEFAULT_CONFIG
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            val state = stateFromJson(case.getJSONObject("state"))
            val expectedSaved = savedFromJson(case.getJSONObject("saved"))
            val actualSaved = serialize(state, config)
            assertEquals(expectedSaved, actualSaved, "$name serialize")
            assertEquals(case.getString("json"), savedGameToJson(expectedSaved), "$name json")
            assertEquals(expectedSaved, parseSavedGame(case.getString("json")), "$name parse")
        }
    }

    @Test
    fun deserializeCasesMatchGolden() {
        val golden = loadGolden()
        val cases = golden.getJSONArray("deserializeCases")
        assertTrue(cases.length() > 0)
        val config = Content.DEFAULT_CONFIG
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            val raw = case.getString("raw")
            val rng = rngFromSpec(case.getJSONObject("rng"))
            val expected = if (case.isNull("expected")) {
                null
            } else {
                stateFromJson(case.getJSONObject("expected"))
            }
            assertEquals(expected, deserialize(raw, config, rng), name)
        }
    }

    @Test
    fun needsLegacyMythMigrationCasesMatchGolden() {
        val golden = loadGolden()
        val cases = golden.getJSONArray("needsMigrationCases")
        assertTrue(cases.length() > 0)
        val config = Content.DEFAULT_CONFIG
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            assertEquals(
                case.getBoolean("expected"),
                needsLegacyMythMigration(case.getString("raw"), config),
                name,
            )
        }
    }

    @Test
    fun saveCodesMatchGolden() {
        val golden = loadGolden()
        val cases = golden.getJSONArray("saveCodeCases")
        assertTrue(cases.length() > 0)
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val name = case.getString("name")
            val bundle = bundleFromJson(case.getJSONObject("bundle"))
            val code = case.getString("code")
            assertEquals(code, encodeSaveBundle(bundle), "$name encode")
            assertEquals(bundle, decodeSaveBundle(code), "$name decode")
            assertEquals(case.getString("summary"), summarizeSaveBundle(bundle), "$name summary")
        }
        val invalid = golden.getJSONArray("saveCodeInvalidCases")
        assertTrue(invalid.length() > 0)
        for (i in 0 until invalid.length()) {
            val case = invalid.getJSONObject(i)
            assertNull(decodeSaveBundle(case.getString("text")), case.getString("name"))
        }
    }
}
