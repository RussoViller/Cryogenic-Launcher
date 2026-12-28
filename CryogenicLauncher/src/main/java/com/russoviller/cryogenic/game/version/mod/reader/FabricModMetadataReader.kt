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

import com.google.gson.JsonParseException
import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.game.version.mod.ModMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [Reference HMCL](https://github.com/HMCL-dev/HMCL/blob/4650287/HMCLCore/src/main/java/org/jackhuang/hmcl/mod/modinfo/FabricModMetadata.java)
 *
 * No fabric.mod.json só "id" e "version" são obrigatórios: "name" vale o id quando falta, e "icon" pode ser um caminho ou um para cada
 * tamanho. Exigir o nome ou um ícone só fazia mods válidos (muitas bibliotecas) aparecerem como ilegíveis.
 */
object FabricModMetadataReader : ModMetadataReader {
    private const val PATH = "fabric.mod.json"
    override val reads = PATH

    override suspend fun fromLocal(modFile: File): LocalMod = withContext(Dispatchers.IO) {
        readMod(modFile) { jar ->
            val json = parseJson(jar.require(PATH), PATH)
            //o formato antigo (schema 0) aceita uma lista
            val mod = (if (json.isJsonArray) json.asJsonArray.firstOrNull() else json)?.takeIf { it.isJsonObject }?.asJsonObject
                ?: throw JsonParseException("$PATH is not an object")
            val id = mod.str("id") ?: throw JsonParseException("$PATH has no id")
            jar.mod(id, ModLoader.FABRIC, mod.str("name"), mod.str("description"), mod.str("version"), mod.get("authors").names(), jar.icon(mod.get("icon").iconPath()))
        }
    }
}
