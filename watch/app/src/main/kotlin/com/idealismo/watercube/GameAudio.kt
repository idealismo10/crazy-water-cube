package com.idealismo.watercube

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/**
 * 音效：沿用网页版的同一段猫叫 / 失败音效（内联 mp3 已提取到 res/raw）。
 * 网页版用 WebAudio 的不同 playbackRate 区分 merge / special / win / truewin；
 * 这里用 SoundPool 的 rate 参数达到同样效果。
 */
class GameAudio(context: Context) {

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val mergeSound = pool.load(context, R.raw.merge_sfx, 1)
    private val overSound = pool.load(context, R.raw.over_sfx, 1)
    private val mergeVoices = mutableListOf<Int>()
    private var overVoice = 0
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) stopAll()
        }

    fun play(cue: String) {
        if (!enabled) return
        when (cue) {
            "merge" -> playMerge(1f, 0.85f)
            "special" -> playMerge(1.12f, 1f)
            "win" -> playMerge(1.22f, 1f)
            "truewin" -> playMerge(1.32f, 1f)
            "over" -> playOver()
            // move / invalid / undo / restart / collect / start 按网页版保持安静
            else -> Unit
        }
    }

    private fun playMerge(rate: Float, volume: Float) {
        if (mergeSound == 0) return
        if (overVoice != 0) {
            pool.stop(overVoice)
            overVoice = 0
        }
        val id = pool.play(mergeSound, volume, volume, 1, 0, rate)
        if (id != 0) mergeVoices.add(id)
    }

    private fun playOver() {
        if (overSound == 0) return
        stopMergeVoices()
        if (overVoice != 0) pool.stop(overVoice)
        overVoice = pool.play(overSound, 1f, 1f, 1, 0, 1f)
    }

    private fun stopMergeVoices() {
        for (id in mergeVoices) pool.stop(id)
        mergeVoices.clear()
    }

    fun stopAll() {
        stopMergeVoices()
        if (overVoice != 0) {
            pool.stop(overVoice)
            overVoice = 0
        }
    }

    fun release() {
        stopAll()
        pool.release()
    }
}
