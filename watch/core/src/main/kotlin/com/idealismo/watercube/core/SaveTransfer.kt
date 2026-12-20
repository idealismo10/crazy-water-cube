package com.idealismo.watercube.core

import org.json.JSONObject
import java.util.Base64
import kotlin.math.floor

data class SaveBundle(
    val game: String?,
    val best: String?,
    val codex: String?,
)

private const val MAX_FIELD_LENGTH = 300_000
private const val MAX_CODE_LENGTH = 500_000
private val BEST_VALUE_REGEX = Regex("[0-9]{1,15}")

private class FieldValue(val value: String?)

private fun readField(obj: JSONObject, key: String): FieldValue? {
    if (!obj.has(key)) return null
    if (obj.isNull(key)) return FieldValue(null)
    val value = obj.opt(key) as? String ?: return null
    if (value.length > MAX_FIELD_LENGTH) return null
    return FieldValue(value)
}

private fun validJsonObject(text: String): Boolean = parseJsonValue(text) is JSONObject

private fun fromBase64Url(code: String): String? {
    val normalized = code.replace('-', '+').replace('_', '/')
    if (normalized.length % 4 == 1) return null
    val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
    return try {
        val bytes = Base64.getDecoder().decode(padded)
        var text = String(bytes, Charsets.UTF_8)
        if (text.startsWith("\uFEFF")) text = text.substring(1)
        text
    } catch (_: IllegalArgumentException) {
        null
    }
}

fun encodeSaveBundle(bundle: SaveBundle): String {
    val payload = buildString {
        append("{\"v\":1,\"game\":")
        append(bundle.game?.let(::jsonQuote) ?: "null")
        append(",\"best\":")
        append(bundle.best?.let(::jsonQuote) ?: "null")
        append(",\"codex\":")
        append(bundle.codex?.let(::jsonQuote) ?: "null")
        append('}')
    }
    val bytes = payload.toByteArray(Charsets.UTF_8)
    val code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    return Content.SAVE_CODE_PREFIX + code
}

fun decodeSaveBundle(text: String): SaveBundle? {
    val trimmed = text.trim()
    if (!trimmed.startsWith(Content.SAVE_CODE_PREFIX) || trimmed.length > MAX_CODE_LENGTH) return null
    val json = fromBase64Url(trimmed.substring(Content.SAVE_CODE_PREFIX.length)) ?: return null
    val parsed = parseJsonValue(json) as? JSONObject ?: return null
    val version = asFiniteDouble(parsed.opt("v")) ?: return null
    if (version != 1.0) return null
    val gameField = readField(parsed, "game") ?: return null
    val bestField = readField(parsed, "best") ?: return null
    val codexField = readField(parsed, "codex") ?: return null
    val game = gameField.value
    val best = bestField.value
    val codex = codexField.value
    if (best != null && !BEST_VALUE_REGEX.matches(best)) return null
    if (codex != null && !validJsonObject(codex)) return null
    if (game != null && !validJsonObject(game)) return null
    return SaveBundle(game = game, best = best, codex = codex)
}

fun summarizeSaveBundle(bundle: SaveBundle): String {
    val bestText = bundle.best
    val bestValue = if (!bestText.isNullOrEmpty()) {
        val trimmed = bestText.trim()
        if (trimmed.isEmpty()) 0.0 else (trimmed.toDoubleOrNull() ?: Double.NaN)
    } else {
        0.0
    }
    val best = if (bestValue.isFinite() && bestValue > 0) floor(bestValue).toLong() else 0L
    var collected = 0
    val codexText = bundle.codex
    if (codexText != null) {
        val parsed = parseJsonValue(codexText)
        if (parsed is JSONObject) {
            val keys = parsed.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = parsed.opt(key)
                val count = (value as? Number)?.toDouble()
                if (count != null && count.isFinite() && count > 0) collected += 1
            }
        }
    }
    return "最高分 $best · 图鉴 $collected 条"
}
