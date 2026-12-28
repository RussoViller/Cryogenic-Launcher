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

package com.russoviller.cryogenic.game.version.mod

import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.reader.ModArchiveUnreadable
import com.russoviller.cryogenic.game.version.mod.reader.ModDescriptorMissing
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val TAG = "AllModReader"

const val READER_PARALLELISM = 8

class AllModReader(val modsDir: File) {
    val resultsMutex = Mutex()

    private fun <T> scanFiles(
        pack: (LocalMod) -> T
    ): List<ReadTask<T>> {
        ModFiles.cleanParts(modsDir)
        //um mod sendo trocado fica num arquivo provisório até estar inteiro (ver ModFiles)
        val files = modsDir.listFiles()?.filter { !it.isDirectory && !ModFiles.isPart(it) } ?: return emptyList()
        return files.map { file ->
            ReadTask(file, pack)
        }
    }

    /**
     * 异步读取所有模组文件，将其包装为支持同步远端项目数据的对象
     */
    suspend fun readAllForRemote(): List<RemoteMod> = withContext(Dispatchers.IO) {
        //扫描文件，封装任务
        val results = readAllMods { RemoteMod(localMod = it) }
        return@withContext results.sortedWith(
            compareBy(
                { mod: RemoteMod -> mod.localMod.file.name.lowercase(Locale.ROOT) },
                { mod: RemoteMod -> mod.localMod.file.name }
            )
        )
    }

    /**
     * 异步读取所有模组文件，获取所有本地模组信息
     */
    suspend fun readAllLocals(): List<LocalMod> = withContext(Dispatchers.IO) {
        readAllMods { it }
    }

    private suspend fun <T> readAllMods(
        pack: (LocalMod) -> T
    ): List<T> = withContext(Dispatchers.IO) {
        //扫描文件，封装任务
        val tasks = scanFiles(pack)
        val started = System.currentTimeMillis()

        buildList {
            val taskChannel = Channel<ReadTask<T>>(Channel.UNLIMITED)

            val workers = List(READER_PARALLELISM) {
                launch(Dispatchers.IO) {
                    for (task in taskChannel) {
                        val mod = task.execute()
                        if (mod != null) resultsMutex.withLock {
                            add(mod)
                        }
                    }
                }
            }

            tasks.forEach { taskChannel.send(it) }
            taskChannel.close()

            workers.joinAll()
        }.also { Logger.info(TAG, "Read ${it.size} of ${tasks.size} files in ${modsDir.path} in ${System.currentTimeMillis() - started} ms") }
    }

    private class ReadTask<T>(
        private val file: File,
        private val pack: (LocalMod) -> T
    ) {
        /** null = o arquivo sumiu depois de a pasta ser listada (foi apagado, renomeado ou atualizado). */
        suspend fun execute(): T? {
            currentCoroutineContext().ensureActive()
            val extension = ModFiles.extensionOf(file)
            val readers = MOD_READERS[extension] ?: run {
                Logger.info(TAG, "${file.name} is not a mod file (extension \"$extension\")")
                return pack(createNotMod(file))
            }
            var attempt = 0
            while (true) {
                val before = ModFiles.stamp(file) ?: run {
                    Logger.info(TAG, "${file.name} is gone: it was deleted, renamed or updated while the folder was being read")
                    return null
                }
                val problems = ArrayList<Pair<String, Exception>>()
                val mod = read(readers, problems)
                if (mod != null) {
                    //achou só o pack.mcmeta de um mod cuja descrição não deu para ler: ele passaria por pacote de recursos, sem ninguém saber
                    if (mod.loader == ModLoader.PACK && problems.any { it.second.isReal() }) explain(problems)
                    return pack(mod)
                }
                //o arquivo ainda estava sendo gravado (outro app, um download): espera ele parar de mudar e lê de novo
                val broken = problems.any { it.second is ModArchiveUnreadable }
                if (broken && attempt++ < CHANGING_TRIES && (ModFiles.stamp(file) != before || System.currentTimeMillis() - before.second in 0..CHANGING_MS)) {
                    Logger.info(TAG, "${file.name} is still changing (${before.first} bytes so far), reading it again")
                    delay(CHANGING_WAIT_MS)
                    continue
                }
                explain(problems)
                return pack(createNotMod(file))
            }
        }

        private suspend fun read(readers: Array<ModMetadataReader>, problems: MutableList<Pair<String, Exception>>): LocalMod? {
            for (reader in readers) {
                try {
                    return reader.fromLocal(file)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    problems += reader.reads to e
                    //não abre para um, não abre para nenhum
                    if (e is ModArchiveUnreadable) return null
                }
            }
            return null
        }

        /** "Não é deste tipo" não é um problema. */
        private fun Exception.isReal() = this !is ModDescriptorMissing && cause !is ModDescriptorMissing

        /** Diz no log o que aconteceu de verdade. Antes, tudo virava "No matching reader for extension: jar", com o jar tendo leitor. */
        private fun explain(problems: List<Pair<String, Exception>>) {
            val real = problems.filter { it.second.isReal() }
            val what = "${file.name} (${file.length()} bytes, ${if (file.isDisabled()) "disabled" else "enabled"})"
            when {
                real.isEmpty() -> Logger.info(TAG, "$what opens fine but has no mod description of any loader; it is listed by its file name")
                real.any { it.second is ModArchiveUnreadable } -> Logger.warning(
                    TAG, "$what is incomplete or damaged and the game will not be able to load it either; download it again", real.first { it.second is ModArchiveUnreadable }.second
                )
                else -> real.forEach { (reads, e) -> Logger.warning(TAG, "$what has a $reads that could not be read", e) }
            }
        }
    }

    private companion object {
        const val CHANGING_TRIES = 4
        const val CHANGING_WAIT_MS = 700L
        const val CHANGING_MS = 3_000L
    }
}
