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

package com.russoviller.cryogenic.terracotta.profile

import androidx.annotation.DrawableRes
import com.russoviller.cryogenic.BuildKeys
import com.russoviller.cryogenic.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Por qual programa cada pessoa da sala joga. */
enum class PlayerLauncher(val title: String, @param:DrawableRes val iconRes: Int) {
    CRYOGENIC(BuildKeys.LAUNCHER_NAME, R.drawable.img_hud_cryogenic),
    POJARUSH("PojaRush", R.drawable.img_hud_pojarush),

    /** Qualquer outro: o programa Terracotta do PC ou outro launcher que usa o mesmo núcleo. */
    TERRACOTTA("Terracotta", R.drawable.ic_cryo_terracotta);

    companion object {
        /** O núcleo que o PojaRush baixa (o do FoldCraftLauncher). Sozinho não prova nada: outros launchers usam o mesmo. */
        private const val POJARUSH_CORE = "Terracotta 050b551"
        private val RELEASE = Regex("""^Terracotta\s+v?(\d+(?:\.\d+)+[0-9A-Za-z.\-]*)""", RegexOption.IGNORE_CASE)

        fun of(profile: TerracottaProfile, seen: Map<String, PojarushPlayers.Seen>): PlayerLauncher = when {
            PlayerDevices.isCryogenic(profile) -> CRYOGENIC
            //o PojaRush só existe no celular: no PC, é alguém com o mesmo nome
            PlayerDevices.of(profile) == PlayerDevice.PC -> TERRACOTTA
            seen[profile.name] == PojarushPlayers.Seen.PLAYING -> POJARUSH
            //entrou na sala antes de abrir o jogo: o nome é de lá e o núcleo também
            seen[profile.name] == PojarushPlayers.Seen.HAS && profile.vendor.startsWith(POJARUSH_CORE, ignoreCase = true) -> POJARUSH
            else -> TERRACOTTA
        }

        /** O nome para mostrar: do Terracotta, com a versão quando ela diz alguma coisa (as de celular só têm o código da compilação). */
        fun label(launcher: PlayerLauncher, vendor: String): String =
            if (launcher != TERRACOTTA) launcher.title else RELEASE.find(vendor.trim())?.let { "${launcher.title} ${it.groupValues[1]}" } ?: launcher.title
    }
}

/**
 * Quem da sala joga pelo PojaRush. O servidor dele responde isso a quem perguntar (é o mesmo que põe o ícone no nick dentro do jogo):
 * vão só os nomes que estão na sala, nada sobre quem pergunta.
 */
object PojarushPlayers {
    /** [PLAYING] = está jogando por ele agora; [HAS] = o nome é de alguém que tem ele. */
    enum class Seen { PLAYING, HAS }

    private const val CONFIG = "https://raw.githubusercontent.com/WandersTest3/Pojarush_Test3/donors/config.json"
    private const val SERVER = "https://pojarush-backend.wanderstest3.workers.dev"
    private val API = Regex(""""api"\s*:\s*"(https://[^"\s]+)"""")
    private val NAME = Regex("[A-Za-z0-9_]{2,16}")
    private const val YES_MS = 4 * 60_000L
    private const val NO_MS = 20_000L
    private const val NO_MOST_MS = 5 * 60_000L
    private const val WAIT_MS = 30_000L
    private const val WAIT_MOST_MS = 10 * 60_000L

    private class Known(var until: Long, var no: Long)

    private val _seen = MutableStateFlow<Map<String, Seen>>(emptyMap())
    val seen = _seen.asStateFlow()
    private val known = HashMap<String, Known>()
    private var api: String? = null
    private var quietUntil = 0L
    private var trouble = WAIT_MS

    internal var request: (url: String, body: String?) -> String = ::send

    /** Pergunta pelos nomes ainda sem resposta, ou com a resposta velha. Pode ser chamado à vontade. */
    suspend fun look(names: List<String?>, now: Long = System.currentTimeMillis()) {
        if (now < quietUntil) return
        val ask = names.filterNotNull().distinct().filter { NAME.matches(it) && (known[it]?.until ?: 0L) <= now }.take(100)
        if (ask.isEmpty()) return
        val answer = withContext(Dispatchers.IO) {
            runCatching {
                val to = api ?: (runCatching { API.find(request(CONFIG, null))?.groupValues?.get(1) }.getOrNull() ?: SERVER).also { api = it }
                read(request("$to/players", ask.joinToString(",", """{"text":true,"names":[""", "]}") { """["$it",""]""" }))
            }.getOrNull()
        }
        if (answer == null) {
            //o endereço pode ter mudado: da próxima vez ele é lido de novo
            api = null; quietUntil = now + trouble; trouble = (trouble * 2).coerceAtMost(WAIT_MOST_MS)
            return
        }
        trouble = WAIT_MS
        for (name in ask) {
            val k = known.getOrPut(name) { Known(0L, 0L) }
            if (answer[name] == Seen.PLAYING) { k.no = 0L; k.until = now + YES_MS }
            else { k.no = if (k.no == 0L) NO_MS else (k.no * 2).coerceAtMost(NO_MOST_MS); k.until = now + k.no }
        }
        _seen.value = _seen.value - ask.toSet() + answer.filterKeys { it in ask }
    }

    /** Uma linha por nome que o servidor conhece: nome, 1 = jogando agora, e a aparência, separados por tabulação. */
    internal fun read(text: String): Map<String, Seen> = text.lineSequence().map { it.trim().split('\t') }.filter { it.size >= 2 }
        .associate { it[0] to if (it[1] == "1") Seen.PLAYING else Seen.HAS }

    internal fun forget() {
        known.clear(); _seen.value = emptyMap(); api = null; quietUntil = 0L; trouble = WAIT_MS
    }

    private fun send(url: String, body: String?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", "CryogenicLauncher")
            if (body != null) {
                c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readNBytesCompat(256 * 1024) }.toString(Charsets.UTF_8)
        } finally {
            c.disconnect()
        }
    }

    private fun java.io.InputStream.readNBytesCompat(most: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(4096)
        while (out.size() < most) { val n = read(buf); if (n < 0) break; out.write(buf, 0, n) }
        return out.toByteArray()
    }
}
