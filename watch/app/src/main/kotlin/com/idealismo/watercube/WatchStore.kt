package com.idealismo.watercube

import android.content.Context

/**
 * 手表端 KV：SharedPreferences 实现，沿用网页版 localStorage 的全部 key，
 * 这样 JWC1 存档码可以在手机网页版和手表 App 之间来回搬。
 */
class WatchStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("watercube-store", Context.MODE_PRIVATE)

    fun get(key: String): String? = prefs.getString(key, null)

    fun set(key: String, value: String) {
        prefs.edit().putString(key, value).commit()
    }

    fun remove(key: String) {
        prefs.edit().remove(key).commit()
    }
}
