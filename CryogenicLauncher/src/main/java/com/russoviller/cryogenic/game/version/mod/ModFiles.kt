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

package com.russoviller.cryogenic.game.version.mod

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes

/** Os arquivos da pasta mods. */
object ModFiles {
    private const val PART = ".cryopart"

    /** Um mod ainda sendo colocado na pasta. Os carregadores só olham .jar, então o jogo também não o vê. */
    fun isPart(file: File): Boolean = file.name.endsWith(PART)

    /** Apaga o que uma troca interrompida (o Launcher fechado no meio) deixou para trás. */
    internal fun cleanParts(dir: File) {
        val old = System.currentTimeMillis() - 10 * 60_000L
        dir.listFiles()?.filter { isPart(it) && it.lastModified() < old }?.forEach { it.delete() }
    }

    /** A extensão em minúsculas, sem o ".disabled": "Mod.JAR.disabled" -> "jar". */
    fun extensionOf(file: File): String = (if (file.isDisabled()) file.name.dropLast(".disabled".length) else file.name).substringAfterLast('.', "").lowercase()

    /** Tamanho e data, para saber se o arquivo mudou; null = não existe. */
    internal fun stamp(file: File): Pair<Long, Long>? = runCatching {
        Files.readAttributes(file.toPath(), BasicFileAttributes::class.java).takeIf { it.isRegularFile }?.let { it.size() to it.lastModifiedTime().toMillis() }
    }.getOrNull()

    /**
     * Coloca [source] na pasta com o nome [name], no lugar de [old]. O novo é gravado à parte e só recebe o nome quando está inteiro, e o
     * antigo só sai depois: antes ele era apagado primeiro, e quem lesse a pasta no meio (a lista de mods, ou o jogo abrindo) encontrava
     * um jar pela metade; se a cópia falhasse, o mod se perdia. Um mod desligado continua desligado.
     */
    @Throws(IOException::class)
    fun replace(old: File, source: File, name: String): File {
        val dir = old.absoluteFile.parentFile ?: throw IOException("$old has no folder")
        val target = File(dir, if (old.isDisabled()) "$name.disabled" else name)
        val part = File(dir, ".$name$PART")
        try {
            source.copyTo(part, overwrite = true)
            if (part.length() != source.length()) throw IOException("Only ${part.length()} of ${source.length()} bytes of $name were written")
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            part.delete()
        }
        //no armazenamento do Android "Mod.jar" e "mod.jar" são o mesmo arquivo: apagar o antigo levaria o novo junto
        val same = runCatching { Files.isSameFile(target.toPath(), old.toPath()) }.getOrDefault(false)
        if (!same && old.exists() && !old.delete()) {
            //os dois juntos seriam o mesmo mod duas vezes, e o jogo não abre assim
            target.delete()
            throw IOException("${old.name} could not be removed to give place to $name")
        }
        return target
    }
}
