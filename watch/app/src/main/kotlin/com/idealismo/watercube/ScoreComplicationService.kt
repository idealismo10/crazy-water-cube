package com.idealismo.watercube

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.idealismo.watercube.core.Content

/**
 * 表盘复杂功能（Complication）：显示本机最高分。点按打开游戏。
 * 数据直接读手表本机存档，不联网。
 */
class ScoreComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        if (request.complicationType != ComplicationType.SHORT_TEXT) return null
        val store = WatchStore(applicationContext)
        val key = "${Content.DEFAULT_CONFIG.storageKey}.best"
        val best = store.get(key)?.toIntOrNull() ?: 0
        return data(best)
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return if (type == ComplicationType.SHORT_TEXT) data(0) else null
    }

    private fun data(best: Int): ShortTextComplicationData {
        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("最高 $best").build(),
            contentDescription = PlainComplicationText.Builder("疯狂水立方最高分 $best").build(),
        )
            .setTapAction(tapAction())
            .build()
    }

    private fun tapAction(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
