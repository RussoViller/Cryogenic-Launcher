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

import com.google.android.filament.Scene
import com.google.android.filament.gltfio.FilamentAsset

/**
 * A cortina de praia: fechada em volta dela na entrada, e provador quando ela troca de roupa. O pano tem ossos; as animações são as do
 * curtain.glb: "still" (fechada, com a brisa), "open" (as duas metades correm até atrás dela) e "rise" (ela sobe e some). Para fechar e
 * descer, são as mesmas de trás para a frente.
 */
internal class CompanionCurtain(private val asset: FilamentAsset) {
    enum class Move { GONE, DOWN, CLOSE, CLOSED, OPEN, OPENED, UP }

    private val anims = HashMap<String, Int>()
    private var shown = false
    private var from = 0f
    var move = Move.GONE; private set

    init { asset.instance.animator.let { a -> for (i in 0 until a.animationCount) anims[a.getAnimationName(i)] = i } }

    fun go(move: Move, now: Float) { if (this.move != move) { this.move = move; from = now } }
    /** segundos desde que o movimento de agora começou */
    fun since(now: Float) = now - from

    /** Este quadro: o pano no lugar, e dentro ou fora da cena. Cada movimento que acaba passa sozinho para o seguinte. */
    fun step(scene: Scene, now: Float) {
        val u = now - from
        when (move) {
            Move.DOWN -> if (u >= DOWN) { go(Move.CLOSE, now); return step(scene, now) }
            Move.CLOSE -> if (u >= CLOSE) go(Move.CLOSED, now)
            Move.OPEN -> if (u >= length("open")) go(Move.OPENED, now)
            Move.UP -> if (u >= length("rise")) go(Move.GONE, now)
            else -> Unit
        }
        val visible = move != Move.GONE
        if (visible) {
            val t = now - from
            when (move) {
                Move.DOWN -> pose("rise", length("rise") * (1f - soft(t / DOWN)))
                //o balanço do fim do abrir fica de fora: fechando, ela corre direto
                Move.CLOSE -> pose("open", SWEPT * (1f - soft(t / CLOSE)))
                Move.CLOSED -> pose("still", t % length("still"))
                Move.OPEN -> pose("open", t)
                Move.OPENED -> pose("open", length("open"))
                Move.UP -> pose("rise", t)
                Move.GONE -> Unit
            }
        }
        if (visible != shown) { if (visible) scene.addEntities(asset.entities) else scene.removeEntities(asset.entities); shown = visible }
    }

    fun leave(scene: Scene) { if (shown) scene.removeEntities(asset.entities); shown = false; move = Move.GONE }

    private fun length(name: String) = anims[name]?.let { asset.instance.animator.getAnimationDuration(it) } ?: 1f
    private fun pose(name: String, at: Float) {
        val a = asset.instance.animator; val i = anims[name] ?: return
        //exatamente no fim o Animator volta para o começo
        a.applyAnimation(i, at.coerceIn(0f, a.getAnimationDuration(i) - 0.002f)); a.updateBoneMatrices()
    }
    private fun soft(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

    companion object {
        private const val DOWN = 0.85f
        private const val CLOSE = 1.10f
        /** em que ponto do "open" o pano já chegou lá atrás */
        private const val SWEPT = 1.75f
        /** descer e fechar */
        const val SHUT_TIME = DOWN + CLOSE
    }
}
