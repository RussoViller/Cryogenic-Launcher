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

package com.russoviller.cryogenic.assistant

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * O menu das versões que ela abre do lado dela na sala: as do modpack, para instalar, ou as da pessoa, para abrir. Com mais de
 * [VISIBLE], ela passa a lista até achar a pedida. Quem manda é a mão dela (ver [MenuHand]); o menu acompanha.
 */
class VersionMenu(val kind: Kind, val rows: List<Row>, val target: Int) {
    enum class Kind { PACK, MINE }
    /** [icon] = o endereço do ícone do modpack ou a versão instalada; [note] = o que vai embaixo do nome (loader, versão do modpack) */
    class Row(val id: String, val name: String, val note: String, val icon: Any?)
    /** [PICKED] = tocou nela (instalando, é quando o botão Instalar aparece); [WORKING] = já está instalando ou abrindo */
    enum class State { LOOKING, PICKED, WORKING }

    var state by mutableStateOf(State.LOOKING)
    /** o ícone do modpack, quando ele chega depois do menu */
    var icon by mutableStateOf<String?>(null)
    /** quantas passadas e quantas vezes ela já foi tocar, e quantas o dedo já encostou */
    var step by mutableIntStateOf(0)
    var aims by mutableIntStateOf(0)
    var taps by mutableIntStateOf(0)
    /** o primeiro cartão à vista depois de cada passada */
    val stops: IntArray = route(rows.size, target)
    /** para que lado vai cada passada: 1 = desce a lista, -1 = volta */
    val ways: IntArray = IntArray(stops.size) { if (stops[it] >= (if (it == 0) 0 else stops[it - 1])) 1 else -1 }

    companion object {
        /** quantas cabem sem rolar */
        const val VISIBLE = 3
        /** uma passada de dedo, e quando nela a lista começa a andar; quanto ela leva mirando até encostar (moods: menus.py) */
        const val SWIPE = 0.80f
        const val FLICK = 0.18f
        const val REACH = 0.42f

        /** O caminho até a versão pedida, que para no meio do menu. Se ela está logo no começo, a mão passa um pouco dela, percebe e volta. */
        internal fun route(size: Int, target: Int): IntArray {
            val last = size - VISIBLE; if (last <= 0) return IntArray(0)
            val end = (target - 1).coerceIn(0, last)
            if (end >= 2) { val n = (1 + (end + 1) / 3).coerceIn(2, 4); return IntArray(n) { Math.round(end * (it + 1f) / n) } }
            val far = minOf(last, end + if (size > 8) 6 else 3)
            return if (far == end) intArrayOf(end) else if (far > 3) intArrayOf((far + 1) / 2, far, end) else intArrayOf(far, end)
        }
    }
}

/**
 * A mão dela no menu. Com ela em cena, o menu aparece, anda e é tocado nos avisos do 3D; sem ela (ou se ela não puder se mexer agora), ele
 * faz a mesma coisa sozinho, no mesmo ritmo.
 */
internal class MenuHand(private val stage: StageActor?, private val menu: VersionMenu, private val show: (VersionMenu) -> Unit) {
    private val found = CompletableDeferred<Unit>()
    private val shown = CompletableDeferred<Unit>()
    private var touched = CompletableDeferred<Unit>()
    private val waving = CompletableDeferred<Unit>()
    private var acting = false

    fun cue(name: String) {
        when (name) {
            "menu" -> { show(menu); shown.complete(Unit) }
            "swipe" -> if (menu.step < menu.stops.size) menu.step++
            "found" -> found.complete(Unit)
            "aim" -> menu.aims++
            "pick" -> { menu.taps++; touched.complete(Unit) }
            "bye" -> waving.complete(Unit)
        }
    }

    /** Abre o menu e volta quando ele já está na tela; [begin] põe ela em cena (false = ela não pode agora). */
    suspend fun open(begin: (StageActor) -> Boolean) {
        acting = stage != null && begin(stage)
        if (acting) withTimeoutOrNull(4_000) { shown.await() }
        if (!shown.isCompleted) { if (!acting) delay(250); cue("menu") }
    }

    /** Passa a lista até achar. */
    suspend fun search() {
        if (acting) withTimeoutOrNull(3_500 + menu.stops.size * 1_100L) { found.await() }
        else { delay(900); while (menu.step < menu.stops.size) { cue("swipe"); delay((VersionMenu.SWIPE * 1000).toLong()) } }
        //uma passada que se perdeu não pode deixar a versão errada na frente do dedo
        menu.step = menu.stops.size
    }

    /** Toca (na versão achada ou no botão Instalar); [bye] = já emenda na despedida. Volta quando o dedo encosta. */
    suspend fun touch(bye: Boolean = false, kiss: Boolean = false) {
        touched = CompletableDeferred()
        val here = touched
        if (acting) { stage!!.pick(bye, kiss); withTimeoutOrNull(3_000) { here.await() } }
        if (!here.isCompleted) { if (!acting) { cue("aim"); delay((VersionMenu.REACH * 1000).toLong()) }; cue("pick") }
    }

    /** Espera ela começar o tchauzinho; false = ela não está em cena. */
    suspend fun waving(): Boolean { if (acting) withTimeoutOrNull(3_000) { waving.await() }; return acting }
}
