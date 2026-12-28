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
import com.google.gson.JsonParseException
import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.game.version.mod.ModMetadataReader
import com.russoviller.cryogenic.game.version.mod.isDisabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [Reference HMCL](https://github.com/HMCL-dev/HMCL/blob/4650287/HMCLCore/src/main/java/org/jackhuang/hmcl/mod/modinfo/PackMcMeta.java)
 *
 * Só a descrição interessa aqui: "pack_format" mudou de forma com o tempo, e não é motivo para recusar o arquivo.
 */
object PackMcMetadataReader : ModMetadataReader {
    private const val PATH = "pack.mcmeta"
    override val reads = PATH

    override suspend fun fromLocal(modFile: File): LocalMod = withContext(Dispatchers.IO) {
        readMod(modFile) { jar ->
            val pack = parseJson(jar.require(PATH), PATH).takeIf { it.isJsonObject }?.asJsonObject?.obj("pack") ?: throw JsonParseException("$PATH has no pack")
            val name = getRawFileName(modFile)
            jar.mod(name, ModLoader.PACK, name, plainText(pack.get("description")), "", emptyList(), null)
        }
    }

    private fun plainText(text: JsonElement?): String = when {
        text == null || text.isJsonNull -> ""
        text.isJsonPrimitive -> text.asString
        text.isJsonArray -> text.asJsonArray.joinToString("") { plainText(it) }
        else -> text.asJsonObject.let { it.str("text") ?: it.str("fallback") ?: "" }
    }

    /**
     * 获取原始文件名，移除 .disabled 后缀
     */
    private fun getRawFileName(file: File): String {
        val fileName = file.name
        return if (file.isDisabled()) fileName.dropLast(".disabled".length)
        else fileName
    }
}
