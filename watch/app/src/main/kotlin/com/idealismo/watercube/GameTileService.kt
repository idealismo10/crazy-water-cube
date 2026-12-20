package com.idealismo.watercube

import android.content.ComponentName
import androidx.wear.protolayout.ActionBuilders.launchAction
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.tile
import com.idealismo.watercube.core.Content
import com.idealismo.watercube.core.allEntries
import com.idealismo.watercube.core.entryById
import org.json.JSONObject

/**
 * Wear OS 瓷砖：在表盘/瓷砖栏显示最高分与图鉴进度，点按直接打开游戏。
 * 与手机版沿用同一份 SharedPreferences 存档。
 */
class GameTileService : Material3TileService() {

    override suspend fun MaterialScope.tileResponse(requestParams: TileRequest): Tile {
        val store = WatchStore(applicationContext)
        val config = Content.DEFAULT_CONFIG
        val best = store.get("${config.storageKey}.best")?.toIntOrNull() ?: 0
        var collected = 0
        val rawCodex = store.get("${config.storageKey}.codex")
        if (rawCodex != null) {
            runCatching {
                val obj = JSONObject(rawCodex)
                collected = allEntries(config).count { entry ->
                    obj.optDouble(entry.id, 0.0) > 0
                }
            }
        }
        val textCodex = if (collected > 0) "图鉴 $collected 条" else "图鉴还是空白的"
        return tile(
            timeline = Timeline.fromLayoutElement(
                primaryLayout(
                    titleSlot = {
                        text("疯狂水立方".layoutString, typography = Typography.TITLE_MEDIUM)
                    },
                    mainSlot = {
                        text("最高分 $best".layoutString, typography = Typography.BODY_LARGE)
                        text(textCodex.layoutString, typography = Typography.BODY_SMALL)
                    },
                    bottomSlot = {
                        textEdgeButton(
                            labelContent = { text("继续游戏".layoutString) },
                            onClick = clickable(
                                action = launchAction(
                                    ComponentName(packageName, MainActivity::class.java.name),
                                ),
                            ),
                        )
                    },
                ),
            ),
        )
    }
}
