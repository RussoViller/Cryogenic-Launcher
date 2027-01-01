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

package com.russoviller.cryogenic.assistant.closet

import android.os.SystemClock
import com.russoviller.cryogenic.path.createOkHttpClientBuilder
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * A hora certa, perguntada a servidores de empresas diferentes: o relógio do celular a pessoa muda quando quiser. Só vale quando dois deles
 * dizem a mesma coisa.
 */
internal object TrueTime {
    private val PLACES = listOf(
        "https://www.google.com/generate_204",
        "https://www.cloudflare.com/cdn-cgi/trace",
        "https://api.github.com/zen",
        "https://www.microsoft.com/robots.txt",
        //os de cima nem sempre abrem na China
        "https://www.baidu.com/robots.txt"
    )
    /** diferença máxima entre dois servidores para eles estarem de acordo */
    private const val SAME_MS = 5 * 60_000L
    private const val WAIT_MS = 9_000L

    private val client by lazy { createOkHttpClientBuilder().callTimeout(WAIT_MS, TimeUnit.MILLISECONDS).followRedirects(false).cache(null).build() }

    /** trocado só nos testes */
    @Volatile internal var reader: (String) -> Long? = ::read

    /** hora certa menos o tempo desde que o celular ligou, que ninguém consegue mudar */
    @Volatile private var base: Long? = null

    /** a hora certa agora, se ela já foi perguntada desde que o Launcher abriu */
    val known: Long? get() = base?.let { it + SystemClock.elapsedRealtime() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Pergunta de novo. null = sem internet, ou os servidores não responderam. */
    suspend fun ask(): Long? {
        val answer = CompletableDeferred<Long?>()
        val heard = ArrayList<Long>()
        val asking = PLACES.map { place ->
            scope.launch {
                val at = reader(place) ?: return@launch
                synchronized(heard) { heard.add(at - SystemClock.elapsedRealtime()); agree(heard)?.let { answer.complete(it) } }
            }
        }
        scope.launch { asking.joinAll(); answer.complete(null) }
        //dois de acordo já bastam: os mais lentos terminam sozinhos, sem ninguém esperar por eles
        return withTimeoutOrNull(WAIT_MS + 1_000L) { answer.await() }?.let { base = it; it + SystemClock.elapsedRealtime() }
    }

    /** O valor em que pelo menos dois concordam; null = ainda ninguém concorda. */
    internal fun agree(heard: List<Long>): Long? {
        val sorted = heard.sorted()
        for (i in 1 until sorted.size) if (abs(sorted[i] - sorted[i - 1]) <= SAME_MS) return sorted[i - 1] + (sorted[i] - sorted[i - 1]) / 2
        return null
    }

    private fun read(place: String): Long? = runCatching {
        client.newCall(Request.Builder().url(place).header("Cache-Control", "no-cache").build()).execute().use { r ->
            //uma cópia guardada no caminho diz há quanto tempo ela está lá
            r.headers.getDate("Date")?.let { it.time + (r.header("Age")?.toLongOrNull() ?: 0L) * 1000L }
        }
    }.onFailure { Logger.debug("TrueTime", "No answer from $place: ${it.message}") }.getOrNull()
}
