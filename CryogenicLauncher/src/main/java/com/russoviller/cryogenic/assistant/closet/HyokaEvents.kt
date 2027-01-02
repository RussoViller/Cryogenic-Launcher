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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.path.createOkHttpClientBuilder
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Os eventos da Hyoka, do jeito que estão no GitHub do Launcher: até quando cada código vale (events/hyoka.json), e a chave que abre o que
 * ele dá, que só existe lá enquanto o evento está aberto. Quem encerra é o próprio GitHub (.github/workflows/hyoka_events.yml): na hora
 * marcada ele apaga a chave. A skin não vem no APK, e sem a chave ela não abre: não adianta mudar a data do celular nem o Launcher.
 */
internal object HyokaEvents {
    private const val TAG = "HyokaEvents"
    private const val REPO = "RussoViller/Cryogenic-Launcher"

    /** O que o GitHub diz de um evento. */
    data class Event(val ends: Long, val open: Boolean, val files: String)

    /** No que deu pedir a chave. */
    sealed interface Ticket {
        class Key(val key: ByteArray) : Ticket
        /** o GitHub já apagou */
        data object Erased : Ticket
        /** ela existe, mas o que a pessoa digitou não abre */
        data object Wrong : Ticket
        data object NoAnswer : Ticket
    }

    class Reply(val code: Int, val body: ByteArray)

    /** trocados só nos testes: onde está o caderno dos eventos, os arquivos deles, quem busca, e a impressão digital da chave */
    @Volatile var book = "https://raw.githubusercontent.com/$REPO/main/events/hyoka.json"
    @Volatile var shelf = "https://github.com/$REPO/releases/download/"
    @Volatile var fetch: (String) -> Reply? = ::get
    @Volatile var proof: (HyokaCode) -> String = { it.proof }

    /** o que já foi lido desde que o Launcher abriu */
    private var known by mutableStateOf<Map<String, Event>>(emptyMap())

    /** Até quando [code] vale. Sem resposta do GitHub, vale o prazo que veio no app. */
    fun ends(code: HyokaCode): Long = known[code.id]?.ends ?: code.until
    fun closed(code: HyokaCode): Boolean = known[code.id]?.open == false

    /** Lê o caderno dos eventos de novo. */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        val reply = fetch("$book?t=${System.currentTimeMillis() / 60_000L}")?.takeIf { it.code == 200 } ?: return@withContext
        runCatching { read(String(reply.body)) }.onSuccess { known = it }.onFailure { Logger.warning(TAG, "The list of events could not be read", it) }
    }

    internal fun read(text: String): Map<String, Event> {
        val root = JSONObject(text); val all = root.getJSONArray("events"); val files = root.optString("release").ifEmpty { "hyoka-events" }
        return (0 until all.length()).map { all.getJSONObject(it) }.associate { it.getString("id") to Event(Instant.parse(it.getString("ends")).toEpochMilli(), it.getBoolean("open"), files) }
    }

    /** Busca a chave de [code] e tenta abrir ela com o que a pessoa digitou. */
    suspend fun ticket(code: HyokaCode, typed: String): Ticket = withContext(Dispatchers.IO) {
        val reply = fetch("$shelf${known[code.id]?.files ?: "hyoka-events"}/${code.id}.key")
        when {
            reply == null -> Ticket.NoAnswer
            //apagada; ou, com o evento ainda aberto, ela ainda não chegou lá
            reply.code == 404 || reply.code == 410 -> if (known[code.id]?.open == true) Ticket.NoAnswer else Ticket.Erased
            reply.code != 200 -> Ticket.NoAnswer
            else -> runCatching { unlock(String(reply.body), code.id, typed) }.fold(
                { if (genuine(code, it)) Ticket.Key(it) else Ticket.Wrong },
                { Logger.info(TAG, "The code does not open this event: ${it.javaClass.simpleName}"); Ticket.Wrong }
            )
        }
    }

    /** A chave vem fechada com o próprio código: nem ela nem o código servem sozinhos. */
    internal fun unlock(text: String, id: String, typed: String): ByteArray {
        val j = JSONObject(text); val b64 = Base64.getDecoder(); fun bytes(name: String) = b64.decode(j.getString(name))
        val from = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(typed.toCharArray(), bytes("salt"), j.getInt("rounds").coerceIn(1, 2_000_000), 256)).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(from, "AES"), GCMParameterSpec(128, bytes("iv"))); updateAAD("hyoka|$id".toByteArray()) }.doFinal(bytes("box"))
    }

    /** É mesmo a chave deste evento? O app só conhece a impressão digital dela. */
    fun genuine(code: HyokaCode, key: ByteArray): Boolean =
        MessageDigest.getInstance("SHA-256").digest("hyoka|${code.id}|".toByteArray() + key).joinToString("") { "%02x".format(it) } == proof(code)

    private val client by lazy { createOkHttpClientBuilder().callTimeout(25, TimeUnit.SECONDS).followRedirects(true).cache(null).build() }
    private fun get(url: String): Reply? = runCatching {
        client.newCall(Request.Builder().url(url).header("Cache-Control", "no-cache").build()).execute().use { Reply(it.code, it.body.bytes()) }
    }.onFailure { Logger.info(TAG, "No answer from GitHub: ${it.message}") }.getOrNull()
}
