package com.anchor.focus.core.security

data class ProtectionAuditEntry(
    val timestampMillis: Long,
    val event: String,
    val detail: String
)

/**
 * Pure Kotlin helper for managing an append-only, bounded local protection audit log.
 * Uses pure-Kotlin JSON serialization so it runs deterministically on both Android and JVM tests.
 */
object ProtectionAuditLog {

    const val MAX_ENTRIES = 80

    fun append(
        existing: List<ProtectionAuditEntry>,
        event: String,
        detail: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): List<ProtectionAuditEntry> {
        val cleanEvent = event.trim().ifBlank { "EVENT" }
        val cleanDetail = detail.trim()
        val next = listOf(
            ProtectionAuditEntry(
                timestampMillis = timestampMillis,
                event = cleanEvent,
                detail = cleanDetail
            )
        ) + existing
        return next.take(MAX_ENTRIES)
    }

    fun encodeJson(entries: List<ProtectionAuditEntry>): String {
        val sb = StringBuilder("[")
        val limited = entries.take(MAX_ENTRIES)
        limited.forEachIndexed { index, entry ->
            if (index > 0) sb.append(',')
            sb.append("{\"ts\":")
            sb.append(entry.timestampMillis)
            sb.append(",\"event\":\"")
            sb.append(escapeJson(entry.event))
            sb.append("\",\"detail\":\"")
            sb.append(escapeJson(entry.detail))
            sb.append("\"}")
        }
        sb.append(']')
        return sb.toString()
    }

    fun parseJson(rawJson: String?): List<ProtectionAuditEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) return emptyList()
        return try {
            val result = mutableListOf<ProtectionAuditEntry>()
            val objRegex = Regex("""\{"ts":(\d+),"event":"((?:\\.|[^"\\])*)","detail":"((?:\\.|[^"\\])*)"\}""")
            for (match in objRegex.findAll(trimmed)) {
                val ts = match.groupValues[1].toLongOrNull() ?: continue
                val ev = unescapeJson(match.groupValues[2])
                val detail = unescapeJson(match.groupValues[3])
                if (ts > 0L && ev.isNotBlank()) {
                    result.add(ProtectionAuditEntry(ts, ev, detail))
                }
            }
            result.take(MAX_ENTRIES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeJson(value: String): String {
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> sb.append('\\')
                    '"' -> sb.append('"')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    else -> sb.append(value[i + 1])
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}
