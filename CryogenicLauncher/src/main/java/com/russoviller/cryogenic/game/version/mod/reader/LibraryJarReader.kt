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

import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.LocalMod
import com.russoviller.cryogenic.game.version.mod.ModMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.jar.Manifest

/**
 * Jars que o Forge e o NeoForge carregam da pasta mods e que não têm descrição de mod: bibliotecas, suportes de linguagem, coremods, e os
 * que só carregam outros jars dentro. Quem são está no MANIFEST.MF. Sem este leitor, arquivos bons apareciam no log como ilegíveis.
 */
object LibraryJarReader : ModMetadataReader {
    private const val MANIFEST = "META-INF/MANIFEST.MF"
    override val reads = MANIFEST
    private const val NESTED = "META-INF/jarjar/metadata.json"
    private val COREMOD = listOf("FMLCorePlugin", "TweakClass")
    private val NEOFORGE_SERVICES = listOf("net.neoforged.neoforgespi.language.IModLanguageLoader", "net.neoforged.neoforgespi.locating.IModFileCandidateLocator",
        "net.neoforged.neoforgespi.locating.IDependencyLocator", "net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper")
    private val SERVICES = listOf("net.minecraftforge.forgespi.language.IModLanguageProvider", "net.minecraftforge.forgespi.locating.IModLocator",
        "net.minecraftforge.forgespi.locating.IDependencyLocator", "cpw.mods.modlauncher.api.ITransformationService")

    override suspend fun fromLocal(modFile: File): LocalMod = withContext(Dispatchers.IO) {
        readMod(modFile) { jar ->
            val manifest = jar.text(MANIFEST)?.let { text -> runCatching { Manifest(text.byteInputStream()).mainAttributes }.getOrNull() }
            fun value(key: String): String? = manifest?.getValue(key)?.trim()?.takeIf { it.isNotEmpty() }
            val coremod = COREMOD.any { value(it) != null }
            val neoforge = NEOFORGE_SERVICES.any { jar.has("META-INF/services/$it") }
            if (!coremod && !neoforge && value("FMLModType") == null && !jar.has(NESTED) && SERVICES.none { jar.has("META-INF/services/$it") }) {
                throw ModDescriptorMissing("a mod description or a library manifest")
            }
            jar.mod(
                id = value("Automatic-Module-Name").orEmpty(),
                loader = if (coremod) ModLoader.FORGE else if (neoforge) ModLoader.NEOFORGE else ModLoader.UNKNOWN,
                name = value("Implementation-Title") ?: value("Specification-Title") ?: jar.file.name,
                description = null, version = value("Implementation-Version") ?: value("Specification-Version"),
                authors = listOfNotNull(value("Implementation-Vendor") ?: value("Specification-Vendor")), icon = null
            )
        }
    }
}
