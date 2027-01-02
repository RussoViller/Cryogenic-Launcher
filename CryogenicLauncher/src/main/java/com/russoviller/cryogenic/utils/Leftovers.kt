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

package com.russoviller.cryogenic.utils

import android.content.Context
import java.io.File
import java.security.KeyStore

/**
 * O que as partes que já saíram do Launcher deixaram guardado no aparelho. Depois de atualizar, essas pastas não servem para mais nada e
 * podiam ocupar vários GB (modelos de IA e vozes baixados). Só o que é delas é apagado, uma vez, em segundo plano.
 */
object Leftovers {
    private val files = listOf("rust", "assistant", "hyoka", "hyoka_voice", "hyoka_skins")
    private val caches = listOf("hyoka_falas")
    private val settings = listOf("cryo_assistant", "hyoka_closet")
    private val keys = listOf("hyoka_closet", "hyoka_closet_2")

    fun clean(context: Context) {
        val gone = files.map { File(context.filesDir, it) } + caches.map { File(context.cacheDir, it) } + settings.map { File(context.dataDir(), "shared_prefs/$it.xml") }
        val engine = context.cacheDir.listFiles { f -> f.isFile && ".litertlm" in f.name }.orEmpty()
        val left = gone.filter { it.exists() } + engine
        if (left.isEmpty()) return
        Thread({
            settings.forEach { runCatching { context.deleteSharedPreferences(it) } }
            left.forEach { runCatching { it.deleteRecursively() } }
            runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.let { s -> keys.forEach { if (s.containsAlias(it)) s.deleteEntry(it) } } }
        }, "cryo-cleanup").start()
    }

    private fun Context.dataDir() = File(applicationInfo.dataDir)
}
