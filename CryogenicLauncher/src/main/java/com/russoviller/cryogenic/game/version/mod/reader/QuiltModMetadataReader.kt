/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.russoviller.cryogenic.game.version.mod.reader

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.game.version.mod.ModMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * [Reference HMCL](https://github.com/HMCL-dev/HMCL/blob/4650287/HMCLCore/src/main/java/org/jackhuang/hmcl/mod/modinfo/QuiltModMetadata.java)
 *
 * "metadata" inteiro é opcional, e o papel de cada colaborador pode ser um texto ou uma lista.
 */
object QuiltModMetadataReader : ModMetadataReader {
    private const val PATH = "quilt.mod.json"
    override val reads = PATH

    override suspend fun fromLocal(modFile: File): LocalMod = withContext(Dispatchers.IO) {
        readMod(modFile) { jar ->
            val root = parseJson(jar.require(PATH), PATH).takeIf { it.isJsonObject }?.asJsonObject ?: throw JsonParseException("$PATH is not an object")
            val schema = root.str("schema_version")
            if (schema?.toDoubleOrNull() != 1.0) throw IOException("$PATH uses schema version $schema, which is not supported")
            val loader = root.obj("quilt_loader") ?: throw JsonParseException("$PATH has no quilt_loader")
            val id = loader.str("id") ?: throw JsonParseException("$PATH has no id")
            val metadata = loader.obj("metadata") ?: JsonObject()
            jar.mod(id, ModLoader.QUILT, metadata.str("name"), metadata.str("description"), loader.str("version"),
                contributors(metadata.obj("contributors")), jar.icon(metadata.get("icon").iconPath()))
        }
    }

    private fun contributors(all: JsonObject?): List<String> = all?.entrySet()?.map { (name, role) ->
        val roles = roles(role)
        if (roles.isEmpty()) name else "$name (${roles.joinToString()})"
    } ?: emptyList()

    private fun roles(role: JsonElement?): List<String> = role.names()
}
