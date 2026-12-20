package com.idealismo.watercube

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.wear.tiles.TileService
import com.idealismo.watercube.core.Buff
import com.idealismo.watercube.core.CodexEntry
import com.idealismo.watercube.core.Content
import com.idealismo.watercube.core.Direction
import com.idealismo.watercube.core.GameState
import com.idealismo.watercube.core.MoveResult
import com.idealismo.watercube.core.Rng
import com.idealismo.watercube.core.SaveBundle
import com.idealismo.watercube.core.VersionChange
import com.idealismo.watercube.core.allEntries
import com.idealismo.watercube.core.canMove
import com.idealismo.watercube.core.createGame
import com.idealismo.watercube.core.decodeSaveBundle
import com.idealismo.watercube.core.deserialize
import com.idealismo.watercube.core.detectVersionChange
import com.idealismo.watercube.core.encodeSaveBundle
import com.idealismo.watercube.core.entryById
import com.idealismo.watercube.core.hasLegacyData
import com.idealismo.watercube.core.loreOf
import com.idealismo.watercube.core.move
import com.idealismo.watercube.core.needsLegacyMythMigration
import com.idealismo.watercube.core.serialize
import com.idealismo.watercube.core.specialProduct
import com.idealismo.watercube.core.summarizeSaveBundle
import com.idealismo.watercube.core.versionChangeText
import com.idealismo.watercube.core.writeSeenVersion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.floor
import kotlin.random.Random

enum class CodexTab { CHAIN, CODEX }

/** 棋盘渲染用的瞬时方块（id 稳定，cell 变化时 Compose 会做位移动画） */
data class BoardTile(
    val id: Int,
    val rank: Int,
    val variant: String?,
    val cell: Int,
    val justMerged: Boolean = false,
    val justSpawned: Boolean = false,
)

sealed interface DialogExtra {
    /** 导出存档码：展示只读文本 + 复制按钮 */
    data class ExportCode(val code: String) : DialogExtra

    /** 导入存档码：输入框 / 剪贴板粘贴 + 导入按钮 */
    data object ImportCode : DialogExtra
}

data class DialogAction(
    val label: String,
    val primary: Boolean = false,
    val dismiss: Boolean = true,
    val onClick: () -> Unit = {},
)

data class DialogSpec(
    val eyebrow: String = "",
    val title: String,
    val text: String = "",
    val stats: List<Pair<String, String>> = emptyList(),
    val extra: DialogExtra? = null,
    val actions: List<DialogAction> = emptyList(),
    val onClose: (() -> Unit)? = null,
    val onShown: (() -> Unit)? = null,
)

class WaterCubeViewModel(app: Application) : AndroidViewModel(app) {
    private val kv = WatchStore(app)
    private val config = Content.DEFAULT_CONFIG
    private val rng: Rng = { Random.nextDouble() }
    private val audio = GameAudio(app)
    private val haptics = GameHaptics(app)
    private val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    private val keyGame = config.storageKey
    private val keyBest = "${config.storageKey}.best"
    private val keyCodex = "${config.storageKey}.codex"
    private val keySound = "${config.storageKey}.sound"
    private val keyTheme = "${config.storageKey}.theme"
    private val keyVersion = "${config.storageKey}.version"

    private val kvGet: (String) -> String? = { kv.get(it) }
    private val kvSet: (String, String) -> Unit = { k, v -> kv.set(k, v) }

    private data class Restored(val state: GameState, val migrated: Boolean)

    /* ---------------- 可观察状态 ---------------- */
    var best by mutableStateOf(0)
        private set
    val codexCounts: SnapshotStateMap<String, Int> = mutableStateMapOf()
    var state by mutableStateOf(createGame(config, rng))
        private set
    var boardTiles by mutableStateOf<List<BoardTile>>(emptyList())
        private set
    var history by mutableStateOf<List<GameState>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var nudge by mutableIntStateOf(0)
        private set
    var heartCells by mutableStateOf<List<Int>>(emptyList())
        private set
    var heartToken by mutableIntStateOf(0)
        private set
    var showIntro by mutableStateOf(true)
        private set
    var introHasSave by mutableStateOf(false)
        private set
    var introCollected by mutableIntStateOf(0)
        private set
    var introBest by mutableIntStateOf(0)
        private set
    var dialog by mutableStateOf<DialogSpec?>(null)
        private set
    var codexOpen by mutableStateOf(false)
        private set
    var codexTab by mutableStateOf(CodexTab.CHAIN)
        private set
    var soundOn by mutableStateOf(true)
        private set
    var themeMode by mutableStateOf(ThemeMode.AUTO)
        private set
    var importText by mutableStateOf("")
        private set
    var importError by mutableStateOf<String?>(null)
        private set
    var exitRequested by mutableStateOf(false)
        private set

    private val pendingDialogs = ArrayDeque<DialogSpec>()
    private var pendingUpdate: VersionChange? = null
    private var pendingGameOver = false
    private var overAnnounced = false

    init {
        // 偏好
        soundOn = kv.get(keySound) != "off"
        audio.enabled = soundOn
        themeMode = ThemeMode.of(kv.get(keyTheme))

        // 存档
        best = readBest()
        codexCounts.putAll(readCodex())
        val restored = loadState()
        state = restored?.state ?: createGame(config, rng)
        boardTiles = tilesOf(state)
        introHasSave = restored != null

        // 版本更新提示：先读旧版本，再给全新玩家写当前版本
        pendingUpdate = detectVersionChange(
            kvGet,
            config.storageKey,
            Content.GAME_VERSION,
            Content.LEGACY_VERSION,
        )
        if (kv.get(keyVersion) == null && !hasLegacyData(kvGet, config.storageKey)) {
            writeSeenVersion(kvSet, config.storageKey, Content.GAME_VERSION)
        }
        if (restored?.state?.over == true) pendingGameOver = true
        if (restored == null || restored.migrated) save()
        refreshIntro()
    }

    /* ---------------- 持久化 ---------------- */

    private fun readBest(): Int {
        val raw = kv.get(keyBest) ?: return 0
        val value = raw.toDoubleOrNull() ?: return 0
        return if (value.isFinite() && value > 0) floor(value).toInt() else 0
    }

    private fun writeBest() {
        if (best > 0) kvSet(keyBest, best.toString())
    }

    private fun readCodex(): Map<String, Int> {
        val raw = kv.get(keyCodex) ?: return emptyMap()
        val out = mutableMapOf<String, Int>()
        runCatching {
            val parsed = JSONObject(raw)
            for (key in parsed.keys()) {
                val count = parsed.optDouble(key, 0.0)
                if (count.isFinite() && count > 0 && entryById(config, key) != null) {
                    out[key] = floor(count).toInt()
                }
            }
        }
        return out
    }

    private fun writeCodex() {
        val obj = JSONObject()
        for ((id, count) in codexCounts) if (count > 0) obj.put(id, count)
        kvSet(keyCodex, obj.toString())
    }

    private fun loadState(): Restored? {
        val raw = kv.get(keyGame) ?: return null
        return runCatching {
            val migrated = needsLegacyMythMigration(raw, config)
            val parsed = deserialize(raw, config, rng) ?: return null
            Restored(parsed, migrated)
        }.getOrNull()
    }

    private fun save() {
        runCatching {
            kvSet(keyGame, serialize(state, config).let { com.idealismo.watercube.core.savedGameToJson(it) })
        }
        writeBest()
    }

    private fun tilesOf(game: GameState): List<BoardTile> =
        game.cells.mapIndexedNotNull { index, tile ->
            tile?.let { BoardTile(it.id, it.rank, it.variant, index) }
        }

    private fun refreshIntro() {
        introCollected = collectedCount()
        introBest = maxOf(best, state.score)
    }

    private fun openDialog(spec: DialogSpec) {
        dialog = spec
        spec.onShown?.invoke()
    }

    /** 瓷砖里显示最高分与图鉴进度；最高分 / 图鉴变化时主动刷新 */
    private fun requestTileUpdate() {
        runCatching { TileService.getUpdater(getApplication()).requestUpdate(GameTileService::class.java) }
    }

    /* ---------------- 查询 ---------------- */

    fun collectedCount(): Int {
        val counts = codexCounts
        return allEntries(config).count { (counts[it.id] ?: 0) > 0 }
    }

    fun isComplete(): Boolean = collectedCount() >= allEntries(config).size

    fun entryName(id: String?): String = id?.let { entryById(config, it)?.name ?: it } ?: "?"

    /* ---------------- 开场 / 进入游戏 ---------------- */

    fun enterGame(afterEnter: (() -> Unit)? = null) {
        if (!showIntro) {
            afterEnter?.invoke()
            return
        }
        showIntro = false
        writeSeenVersion(kvSet, config.storageKey, Content.GAME_VERSION)
        val update = pendingUpdate
        pendingUpdate = null
        if (update != null) {
            openDialog(
                DialogSpec(
                    eyebrow = "版本更新",
                    title = "版本已更新",
                    text = versionChangeText(update, Content.VERSION_NOTES),
                    actions = listOf(DialogAction("开始玩", primary = true)),
                    onClose = { finishEnter(afterEnter) },
                ),
            )
        } else {
            finishEnter(afterEnter)
        }
    }

    private fun finishEnter(afterEnter: (() -> Unit)?) {
        if (pendingGameOver) {
            pendingGameOver = false
            openDialog(buildGameOverDialog(fromRestore = true))
            return
        }
        afterEnter?.invoke()
    }

    fun onGuideFromIntro() {
        enterGame { openCodex(CodexTab.CHAIN) }
    }

    /* ---------------- 输入 / 移动 ---------------- */

    fun input(dir: Direction) {
        if (busy || dialog != null || codexOpen || showIntro) return
        if (state.over) {
            openDialog(buildGameOverDialog(fromRestore = false))
            return
        }
        val before = state
        val heartIds = if (state.buffs.any { it.id == "miao" }) {
            state.cells.mapNotNull { tile ->
                if (tile?.variant == "miao") tile.id else null
            }
        } else {
            emptyList()
        }
        // v4.1.0 规则一：把已收录的词条 id 传给引擎，用于抽取降权
        val collectedIds = codexCounts.filterValues { it > 0 }.keys.toSet()
        val result = move(state, dir, config, rng, collectedIds)
        if (!result.moved) {
            audio.play("invalid")
            haptics.invalid()
            nudge += 1
            return
        }
        state = result.state
        history = (history + before).takeLast(config.undoLimit)
        busy = true
        if (state.score > best) {
            best = state.score
            writeBest()
            requestTileUpdate()
        }
        save()
        boardTiles = slideTiles(before, result)
        viewModelScope.launch {
            delay(SLIDE_MS)
            boardTiles = finalTiles(result)
            val movedHearts = heartCellsAfterMove(heartIds, result)
            if (movedHearts.isNotEmpty()) {
                heartCells = movedHearts
                heartToken += 1
                val token = heartToken
                launch {
                    delay(HEART_MS)
                    if (heartToken == token) heartCells = emptyList()
                }
            }
            finishMove(result)
            delay(POP_MS)
            boardTiles = boardTiles.map { it.copy(justMerged = false, justSpawned = false) }
            busy = false
        }
    }

    private fun slideTiles(before: GameState, result: MoveResult): List<BoardTile> {
        val slideTo = result.slides.associate { it.id to it.to }
        val mergeCell = mutableMapOf<Int, Int>()
        for (merge in result.merges) {
            for (source in merge.sources) mergeCell[source] = merge.cell
        }
        return before.cells.mapIndexedNotNull { index, tile ->
            tile ?: return@mapIndexedNotNull null
            val to = slideTo[tile.id] ?: mergeCell[tile.id] ?: index
            BoardTile(tile.id, tile.rank, tile.variant, to)
        }
    }

    private fun finalTiles(result: MoveResult): List<BoardTile> {
        val mergedIds = result.merges.map { it.targetId }.toSet()
        val spawnId = result.spawn?.id
        return result.state.cells.mapIndexedNotNull { index, tile ->
            tile?.let {
                BoardTile(
                    id = it.id,
                    rank = it.rank,
                    variant = it.variant,
                    cell = index,
                    justMerged = it.id in mergedIds,
                    justSpawned = it.id == spawnId,
                )
            }
        }
    }

    private fun heartCellsAfterMove(ids: List<Int>, result: MoveResult): List<Int> {
        val cells = linkedSetOf<Int>()
        for (id in ids) {
            result.slides.firstOrNull { it.id == id }?.let {
                cells.add(it.to)
                continue
            }
            result.merges.firstOrNull { it.sources.contains(id) }?.let {
                cells.add(it.cell)
                continue
            }
            val index = result.state.cells.indexOfFirst { it?.id == id }
            if (index >= 0) cells.add(index)
        }
        return cells.toList()
    }

    private fun finishMove(result: MoveResult) {
        val overNow = state.over

        // 收集：随机抽取 + 特殊产物（跨局累积，撤销不回退）
        var firstNew: CodexEntry? = null
        for (draw in result.codexDraws) {
            val known = (codexCounts[draw.entryId] ?: 0) > 0
            codexCounts[draw.entryId] = (codexCounts[draw.entryId] ?: 0) + 1
            if (!known && firstNew == null) firstNew = entryById(config, draw.entryId)
        }
        for (merge in result.merges) {
            val product = specialProduct(merge.variant) ?: continue
            val id = product.entry.id
            val known = (codexCounts[id] ?: 0) > 0
            codexCounts[id] = (codexCounts[id] ?: 0) + 1
            if (!known && firstNew == null) firstNew = product.entry
        }
        writeCodex()
        refreshIntro()
        requestTileUpdate()

        // 音效钩子：特殊产物 > 通关 > 普通合成 > 普通移动
        val specials = result.merges.filter { specialProduct(it.variant) != null }
        val cue = when {
            overNow -> "move"
            result.justTrueWon -> "truewin"
            result.justWon -> "win"
            specials.isNotEmpty() -> "special"
            result.merges.isNotEmpty() -> "merge"
            else -> "move"
        }
        audio.play(cue)
        when (cue) {
            "truewin", "win" -> haptics.win()
            "special" -> haptics.special()
            "merge" -> haptics.merge()
            "move" -> Unit
        }

        val mythDraw = result.codexDraws.firstOrNull {
            entryById(config, it.entryId)?.rarity == "myth"
        }
        val mythEntry = mythDraw?.let { entryById(config, it.entryId) }

        val dialogs = mutableListOf<DialogSpec>()
        if (mythEntry != null) dialogs.add(buildMythDialog(mythEntry))
        if (result.justTrueWon) {
            dialogs.add(buildTrueWinDialog())
        } else if (result.justWon) {
            dialogs.add(buildFakeWinDialog())
        } else if (firstNew != null && firstNew.id != mythEntry?.id && loreOf(firstNew.id).isNotEmpty()) {
            dialogs.add(buildLoreDialog(firstNew))
        }
        if (overNow) dialogs.add(buildGameOverDialog(fromRestore = false))
        enqueueDialogs(dialogs)
    }

    fun undo() {
        if (busy || dialog != null || codexOpen || showIntro) return
        undoInternal()
    }

    private fun undoFromDialog() {
        undoInternal()
    }

    private fun undoInternal() {
        val previous = history.lastOrNull() ?: return
        history = history.dropLast(1)
        dialog = null
        codexOpen = false
        pendingDialogs.clear()
        busy = false
        state = previous
        boardTiles = tilesOf(previous)
        overAnnounced = false
        heartCells = emptyList()
        save()
        audio.play("undo")
        haptics.tick()
        refreshIntro()
    }

    /* ---------------- 新游戏 ---------------- */

    fun requestNewGame() {
        if (busy) return
        if (state.moves == 0) {
            startNewGame()
            return
        }
        openDialog(
            DialogSpec(
                eyebrow = "重新开始",
                title = "要清空这一局吗？",
                text = "当前得分 ${state.score}，最高 $best。图鉴收录不会清空。",
                actions = listOf(
                    DialogAction("继续玩"),
                    DialogAction("重新开始", primary = true, onClick = { startNewGame() }),
                ),
            ),
        )
    }

    fun startNewGame() {
        dialog = null
        codexOpen = false
        pendingDialogs.clear()
        busy = false
        state = createGame(config, rng)
        history = emptyList()
        overAnnounced = false
        heartCells = emptyList()
        boardTiles = tilesOf(state)
        save()
        refreshIntro()
        haptics.tick()
    }

    /* ---------------- 弹层 ---------------- */

    fun onDialogAction(action: DialogAction) {
        action.onClick()
        if (action.dismiss) dismissDialog()
    }

    fun dismissDialog() {
        val current = dialog ?: return
        dialog = null
        current.onClose?.invoke()
        if (!codexOpen && dialog == null) showNextDialog()
    }

    private fun enqueueDialogs(dialogs: List<DialogSpec>) {
        if (dialogs.isEmpty()) return
        pendingDialogs.addAll(dialogs)
        showNextDialog()
    }

    private fun showNextDialog() {
        if (dialog != null || codexOpen) return
        val next = pendingDialogs.removeFirstOrNull() ?: return
        openDialog(next)
    }

    private fun buildFakeWinDialog(): DialogSpec {
        val tail = if (config.codex == null) {
            "还想再冲就继续玩。"
        } else {
            "但这真的是通关吗？从这一步起，每次词条合成都随机刷出一条词条，收进图鉴——剩下的，交给你自己探索。"
        }
        return DialogSpec(
            eyebrow = "通关 · ？",
            title = "真通关了吗？",
            text = "你合出了 OLD FIVE，本局 ${state.moves} 步、得分 ${state.score}。$tail",
            stats = listOf("得分" to state.score.toString(), "步数" to state.moves.toString()),
            actions = listOf(
                DialogAction("继续合成", primary = true),
                DialogAction("看图鉴", dismiss = true, onClick = { openCodexFromDialog(CodexTab.CODEX) }),
                DialogAction("再来一局", onClick = { startNewGame() }),
            ),
        )
    }

    private fun buildTrueWinDialog(): DialogSpec {
        return DialogSpec(
            eyebrow = "真通关 · 记赢赢",
            title = "真·通关！",
            text = "「记」与「赢²」相撞，合出了记赢赢——这才是真通关！本局 ${state.moves} 步、得分 ${state.score}。记赢赢·长赢已生效：本局得分永久 ×2。继续收集全部词条吧。",
            stats = listOf("得分" to state.score.toString(), "步数" to state.moves.toString()),
            actions = listOf(
                DialogAction("继续合成", primary = true),
                DialogAction("看图鉴", dismiss = true, onClick = { openCodexFromDialog(CodexTab.CODEX) }),
                DialogAction("再来一局", onClick = { startNewGame() }),
            ),
        )
    }

    private fun buildLoreDialog(entry: CodexEntry): DialogSpec {
        val special = specialProduct(entry.id)
        val stats = mutableListOf(
            "已收录" to collectedCount().toString(),
            "得分" to state.score.toString(),
        )
        if (special != null) {
            val buff = special.buff
            stats.add("增益" to "×${buff.mult.toInt()} · ${if (buff.moves < 0) "永久" else "${buff.moves}步"}")
        }
        val rarityLabel = Content.RARITIES[entry.rarity]?.label ?: entry.rarity
        return DialogSpec(
            eyebrow = if (special != null) "特殊合成 · 首次触发" else "图鉴收录 · $rarityLabel",
            title = entry.name,
            text = loreOf(entry.id),
            stats = stats,
            actions = listOf(
                DialogAction("继续合成", primary = true),
                DialogAction("查看图鉴", onClick = { openCodexFromDialog(CodexTab.CODEX) }),
            ),
        )
    }

    private fun buildMythDialog(entry: CodexEntry): DialogSpec {
        return DialogSpec(
            eyebrow = "传奇 · 现世",
            title = entry.name,
            text = loreOf(entry.id),
            stats = listOf(
                "图鉴收录" to "×${codexCounts[entry.id] ?: 1}",
                "得分" to state.score.toString(),
            ),
            actions = listOf(
                DialogAction("继续合成", primary = true),
                DialogAction("查看图鉴", onClick = { openCodexFromDialog(CodexTab.CODEX) }),
            ),
            onShown = { haptics.myth() },
        )
    }

    private fun buildGameOverDialog(fromRestore: Boolean): DialogSpec {
        val actions = mutableListOf<DialogAction>()
        if (!fromRestore && history.isNotEmpty()) {
            actions.add(DialogAction("撤销一步", onClick = { undoFromDialog() }))
        }
        actions.add(DialogAction("再来一局", primary = true, onClick = { startNewGame() }))
        return DialogSpec(
            eyebrow = "本局结束",
            title = "无处可合了",
            text = "本局 ${state.moves} 步，得分 ${state.score} · 最高 $best。图鉴收录会在下一局继续累积。",
            stats = listOf("本局得分" to state.score.toString(), "最高分" to best.toString()),
            actions = actions,
            onShown = {
                if (!overAnnounced) {
                    overAnnounced = true
                    audio.play("over")
                    haptics.over()
                }
            },
        )
    }


    /* ---------------- 存档导出 / 导入 ---------------- */

    fun showSaveMenu() {
        openDialog(
            DialogSpec(
                eyebrow = "存档 · 导出 / 导入",
                title = "保存你的进度",
                text = "导出：把最高分、图鉴和当前棋局打包成一段存档码。\n导入：用存档码覆盖本机的最高分、图鉴和棋局。换微信文件 / 换浏览器 / 换版本 / 手机与手表之间，用这里搬进度。",
                actions = listOf(
                    DialogAction("导出存档", primary = true, dismiss = false, onClick = { dialog = buildExportDialog() }),
                    DialogAction("导入存档", dismiss = false, onClick = { importText = ""; importError = null; dialog = buildImportDialog() }),
                    DialogAction("关闭"),
                ),
            ),
        )
    }

    private fun buildExportDialog(): DialogSpec {
        save()
        val code = runCatching {
            encodeSaveBundle(SaveBundle(kv.get(keyGame), kv.get(keyBest), kv.get(keyCodex)))
        }.getOrDefault("")
        return DialogSpec(
            eyebrow = "存档 · 导出",
            title = "存档码",
            text = "先复制保存好，再升级或换入口。",
            extra = DialogExtra.ExportCode(code),
            actions = listOf(
                DialogAction("返回", dismiss = false, onClick = { dialog = buildSaveMenu() }),
                DialogAction("关闭", primary = true),
            ),
        )
    }

    private fun buildImportDialog(): DialogSpec {
        return DialogSpec(
            eyebrow = "存档 · 导入",
            title = "粘贴存档码",
            text = "把导出的存档码粘贴到下面。导入会覆盖本机当前最高分、图鉴和棋局。只读写本机，不联网。",
            extra = DialogExtra.ImportCode,
            actions = listOf(
                DialogAction("返回", dismiss = false, onClick = { dialog = buildSaveMenu() }),
                DialogAction("关闭", primary = true),
            ),
        )
    }

    fun updateImportText(text: String) {
        importText = text
        importError = null
    }

    fun pasteFromClipboard() {
        val text = runCatching {
            clipboard?.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()
        }.getOrNull()
        if (text.isNullOrBlank()) {
            importError = "剪贴板里没有文字"
        } else {
            importText = text.trim()
            importError = null
        }
    }

    fun copyToClipboard(text: String) {
        runCatching {
            clipboard?.setPrimaryClip(ClipData.newPlainText("JWC1", text))
        }
        Toast.makeText(getApplication(), "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    fun importSaveCode() {
        val bundle = decodeSaveBundle(importText)
        if (bundle == null) {
            importError = "存档码无效：请确认完整复制（以 JWC1. 开头），不要带多余文字。"
            return
        }
        val summary = summarizeSaveBundle(bundle)
        writeOrRemove(keyGame, bundle.game)
        writeOrRemove(keyBest, bundle.best)
        writeOrRemove(keyCodex, bundle.codex)

        // 原生端直接重新载入，不需要像网页那样刷新页面
        val restored = loadState()
        best = readBest()
        codexCounts.clear()
        codexCounts.putAll(readCodex())
        state = restored?.state ?: createGame(config, rng)
        history = emptyList()
        boardTiles = tilesOf(state)
        overAnnounced = false
        pendingDialogs.clear()
        busy = false
        codexOpen = false
        heartCells = emptyList()
        importText = ""
        importError = null
        if (restored == null) save() // 存档码里的 game 字段缺失/损坏：落到新开局
        refreshIntro()
        openDialog(
            DialogSpec(
                eyebrow = "存档 · 导入",
                title = "已导入",
                text = "${summary}。进度已载入。",
                actions = listOf(DialogAction("知道了", primary = true)),
                onClose = {
                    if (state.over) {
                        pendingGameOver = false
                        openDialog(buildGameOverDialog(fromRestore = true))
                    }
                },
            ),
        )
    }

    private fun writeOrRemove(key: String, value: String?) {
        if (value == null) kv.remove(key) else kvSet(key, value)
    }

    private fun buildSaveMenu(): DialogSpec {
        return DialogSpec(
            eyebrow = "存档 · 导出 / 导入",
            title = "保存你的进度",
            text = "导出：把最高分、图鉴和当前棋局打包成一段存档码。\n导入：用存档码覆盖本机的最高分、图鉴和棋局。",
            actions = listOf(
                DialogAction("导出存档", primary = true, dismiss = false, onClick = { dialog = buildExportDialog() }),
                DialogAction("导入存档", dismiss = false, onClick = { importText = ""; importError = null; dialog = buildImportDialog() }),
                DialogAction("关闭"),
            ),
        )
    }

    /* ---------------- 图鉴 / 关于 / 外观 / 声音 ---------------- */

    fun openCodex(tab: CodexTab = CodexTab.CHAIN) {
        if (showIntro) return
        codexOpen = true
        codexTab = tab
        haptics.tick()
    }

    fun openCodexFromDialog(tab: CodexTab) {
        dialog = null
        codexOpen = true
        codexTab = tab
    }

    fun selectCodexTab(tab: CodexTab) {
        codexTab = tab
    }

    fun closeCodex() {
        if (!codexOpen) return
        codexOpen = false
        if (dialog == null) showNextDialog()
    }

    fun showAbout() {
        val about = Content.ABOUT_TEXT + "\n\n仓库：\n" +
            "Gitee：https://gitee.com/idealismo10/crazy-water-cube\n" +
            "GitHub：https://github.com/idealismo10/crazy-water-cube\n\n" +
            "手表版：Wear OS 原生（Kotlin / Compose），支持触控表圈 / 旋转表冠滚动、震动反馈与系统瓷砖。"
        openDialog(
            DialogSpec(
                eyebrow = "关于 · v${Content.GAME_VERSION}",
                title = Content.GAME_NAME,
                text = about,
                actions = listOf(
                    DialogAction("切换外观（当前：${themeMode.label}）", dismiss = false, onClick = { cycleTheme() }),
                    DialogAction("存档导入 / 导出", dismiss = false, onClick = { dialog = buildSaveMenu() }),
                    DialogAction("关闭", primary = true),
                ),
            ),
        )
    }

    fun cycleTheme() {
        themeMode = themeMode.next()
        kvSet(keyTheme, themeMode.storageValue)
        haptics.tick()
    }

    fun toggleSound() {
        soundOn = !soundOn
        audio.enabled = soundOn
        kvSet(keySound, if (soundOn) "on" else "off")
        haptics.tick()
    }

    /* ---------------- 返回键 / 退出 ---------------- */

    /** 棋盘界面按返回：弹暂停确认，避免滑动时误退出 */
    fun onBackFromGame() {
        if (busy || dialog != null || codexOpen) return
        openDialog(
            DialogSpec(
                eyebrow = "暂停",
                title = "要退出吗？",
                text = "当前得分 ${state.score}，最高 $best。棋局和图鉴已自动保存。",
                actions = listOf(
                    DialogAction("继续玩", primary = true),
                    DialogAction("退出", onClick = { exitRequested = true }),
                ),
            ),
        )
    }

    fun consumeExitRequest() {
        exitRequested = false
    }

    /* ---------------- 生命周期 ---------------- */

    fun onAppStop() {
        save()
        audio.stopAll()
    }

    override fun onCleared() {
        audio.release()
    }

    companion object {
        const val SLIDE_MS = 110L
        const val POP_MS = 170L
        const val HEART_MS = 700L
    }
}
