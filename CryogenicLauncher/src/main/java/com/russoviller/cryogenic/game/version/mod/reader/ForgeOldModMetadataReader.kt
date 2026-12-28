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

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.game.version.mod.ModMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [Reference HMCL](https://github.com/HMCL-dev/HMCL/blob/3eddfa2/HMCLCore/src/main/java/org/jackhuang/hmcl/mod/modinfo/ForgeOldModMetadata.java)
 *
 * O mcmod.info é uma lista de mods ou um objeto com "modList", e os autores são uma lista ou um texto.
 */
object ForgeOldModMetadataReader : ModMetadataReader {
    private const val PATH = "mcmod.info"
    override val reads = PATH

    override suspend fun fromLocal(modFile: File): LocalMod = withContext(Dispatchers.IO) {
        readMod(modFile) { jar ->
            val json = parseJson(jar.require(PATH), PATH)
            // new changed from https://github.com/HMCL-dev/HMCL/commit/2c428faa9540e8666ce3cec07ff284cb53eab34a
            val list = when {
                json.isJsonArray -> json.asJsonArray
                json.isJsonObject -> json.asJsonObject.let { it.get("modList") ?: it.get("modlist") }?.takeIf { it.isJsonArray }?.asJsonArray
                else -> null
            } ?: throw JsonParseException("$PATH has no list of mods")
            val mod = list.firstOrNull { it.isJsonObject }?.asJsonObject ?: throw JsonParseException("$PATH lists no mod")
            jar.mod(mod.str("modid").orEmpty(), ModLoader.FORGE, mod.str("name"), mod.str("description"), mod.str("version"), authors(mod), jar.icon(mod.str("logoFile")))
        }
    }

    private fun authors(mod: JsonObject): List<String> =
        listOf("authors", "authorList", "author", "credits").firstNotNullOfOrNull { key -> mod.get(key).names().takeIf { it.isNotEmpty() } } ?: emptyList()
}
