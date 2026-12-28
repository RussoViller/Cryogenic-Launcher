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
package com.russoviller.cryogenic.live

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * O lugar da tela do jogo no vídeo da live, num formato. [zoom] 1 é o tamanho em que ela cabe inteira; [x] e [y] são o centro dela, em
 * frações do vídeo. Vale para o celular deitado, que é como o jogo fica: em pé, a tela do celular continua inteira no meio.
 */
data class LiveScreen(val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f) {
    /** Do jeito que o Android põe: inteira, no meio do vídeo. */
    val still: Boolean get() = abs(zoom - 1f) < 0.002f && abs(x - 0.5f) < 0.0005f && abs(y - 0.5f) < 0.0005f

    /** Esquerda, topo, largura e altura no vídeo, em frações dele. As proporções são largura / altura. */
    fun on(video: Float, screen: Float): FloatArray {
        val w = (if (screen >= video) 1f else screen / video) * zoom; val h = (if (screen >= video) video / screen else 1f) * zoom
        return floatArrayOf(x - w / 2f, y - h / 2f, w, h)
    }

    internal fun toJson(): JSONObject = JSONObject().put("zoom", zoom.toDouble()).put("x", x.toDouble()).put("y", y.toDouble())

    companion object {
        const val MIN_ZOOM = 0.25f
        const val MAX_ZOOM = 6f
        val HOME = LiveScreen()

        /** Enche o vídeo todo, sem faixa preta nenhuma. */
        fun fill(video: Float, screen: Float): LiveScreen = LiveScreen(zoom = maxOf(screen / video, video / screen).coerceAtMost(MAX_ZOOM))

        internal fun fromJson(o: JSONObject?): LiveScreen {
            fun read(key: String, or: Double) = (o?.optDouble(key, or) ?: or).let { if (it.isFinite()) it.toFloat() else or.toFloat() }
            return LiveScreen(read("zoom", 1.0).coerceIn(MIN_ZOOM, MAX_ZOOM), read("x", 0.5).coerceIn(-3f, 4f), read("y", 0.5).coerceIn(-3f, 4f))
        }

        /**
         * De que tamanho pedir a tela do celular ao Android para ela ocupar [box] (ver [on]) num vídeo de [videoW] x [videoH]: um pixel para
         * cada pixel do vídeo, sem passar do que a tela tem de verdade. Assim, ampliada, ela não fica borrada.
         */
        internal fun capture(box: FloatArray, videoW: Int, videoH: Int, screenW: Int, screenH: Int): Pair<Int, Int> {
            val wide = (box[2] * videoW).coerceIn(160f, maxOf(screenW, 160).toFloat())
            fun even(v: Float) = ((v / 2f).roundToInt() * 2).coerceAtLeast(2)
            return even(wide) to even(wide * screenH / screenW)
        }
    }
}
