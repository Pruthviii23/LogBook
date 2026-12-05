package app.logbook.core

/** Minimal RFC 4180 CSV: quoted fields, embedded commas, quotes and newlines. */
object Csv {
    fun parse(text: String): List<Map<String, String>> {
        val rows = rows(text.removePrefix("﻿"))
        if (rows.isEmpty()) return emptyList()
        val header = rows.first().map { it.trim() }
        return rows.drop(1)
            .filter { r -> r.any { it.isNotBlank() } }
            .map { r -> header.indices.associate { i -> header[i] to (r.getOrNull(i) ?: "").trim() } }
    }

    private fun rows(text: String): List<List<String>> {
        val out = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && c == ',' -> { row.add(field.toString()); field.clear() }
                !quoted && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row.add(field.toString()); field.clear(); out.add(row); row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); out.add(row) }
        return out
    }

    fun write(header: List<String>, rows: List<List<Any?>>): String = buildString {
        appendLine(header.joinToString(",") { esc(it) })
        rows.forEach { r -> appendLine(r.joinToString(",") { esc(it?.toString() ?: "") }) }
    }

    private fun esc(s: String) =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}

/** One CSV file in an export. */
data class CsvTable(val fileName: String, val header: List<String>, val rows: List<List<Any?>>)
