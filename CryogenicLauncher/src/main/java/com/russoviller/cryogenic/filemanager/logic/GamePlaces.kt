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

package com.russoviller.cryogenic.filemanager.logic

import java.io.File

/**
 * As pastas do jogo que a pessoa procura de verdade (mods, texturas, mundos...), para virarem atalhos.
 *
 * Cada versão pode ter a própria pasta: os atalhos são os da versão em que a pessoa está mexendo agora e, fora de qualquer versão, os da
 * que está escolhida no Launcher.
 */
object GamePlaces {
    enum class Place(val folder: String) {
        MODS("mods"), TEXTURES("resourcepacks"), SHADERS("shaderpacks"), WORLDS("saves"), SCREENSHOTS("screenshots"), CONFIG("config"), LOGS("logs")
    }

    private const val MINECRAFT = ".minecraft"
    private const val VERSIONS = "versions"

    /** A pasta do jogo de [current] (subindo até [root]), senão [chosen], senão a .minecraft. Null se nada disso existe. */
    fun gameDir(root: File, current: File?, chosen: File?): File? {
        var at = current
        while (at != null && at.path.startsWith(root.path)) {
            if (at.parentFile?.name == VERSIONS && hasGameFolders(at)) return at
            if (at.name == MINECRAFT) {
                //fora de uma versão (na .minecraft, na lista de versões) ou com a pasta comum vazia: a escolhida no Launcher vale mais
                val own = chosen?.takeIf { it != at && it.path.startsWith(at.path + "/") && hasGameFolders(it) }
                return if (own != null && (current == at || current == File(at, VERSIONS) || !hasGameFolders(at))) own else at
            }
            at = at.parentFile
        }
        return chosen?.takeIf { it.path.startsWith(root.path) && it.isDirectory } ?: File(root, MINECRAFT).takeIf { it.isDirectory }
    }

    fun hasGameFolders(dir: File) = Place.entries.any { File(dir, it.folder).isDirectory }

    /** Os atalhos que existem em [gameDir]. */
    fun places(gameDir: File): List<Pair<Place, File>> = Place.entries.map { it to File(gameDir, it.folder) }.filter { it.second.isDirectory }

    /** O nome que aparece em cima dos atalhos: o da versão, ou o da pasta. */
    fun title(gameDir: File): String = gameDir.name

    fun versionsDir(root: File): File? = File(root, "$MINECRAFT/$VERSIONS").takeIf { it.isDirectory }
}
