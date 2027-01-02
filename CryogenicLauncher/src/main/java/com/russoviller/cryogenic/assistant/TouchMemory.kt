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

import com.russoviller.cryogenic.assistant.closet.HyokaLook
import kotlin.random.Random

/**
 * Escolhe a reação de cada toque nela. Nunca a mesma duas vezes seguidas no mesmo lugar; e, na cabeça, quem acabou de ser cutucada
 * já sabe quem foi: "quem tocou na minha cabeça?" só volta depois que a pessoa a deixa em paz um tempinho.
 */
internal class TouchMemory(private val random: Random = Random.Default) {
    private val last = HashMap<HyokaLines.Spot, Int>()
    private val at = HashMap<HyokaLines.Spot, Long>()
    /** sorteada antes, para a voz dela já ficar pronta */
    private val planned = HashMap<HyokaLines.Spot, Int>()

    /** a skin e o chapéu de agora: cada um tem os toques dele */
    var look = HyokaLook.ORIGINAL; private set
    var hat = false; private set
    fun dressed(look: HyokaLook, hat: Boolean) {
        if (look == this.look && hat == this.hat) return
        this.look = look; this.hat = hat; last.clear(); at.clear(); planned.clear()
    }

    /** [ready] = a voz desta fala sai na hora? Entre as que podem sair agora, uma pronta passa na frente da sorteada. */
    fun next(spot: HyokaLines.Spot, lang: Lang, now: Long, ready: (String) -> Boolean = { true }): HyokaLines.Touch {
        val list = HyokaLines.touches(spot, lang, look)
        val calm = at[spot].let { it == null || now - it !in 0..CALM_MS }
        val drawn = if (opens(spot) && (calm || last[spot] == null)) 0 else plan(spot, list.size)
        val i = if (ready(list[drawn].text)) drawn else pool(spot, list.size).filter { ready(list[it].text) }.ifEmpty { listOf(drawn) }.random(random)
        last[spot] = i; at[spot] = now; planned.remove(spot)
        return list[i]
    }

    /** As falas que podem sair no próximo toque de cada lugar. */
    fun upcoming(lang: Lang): List<String> = HyokaLines.spots(look, hat).flatMap { spot ->
        val list = HyokaLines.touches(spot, lang, look)
        listOfNotNull(plan(spot, list.size), 0.takeIf { opens(spot) }).distinct().map { list[it].text }
    }

    private fun plan(spot: HyokaLines.Spot, size: Int): Int = planned.getOrPut(spot) { pool(spot, size).random(random) }
    private fun pool(spot: HyokaLines.Spot, size: Int) = ((if (spot == HyokaLines.Spot.HEAD) 1 else 0) until size).filter { it != last[spot] }

    /** a fala número 0 pode ser a próxima? Na cabeça é a de quem não sabe quem foi; no cabelo e nos pés por trás, a da primeira vez */
    private fun opens(spot: HyokaLines.Spot) = when (spot) { HyokaLines.Spot.HEAD -> last[spot] != 0; HyokaLines.Spot.HAIR, HyokaLines.Spot.HEEL, HyokaLines.Spot.HAT_BACK -> last[spot] == null; else -> false }

    private companion object { const val CALM_MS = 35_000L }
}
