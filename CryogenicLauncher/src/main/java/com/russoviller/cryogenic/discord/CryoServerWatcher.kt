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

package com.russoviller.cryogenic.discord

import android.content.Context
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.bridge.GameLogHub
import com.russoviller.cryogenic.bridge.LoggerBridge
import com.russoviller.cryogenic.setting.AllSettings

/**
 * Descobre em que servidor a pessoa está e atualiza o Discord.
 *
 * Quem conta é o próprio jogo, pelo CryoBridge ([fromGame]). Onde ele não está (versões antes da 1.14.4, ou os nomes do jogo ainda por
 * baixar), sobra o log, que a maioria das versões não avisa quando alguém sai de um servidor: era por isso que o status continuava nele.
 *
 * O Minecraft escreve no log:
 *  - `Connecting to <endereço>, <porta>` ao entrar em um servidor (todas as versões);
 *  - `Starting integrated minecraft server` ao abrir um mundo um jogador;
 *  - `Stopping server`, `Stopping!`, `Client disconnected...`, `Disconnected from server`,
 *    `Lost connection`... ao sair (nem toda versão escreve algo ao sair de um servidor).
 *
 * O log chega em pedaços que podem cortar uma linha no meio: cada pedaço é lido junto com o
 * final do anterior.
 */
object CryoServerWatcher {
    private val CONNECT = Regex("""Connecting to ([^\s,]+),\s*(\d{1,5})""")
    private val SINGLEPLAYER = listOf("Starting integrated minecraft server")
    private val LEAVE = listOf(
        "Stopping server",
        "Stopping!",
        "Client disconnected with reason",
        "Disconnected from server",
        "Lost connection",
        "Disconnecting from server",
        "Connection closed",
        "Failed to connect",
        "Can't connect to server",
        "Couldn't connect to server"
    )

    private sealed interface Place {
        data object Menu : Place
        data object Singleplayer : Place
        data class Server(val label: String, val icon: String?) : Place
    }

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var menuState: String = ""
    @Volatile
    private var place: Place = Place.Menu
    private var tail = ""
    private var started = false
    /** O jogo está contando: o log não é mais olhado. */
    @Volatile
    private var told = false

    private val listener = LoggerBridge.EventLogListener { chunk -> onChunk(chunk) }

    /**
     * Começa a acompanhar o log. [menuState] é o texto normal do Discord (versão e loader),
     * usado enquanto a pessoa não está em nenhum mundo.
     */
    fun start(context: Context, menuState: String) {
        //os textos saem no idioma do Launcher
        appContext = CryoDiscordPresence.inLauncherLanguage(context)
        this.menuState = menuState
        place = Place.Menu
        tail = ""
        told = false
        if (!started) {
            started = true
            GameLogHub.addWatcher(listener)
        }
    }

    private fun showServer(): Boolean = runCatching { AllSettings.cryoDiscordShowServer.getValue() }.getOrDefault(true)

    /** Vale a pena o jogo contar? */
    fun wanted(): Boolean = showServer() && runCatching { AllSettings.cryoDiscordPresence.getValue() }.getOrDefault(false)

    /** Uma linha "W" do CryoBridge: menu, mundo próprio ou servidor, na hora em que muda. */
    fun fromGame(kind: String, address: String) {
        val ctx = appContext
        val next = when (kind) {
            "menu" -> Place.Menu
            "single" -> Place.Singleplayer
            "lan" -> Place.Server(ctx?.getString(R.string.cryo_discord_server_lan) ?: "LAN", null)
            "private" -> Place.Server(ctx?.getString(R.string.cryo_discord_server_private) ?: "Private server", null)
            "server" -> {
                val (host, port) = split(address)
                server(host, port)
            }
            else -> {
                logI("The game could not tell where the player is; following the game log instead")
                told = false
                return
            }
        }
        if (!told) logI("The game itself tells where the player is")
        told = true
        go(next, "game")
    }

    /** O jogo soltou a ligação (está fechando, ou ela caiu): sobra o log. */
    fun gameLinkLost() { told = false }

    /** "a.com:25570" -> a.com e 25570. Um IPv6 sem colchetes tem vários ":" e nenhuma porta. */
    internal fun split(address: String): Pair<String, String> {
        val a = address.trim()
        if (a.startsWith("[")) return a.substringAfter('[').substringBefore(']') to a.substringAfter("]:", "")
        return if (a.count { it == ':' } == 1) a.substringBefore(':') to a.substringAfter(':') else a to ""
    }

    private fun logI(msg: String) { runCatching { com.russoviller.cryogenic.utils.logging.Logger.info("CryoServerWatcher", msg) } }

    /** Muda o lugar; o mesmo de novo não faz nada. */
    private fun go(next: Place, source: String) {
        if (next == place) return
        place = next
        //o endereço de um servidor com IP não vai nem para o log: "server" já trocou por um nome neutro
        logI("Discord ($source): $next")
        publish()
    }

    private fun onChunk(chunk: String) {
        if (told || chunk.isEmpty()) return
        val text = tail + chunk
        tail = if (text.length > 240) text.substring(text.length - 240) else text
        // filtro barato antes das buscas
        if (!text.contains("onnect") && !text.contains("Stopping") && !text.contains("integrated") && !text.contains("ost connection")) return

        var next: Place? = null
        var lastIndex = -1
        CONNECT.findAll(text).lastOrNull()?.let { m ->
            if (m.range.first >= lastIndex) {
                lastIndex = m.range.first
                next = server(m.groupValues[1], m.groupValues[2])
            }
        }
        SINGLEPLAYER.forEach { key ->
            val i = text.lastIndexOf(key)
            if (i > lastIndex) { lastIndex = i; next = Place.Singleplayer }
        }
        LEAVE.forEach { key ->
            val i = text.lastIndexOf(key)
            if (i > lastIndex) { lastIndex = i; next = Place.Menu }
        }
        val target = next ?: return
        // o mesmo trecho pode ser lido de novo junto com o próximo pedaço: só age quando muda
        if (target == place) return
        // limpa o que já foi tratado para não repetir
        tail = ""
        go(target, "log")
    }

    /**
     * Endereço que vai para o Discord. IPs e redes locais não são mostrados, e só servidores
     * com domínio público têm o ícone buscado.
     */
    private fun server(rawHost: String, rawPort: String): Place.Server {
        val host = rawHost.trim().trimEnd('.').lowercase()
        val ctx = appContext
        val isIp = host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}""")) || host.contains(':')
        val local = host == "localhost" || host.endsWith(".local") || host.endsWith(".lan") ||
            host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("127.") ||
            Regex("""^172\.(1[6-9]|2\d|3[01])\.""").containsMatchIn(host)
        val validDomain = host.contains('.') && host.matches(Regex("""[a-z0-9._-]+"""))
        return when {
            local -> Place.Server(ctx?.getString(R.string.cryo_discord_server_lan) ?: "LAN", null)
            isIp -> Place.Server(ctx?.getString(R.string.cryo_discord_server_private) ?: "Private server", null)
            rawPort.isNotEmpty() && rawPort != "25565" -> "$host:$rawPort".let { Place.Server(it, it.takeIf { validDomain }) }
            else -> Place.Server(host, host.takeIf { validDomain })
        }
    }

    private fun publish() {
        val ctx = appContext ?: return
        val state = when (val p = place) {
            Place.Menu -> menuState
            Place.Singleplayer -> if (showServer()) ctx.getString(R.string.cryo_discord_state_singleplayer) else menuState
            is Place.Server -> if (showServer()) ctx.getString(R.string.cryo_discord_state_server, p.label) else menuState
        }
        val icon = (place as? Place.Server)?.icon?.takeIf { showServer() }
        CryoDiscordPresence.updatePlayingState(state, icon)
    }
}
