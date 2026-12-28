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

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.utils.GSON
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipFile as JDKZipFile

/** O jar abriu, mas não tem o arquivo que este leitor entende: não é um erro, é só um mod de outro carregador. */
class ModDescriptorMissing(val path: String) : IOException("$path not found")

/** O arquivo não abre como zip: incompleto (ainda sendo gravado, download cortado) ou estragado. */
class ModArchiveUnreadable(file: File, cause: Throwable) :
    IOException("${file.name} does not open as a zip (${file.length()} bytes): ${cause.message ?: cause.javaClass.simpleName}", cause)

/** Um jar de mod aberto. */
internal class ModArchive(val file: File, private val open: (String) -> InputStream?) {
    /** O texto de um arquivo de dentro, sem o BOM que alguns editores do Windows deixam no começo; null = não existe. */
    fun text(path: String): String? = open(path)?.use { it.bufferedReader().readText().removePrefix("\uFEFF") }

    fun require(path: String): String = text(path) ?: throw ModDescriptorMissing(path)

    fun has(path: String): Boolean = open(path)?.use { true } ?: false

    /** O ícone é enfeite: sem ele, o mod aparece do mesmo jeito. */
    fun icon(path: String?): ByteArray? =
        if (path.isNullOrBlank()) null else runCatching { open(path.removePrefix("./").removePrefix("/"))?.use { it.readBytes() } }.getOrNull()

    fun mod(id: String, loader: ModLoader, name: String?, description: String?, version: String?, authors: List<String>, icon: ByteArray?) = LocalMod(
        modFile = file, fileSize = file.length(), id = id, loader = loader, name = name?.takeIf { it.isNotBlank() } ?: id.ifBlank { file.name },
        description = description, version = version, authors = authors, icon = icon
    )
}

/** Abre pelo Java e, quando ele não aceita o arquivo, pelo Apache, que entende zips fora do padrão. */
internal fun <T> readMod(file: File, block: (ModArchive) -> T): T {
    val zip = try {
        JDKZipFile(file)
    } catch (e: Exception) {
        val apache = try {
            ZipFile.builder().setFile(file).get()
        } catch (second: Exception) {
            throw ModArchiveUnreadable(file, e.apply { addSuppressed(second) })
        }
        return apache.use { z -> block(ModArchive(file) { path -> z.getEntry(path)?.let(z::getInputStream) }) }
    }
    return zip.use { z -> block(ModArchive(file) { path -> z.getEntry(path)?.let(z::getInputStream) }) }
}

// ------------------------------------------------------------------ JSON escrito à mão: só o que falta de verdade é um erro

internal fun parseJson(text: String, path: String): JsonElement =
    GSON.fromJson(text, JsonElement::class.java) ?: throw JsonParseException("$path is empty")

internal fun JsonObject.str(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString

internal fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject

/** Uma lista de nomes: ["a", {"name": "b"}], ou um nome só. */
internal fun JsonElement?.names(): List<String> = when {
    this == null || isJsonNull -> emptyList()
    isJsonPrimitive -> listOf(asString)
    isJsonArray -> asJsonArray.flatMap { it.names() }
    isJsonObject -> listOfNotNull(asJsonObject.str("name"))
    else -> emptyList()
}.filter { it.isNotBlank() }

/** "a.png", ou um para cada tamanho ({"32": "a.png", "128": "b.png"}): fica o maior. */
internal fun JsonElement?.iconPath(): String? = when {
    this == null -> null
    isJsonPrimitive -> asString
    isJsonObject -> asJsonObject.entrySet().filter { it.value.isJsonPrimitive }.maxByOrNull { it.key.toIntOrNull() ?: 0 }?.value?.asString
    else -> null
}

internal fun splitAuthors(authors: String?): List<String> =
    authors?.split(',', ';', '&')?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
