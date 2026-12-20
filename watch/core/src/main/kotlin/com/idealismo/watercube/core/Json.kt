package com.idealismo.watercube.core

import org.json.JSONObject
import org.json.JSONTokener

/** 严格读取一段完整 JSON（拒绝尾随垃圾；解析失败返回 null） */
internal fun parseJsonValue(raw: String): Any? {
    return try {
        val tokener = JSONTokener(raw)
        val value = tokener.nextValue()
        if (tokener.nextClean() != '\u0000') null else value
    } catch (_: Exception) {
        null
    }
}

internal fun asFiniteDouble(value: Any?): Double? {
    val number = value as? Number ?: return null
    val double = number.toDouble()
    return if (double.isFinite()) double else null
}

internal fun isJsonNull(value: Any?): Boolean = value == null || value == JSONObject.NULL

/** JSON 字符串转义（与 JSON.stringify / JSONObject.quote 语义一致，不转义非 ASCII） */
internal fun jsonQuote(value: String): String {
    val sb = StringBuilder(value.length + 2)
    sb.append('"')
    for (ch in value) {
        when (ch) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> {
                if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
    }
    sb.append('"')
    return sb.toString()
}

/** JS JSON.stringify 风格的数字输出：整数不带 .0 */
internal fun jsonNumber(value: Double): String {
    if (!value.isFinite()) return "null"
    if (value == 0.0) return "0"
    if (value == Math.floor(value) && Math.abs(value) < 1e15) return value.toLong().toString()
    return value.toString()
}
