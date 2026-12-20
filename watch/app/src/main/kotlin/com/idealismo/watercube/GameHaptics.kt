package com.idealismo.watercube

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 手表端触感反馈：合成、特殊合成、通关、无效移动各有一套短震动。
 * 表上声音小，震动是主要反馈；触摸表圈滚动列表时 Wear Compose 自带的 rotary 触感不在这里管。
 */
class GameHaptics(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun oneShot(ms: Long, amplitude: Int = VibrationEffect.DEFAULT_AMPLITUDE) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(VibrationEffect.createOneShot(ms, amplitude)) }
    }

    private fun waveform(timings: LongArray, amplitudes: IntArray) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1)) }
    }

    fun tick() = oneShot(8)
    fun merge() = oneShot(14)
    fun special() = waveform(longArrayOf(0, 18, 45, 22), intArrayOf(0, 160, 0, 190))
    fun win() = waveform(longArrayOf(0, 24, 55, 24, 55, 60), intArrayOf(0, 170, 0, 190, 0, 220))
    fun myth() = waveform(longArrayOf(0, 30, 50, 30, 50, 30, 50, 90), intArrayOf(0, 200, 0, 190, 0, 180, 0, 240))
    fun invalid() = oneShot(30, 220)
    fun over() = oneShot(70, 200)
}
