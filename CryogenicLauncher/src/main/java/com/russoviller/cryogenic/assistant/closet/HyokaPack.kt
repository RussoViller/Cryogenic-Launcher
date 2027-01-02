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

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.path.createOkHttpClientBuilder
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Os arquivos de uma skin já abertos, na memória: o modelo, o rosto, o chapéu, a cortina e as falas gravadas. */
class HyokaPack internal constructor(private val files: Map<String, ByteArray>) {
    val names: Set<String> get() = files.keys
    fun bytes(name: String): ByteArray? = files[name]
    fun text(name: String): String? = files[name]?.let { String(it) }
    fun open(name: String): InputStream = (files[name] ?: throw IOException("$name is not in the pack")).inputStream()
    fun buffer(name: String): ByteBuffer? = files[name]?.let { ByteBuffer.allocateDirect(it.size).order(ByteOrder.nativeOrder()).put(it).also { b -> b.flip() } }
}

/**
 * As skins dos eventos não vêm no APK: depois do resgate, o Launcher baixa o pacote delas do GitHub. Ele fica guardado do jeito que veio,
 * fechado com a chave do evento ([HyokaCloset] guarda a chave, presa a este celular), e só é aberto na memória. O pacote sozinho não serve
 * para nada, e quem não resgatou não tem a chave.
 */
internal object HyokaPacks {
    private const val TAG = "HyokaPacks"
    private val MAGIC = "HYPK1\n".toByteArray()
    private const val TAG_BYTES = 16
    private const val MOST = 64L * 1024 * 1024

    sealed interface State {
        /** ainda não está neste celular */
        data object Missing : State
        class Getting(val progress: Float) : State
        data object Here : State
        /** o download não deu certo; tocar de novo tenta outra vez */
        data object Failed : State
    }

    /** trocados só nos testes: de onde o pacote vem, e quem baixa ele */
    @Volatile var places: (HyokaCode) -> List<String> = { listOf("https://raw.githubusercontent.com/RussoViller/Cryogenic-Launcher/main/events/${it.pack}", "${HyokaEvents.shelf}hyoka-events/${it.pack}") }

    @Volatile var download: (url: String, to: File, progress: (Float) -> Unit) -> Unit = ::pull

    private var states by mutableStateOf<Map<HyokaCode, State>>(emptyMap())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = java.util.concurrent.ConcurrentHashMap<HyokaCode, Job>()
    private val opening = Mutex()
    @Volatile private var opened: Pair<HyokaCode, HyokaPack>? = null

    fun state(code: HyokaCode): State = states[code] ?: State.Missing
    private fun set(code: HyokaCode, state: State) { synchronized(this) { states = states + (code to state) } }

    private fun file(context: Context, code: HyokaCode) = File(File(context.filesDir, "hyoka_skins"), code.pack)

    /** O pacote já está neste celular? */
    fun look(context: Context, code: HyokaCode) { if (jobs[code]?.isActive != true) set(code, if (file(context, code).length() > 0L) State.Here else State.Missing) }

    /** Baixa o pacote de [code] (uma vez só) e confere ele inteiro com a chave. */
    fun fetch(context: Context, code: HyokaCode, key: ByteArray) {
        val app = context.applicationContext
        synchronized(jobs) {
            if (jobs[code]?.isActive == true || state(code) == State.Here) return
            set(code, State.Getting(0f))
            jobs[code] = scope.launch {
                val to = file(app, code); val part = File(to.path + ".part")
                val ok = runCatching {
                    to.parentFile?.mkdirs()
                    //pacotes de versões antigas da mesma skin
                    to.parentFile?.listFiles()?.filter { it.name.startsWith(code.id) && it.name != to.name }?.forEach { it.delete() }
                    var why: Throwable? = null
                    val got = places(code).any { url -> runCatching { download(url, part) { set(code, State.Getting(it)) } }.onFailure { why = it }.isSuccess }
                    if (!got) throw why ?: IOException("nowhere to download from")
                    val pack = part.inputStream().buffered().use { read(it, code.id, key) }
                    if (!part.renameTo(to)) throw IOException("could not keep the pack")
                    opened = code to pack
                }.onFailure { part.delete(); Logger.warning(TAG, "Skin not downloaded", it) }.isSuccess
                set(code, if (ok) State.Here else State.Failed)
            }
        }
    }

    /** Abre o pacote na memória (null = não está aqui, ou a chave não é a dele). */
    suspend fun open(context: Context, code: HyokaCode, key: ByteArray): HyokaPack? = withContext(Dispatchers.IO) {
        opening.withLock {
            opened?.takeIf { it.first == code }?.let { return@withLock it.second }
            val f = file(context, code)
            if (!f.exists()) { look(context, code); return@withLock null }
            runCatching { f.inputStream().buffered().use { read(it, code.id, key) } }
                .onSuccess { opened = code to it }
                //estragado: apaga, e ele é baixado de novo
                .onFailure { Logger.warning(TAG, "Pack not opened", it); f.delete(); set(code, State.Missing) }.getOrNull()
        }
    }

    /** Uma fala gravada que vem no pacote aberto agora. */
    fun voice(name: String): ByteArray? = opened?.second?.bytes("voice/$name")
    fun hasVoice(name: String): Boolean = opened?.second?.names?.contains("voice/$name") == true

    /** Saindo da sala: solta a memória. */
    fun release() { opened = null }

    /** Cada evento tem a chave dele; a do pacote sai dela. */
    internal fun packKey(key: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest("hyoka pack|".toByteArray() + key)

    /**
     * O formato: [MAGIC], 8 bytes de sorteio, o tamanho de cada bloco, e os blocos em AES-GCM. O número do bloco entra no sorteio, e "é o
     * último?" entra na conferência: faltando, sobrando ou trocado de lugar, não abre.
     */
    internal fun read(from: InputStream, id: String, key: ByteArray): HyokaPack {
        val d = DataInputStream(from); val magic = ByteArray(MAGIC.size).also { d.readFully(it) }
        if (!magic.contentEquals(MAGIC)) throw IOException("not a skin pack")
        val salt = ByteArray(8).also { d.readFully(it) }; val size = d.readInt()
        if (size !in 1024..(8 shl 20)) throw IOException("bad pack")
        val secret = SecretKeySpec(packKey(key), "AES"); val files = LinkedHashMap<String, ByteArray>()
        ZipInputStream(Blocks(d, secret, salt, size + TAG_BYTES, id)).use { zip ->
            while (true) { val e = zip.nextEntry ?: break; if (!e.isDirectory) files[e.name] = zip.readBytes() }
            //até o fim: os últimos blocos também são conferidos
            while (zip.read() >= 0) { /* nada */ }
        }
        if (files.isEmpty()) throw IOException("empty pack")
        return HyokaPack(files)
    }

    private class Blocks(private val from: DataInputStream, private val key: SecretKeySpec, private val salt: ByteArray, size: Int, private val id: String) : InputStream() {
        private var now = ByteArray(size); private var next = ByteArray(size)
        private var left = fill(next); private var plain = ByteArray(0); private var at = 0; private var index = 0; private var ended = false
        private fun fill(b: ByteArray): Int { var n = 0; while (n < b.size) { val r = from.read(b, n, b.size - n); if (r < 0) break; n += r }; return n }
        private fun more(): Boolean {
            if (ended) return false
            val t = now; now = next; next = t; val n = left; left = if (n == now.size) fill(next) else 0
            val last = left == 0
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, ByteBuffer.allocate(12).put(salt).putInt(index).array()))
            c.updateAAD("hyoka|$id|$index|${if (last) 1 else 0}".toByteArray())
            plain = c.doFinal(now, 0, n); at = 0; index++; ended = last
            return true
        }
        override fun read(): Int { while (at >= plain.size) if (!more()) return -1; return plain[at++].toInt() and 255 }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            while (at >= plain.size) if (!more()) return -1
            val n = minOf(len, plain.size - at); plain.copyInto(b, off, at, at + n); at += n; return n
        }
    }

    private val client by lazy { createOkHttpClientBuilder().readTimeout(40, TimeUnit.SECONDS).followRedirects(true).cache(null).build() }
    private fun pull(url: String, to: File, progress: (Float) -> Unit) {
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (r.code != 200) throw IOException("HTTP ${r.code}")
            val all = r.body.contentLength(); var got = 0L; var told = 0L
            r.body.byteStream().use { i -> to.outputStream().use { o ->
                val b = ByteArray(64 * 1024)
                while (true) {
                    val n = i.read(b); if (n < 0) break
                    o.write(b, 0, n); got += n
                    if (got > MOST) throw IOException("too big")
                    if (all > 0 && got - told > all / 100) { told = got; progress((got.toFloat() / all).coerceIn(0f, 1f)) }
                }
            } }
            if (all > 0 && got != all) throw IOException("cut at $got of $all")
        }
    }
}
