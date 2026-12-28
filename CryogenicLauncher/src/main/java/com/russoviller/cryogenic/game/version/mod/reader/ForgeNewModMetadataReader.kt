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

import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.game.version.mod.ModMetadataReader
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.jar.Attributes
import java.util.jar.Manifest

private const val TAG = "ForgeNewMetadata"

/**
 * [Reference HMCL](https://github.com/HMCL-dev/HMCL/blob/4650287/HMCLCore/src/main/java/org/jackhuang/hmcl/mod/modinfo/ForgeNewModMetadata.java)
 *
 * Só "modId" é obrigatório em cada mod: o nome e a versão podem faltar.
 */
object ForgeNewModMetadataReader : ModMetadataReader {
    private const val FORGE = "META-INF/mods.toml"
    private const val NEOFORGE = "META-INF/neoforge.mods.toml"
    override val reads = "mods.toml"

    override suspend fun fromLocal(modFile: File): LocalMod = withContext(Dispatchers.IO) {
        readMod(modFile) { jar ->
            //o mods.toml também foi o do NeoForge até a 1.20.4; no neoforge.mods.toml só pode ser ele
            val forge = runCatching { read(jar, FORGE, setOf(ModLoader.FORGE, ModLoader.NEOFORGE), ModLoader.FORGE) }
            forge.getOrNull()?.let { return@readMod it }
            val neo = runCatching { read(jar, NEOFORGE, setOf(ModLoader.NEOFORGE), ModLoader.NEOFORGE) }
            neo.getOrNull()?.let { return@readMod it }
            //um dos dois existe e não deu para ler: é esse erro que interessa
            val errors = listOfNotNull(forge.exceptionOrNull(), neo.exceptionOrNull())
            throw errors.firstOrNull { it !is ModDescriptorMissing } ?: ModDescriptorMissing("$FORGE or $NEOFORGE")
        }
    }

    private fun read(jar: ModArchive, path: String, allowed: Set<ModLoader>, default: ModLoader): LocalMod {
        val toml = readModsToml(jar.require(path), "${jar.file.name}/$path")
        val mod = toml.tables("mods").firstOrNull { it.text("modId") != null } ?: throw IOException("$path has no [[mods]] with a modId")
        val id = mod.text("modId").orEmpty()
        val version = mod.text("version")?.let { if (JAR_VERSION in it) it.replace(JAR_VERSION, jarVersion(jar).orEmpty()) else it }
        val authors = when (val a = mod["authors"] ?: toml["authors"]) {
            is String -> splitAuthors(a)
            is List<*> -> a.filterIsInstance<String>()
            else -> emptyList()
        }
        return jar.mod(id, loaderOf(toml, id, allowed) ?: default, mod.text("displayName"), mod.text("description")?.trim(), version, authors,
            jar.icon(toml.text("logoFile") ?: mod.text("logoFile")))
    }

    private const val JAR_VERSION = "\${file.jarVersion}"

    private fun jarVersion(jar: ModArchive): String? = try {
        jar.text("META-INF/MANIFEST.MF")?.let { Manifest(it.byteInputStream()).mainAttributes.getValue(Attributes.Name.IMPLEMENTATION_VERSION) }
    } catch (e: Exception) {
        Logger.warning(TAG, "Failed to parse MANIFEST.MF in file ${jar.file}", e)
        null
    }

    /**
     * O carregador que o mod pede nas dependências. Um que não combina com o arquivo (um "forge" no neoforge.mods.toml, em jars que servem
     * aos dois) é só ignorado: antes ele fazia o mod inteiro ser recusado.
     */
    private fun loaderOf(toml: Map<String, Any?>, modId: String, allowed: Set<ModLoader>): ModLoader? {
        val dependencies = when (val all = toml["dependencies"]) {
            is List<*> -> toml.tables("dependencies")
            //[[dependencies.id]] ou [[dependencies."id"]]
            is Map<*, *> -> all.entries.firstOrNull { (it.key as? String)?.trim('"', '\'') == modId }?.let { mapOf<String, Any?>("it" to it.value).tables("it") } ?: emptyList()
            else -> emptyList()
        }
        return dependencies.firstNotNullOfOrNull { d ->
            when (d.text("modId")) {
                "forge" -> ModLoader.FORGE
                "neoforge" -> ModLoader.NEOFORGE
                else -> null
            }.takeIf { it in allowed }
        }
    }
}
