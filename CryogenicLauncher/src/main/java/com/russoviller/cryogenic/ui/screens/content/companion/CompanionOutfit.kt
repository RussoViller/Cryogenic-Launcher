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

package com.russoviller.cryogenic.ui.screens.content.companion

import com.russoviller.cryogenic.assistant.closet.HyokaLook
import com.russoviller.cryogenic.assistant.closet.HyokaPack

/** O que ela veste. [pack] = os arquivos da skin e do chapéu, já abertos (null = a Hyoka de sempre, que vem no app). */
class CompanionOutfit(look: HyokaLook, hat: Boolean, val pack: HyokaPack?) {
    //sem o pacote não tem o que vestir: fica a de sempre
    val look: HyokaLook = if (pack == null) HyokaLook.ORIGINAL else look
    val hat: Boolean = hat && pack != null

    companion object {
        /** os arquivos dentro do pacote */
        const val MODEL = "hyoka.glb"
        const val BODY = "body.bin"
        const val FIGURE = "figure.txt"
        const val FACE = "face/"
        const val HAT = "hat.glb"
        const val CURTAIN = "curtain.glb"
    }
}

/** O que muda no comportamento dela de uma skin para a outra. */
internal class CompanionWays(
    /** tocar no corpo dela: um pulo de cada vez */
    val jumps: List<String>,
    /** o que ela faz sozinha, parada */
    val idles: List<String>,
    /** entra sentada na poltrona; senão, é a cortina que se abre e ela ainda está se arrumando */
    val sofa: Boolean
) {
    companion object {
        private val ORIGINAL = CompanionWays(listOf("jump", "jump_b"), listOf("look_around", "idle_b", "idle_hand_l", "idle_hand_r", "count", "look_up"), true)
        private val SUMMER = CompanionWays(listOf("sun_jump_star", "sun_jump_spin", "sun_jump_wave"), listOf("look_around", "sun_look", "sun_fan", "sun_sand", "sun_stretch"), false)
        fun of(look: HyokaLook) = when (look) { HyokaLook.ORIGINAL -> ORIGINAL; HyokaLook.SUMMER -> SUMMER }
    }
}
