/*
 * Cryogenic Launcher
 * Copyright (C) 2026 RussoViller
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 *
 * Additional terms under Section 7 of the License: see RVCLapk1.2.md, Section 3.
 */

package com.russoviller.cryogenic.game.version.mod.reader

import com.moandjiezana.toml.Toml
import com.russoviller.cryogenic.utils.logging.Logger

private const val TAG = "ModsToml"

@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.tables(key: String): List<Map<String, Any?>> = (this[key] as? List<*>)?.filterIsInstance<Map<*, *>>()?.map { it as Map<String, Any?> } ?: emptyList()

internal fun Map<String, Any?>.text(key: String): String? = this[key] as? String

/**
 * Lê um mods.toml. A biblioteca do Launcher segue o TOML 0.4 e recusa o arquivo inteiro por coisas que o jogo aceita (uma chave com ponto,
 * como catalogue.icon, uma lista mista, um número hexadecimal), mesmo que estejam numa parte que não interessa aqui. Nesse caso são lidas
 * só as partes que o Launcher usa.
 */
internal fun readModsToml(text: String, from: String): Map<String, Any?> = try {
    Toml().read(text).toMap()
} catch (e: Exception) {
    val essential = essentialToml(text)
    //nem o essencial apareceu: o arquivo está mesmo errado
    if (essential.tables("mods").none { it.text("modId") != null }) throw e
    Logger.info(TAG, "$from uses something the TOML library does not know (${e.message?.lineSequence()?.firstOrNull()}); read only what the Launcher needs")
    essential
}

/** As chaves do começo, cada [[mods]] e cada [[dependencies.id]]; o resto é pulado. Uma chave repetida vale a primeira. */
internal fun essentialToml(text: String): Map<String, Any?> {
    val root = LinkedHashMap<String, Any?>()
    val mods = ArrayList<MutableMap<String, Any?>>()
    val dependencies = LinkedHashMap<String, MutableList<MutableMap<String, Any?>>>()
    root["mods"] = mods
    root["dependencies"] = dependencies
    var table: MutableMap<String, Any?>? = root
    val t = text.removePrefix("\uFEFF").replace("\r\n", "\n")
    var i = 0

    fun lineEnd(from: Int) = t.indexOf('\n', from).let { if (it < 0) t.length else it }
    /** Texto entre aspas a partir de i; deixa i depois dele. */
    fun quoted(): String {
        val q = t[i]
        val three = q.toString().repeat(3)
        if (t.startsWith(three, i)) {
            var end = i + 3
            while (end < t.length && !t.startsWith(three, end)) end += if (t[end] == '\\' && q == '"') 2 else 1
            end = minOf(end, t.length)
            val inside = t.substring(minOf(i + 3, end), end).removePrefix("\n")
            i = minOf(end + 3, t.length)
            return if (q == '"') unescape(inside.replace(LINE_END, "")) else inside
        }
        val start = ++i
        while (i < t.length && t[i] != q && t[i] != '\n') i += if (t[i] == '\\' && q == '"') 2 else 1
        i = minOf(i, t.length)
        val inside = t.substring(start, i)
        if (i < t.length && t[i] == q) i++
        return if (q == '"') unescape(inside) else inside
    }
    /** Lista ou tabela numa linha: anda até fechar, e guarda os textos soltos de uma lista. */
    fun nested(): List<String> {
        val texts = ArrayList<String>()
        var depth = 0
        while (i < t.length) {
            when (t[i]) {
                '[', '{' -> { depth++; i++ }
                ']', '}' -> { depth--; i++; if (depth == 0) return texts }
                '"', '\'' -> quoted().let { if (depth == 1) texts += it }
                '#' -> i = lineEnd(i)
                else -> i++
            }
        }
        return texts
    }

    while (i < t.length) {
        val c = t[i]
        when {
            c.isWhitespace() -> i++
            c == '#' -> i = lineEnd(i)
            c == '[' -> {
                val end = lineEnd(i)
                val header = t.substring(i, end)
                val name = HEADER.find(header)?.groupValues?.get(1)?.trim()
                table = when {
                    name == null || !header.startsWith("[[") -> null
                    name == "mods" -> LinkedHashMap<String, Any?>().also { mods += it }
                    name.startsWith("dependencies.") -> LinkedHashMap<String, Any?>().also {
                        dependencies.getOrPut(name.removePrefix("dependencies.").trim().trim('"', '\'')) { ArrayList() } += it
                    }
                    else -> null
                }
                i = end
            }
            else -> {
                val key = KEY.matchAt(t, i)
                if (key == null) {
                    i = lineEnd(i)
                    continue
                }
                i = key.range.last + 1
                if (i >= t.length) break
                val value: Any? = when (t[i]) {
                    '"', '\'' -> quoted()
                    '[', '{' -> nested()
                    else -> t.substring(i, lineEnd(i)).substringBefore('#').trim().also { i = lineEnd(i) }.let { if (it == "true" || it == "false") it.toBoolean() else null }
                }
                val name = key.groupValues[1].trim().trim('"', '\'')
                if (value != null) table?.putIfAbsent(name, value)
                i = lineEnd(i)
            }
        }
    }
    return root
}

private val HEADER = Regex("""^\[\[?\s*(.+?)\s*]""")
private val KEY = Regex("""([A-Za-z0-9_\-."' ]+?)[ \t]*=[ \t]*""")
private val LINE_END = Regex("""\\[ \t]*\n\s*""")

private fun unescape(s: String): String {
    if ('\\' !in s) return s
    val out = StringBuilder()
    var i = 0
    while (i < s.length) {
        val c = s[i++]
        if (c != '\\' || i >= s.length) { out.append(c); continue }
        when (val e = s[i++]) {
            'n' -> out.append('\n')
            't' -> out.append('\t')
            'r' -> out.append('\r')
            '"', '\\' -> out.append(e)
            'u' -> s.substring(i, minOf(i + 4, s.length)).toIntOrNull(16)?.let { out.append(it.toChar()); i += 4 } ?: out.append("\\u")
            else -> out.append('\\').append(e)
        }
    }
    return out.toString()
}
