package com.idealismo.watercube.core

data class VersionChange(val from: String, val to: String)

fun versionKey(storageKey: String): String = "$storageKey.version"

private fun cleanVersion(raw: String?): String? {
    if (raw.isNullOrEmpty()) return null
    val trimmed = raw.trim()
    val value = if (trimmed.isNotEmpty() && (trimmed[0] == 'v' || trimmed[0] == 'V')) {
        trimmed.substring(1)
    } else {
        trimmed
    }
    return if (value.isNotEmpty()) value else null
}

private fun readSeenVersion(get: (String) -> String?, storageKey: String): String? {
    return try {
        cleanVersion(get(versionKey(storageKey)))
    } catch (_: Exception) {
        null
    }
}

fun writeSeenVersion(
    set: (String, String) -> Unit,
    storageKey: String,
    version: String,
) {
    try {
        set(versionKey(storageKey), version)
    } catch (_: Exception) {
        /* 存不了就下次再弹，不影响游戏 */
    }
}

fun hasLegacyData(
    get: (String) -> String?,
    storageKey: String,
): Boolean {
    for (suffix in listOf("", ".best", ".codex", ".theme", ".sound")) {
        val value = try {
            get("$storageKey$suffix")
        } catch (_: Exception) {
            return false
        }
        if (value != null) return true
    }
    return false
}

fun detectVersionChange(
    get: (String) -> String?,
    storageKey: String,
    current: String,
    legacy: String,
): VersionChange? {
    val seen = readSeenVersion(get, storageKey)
    if (seen != null) {
        return if (seen == current) null else VersionChange(from = seen, to = current)
    }
    if (!hasLegacyData(get, storageKey)) return null
    return if (legacy == current) null else VersionChange(from = legacy, to = current)
}

/**
 * 版本号变动；notes 里给当前版本写了更新说明就再附一行（v4.1.0 起）。
 * 不传 notes 时只显示版本号（v4.0.0 及以前的行为）。
 */
fun versionChangeText(
    change: VersionChange,
    notes: Map<String, String>? = null,
): String {
    val base = "v${change.from} → v${change.to}"
    val note = notes?.get(change.to)
    return if (!note.isNullOrEmpty()) "$base\n$note" else base
}
