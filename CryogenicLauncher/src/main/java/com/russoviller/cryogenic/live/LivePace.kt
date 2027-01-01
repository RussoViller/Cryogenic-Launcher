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

/** O que o sistema diz da conexão da live agora: ida e volta (µs) e a velocidade em que ela entrega (bytes/s, 0 = não dá para saber). */
internal class LiveNet(val rttUs: Long, val minRttUs: Long, val deliveryBytes: Long)

/**
 * Quanto a live pode mandar sem subir o ping do jogo.
 *
 * O que sai do celular passa por uma fila só (Wi-Fi, roteador, antena): a live e o jogo entram nela juntos. Quando a live manda mais do
 * que a internet leva, ou manda um quadro inteiro de uma vez, essa fila cresce e o pacote do jogo espera atrás dela: é o ping subindo,
 * mesmo com a qualidade baixa. Aqui a live mede essa espera (a ida e volta da própria conexão, comparada com a menor) e cede antes
 * de a fila crescer; quando sobra internet, volta aos poucos à qualidade escolhida. [top] e [audio] em bits por segundo.
 */
internal class LivePace(val top: Int, private val audio: Int) {
    /** bits por segundo para o vídeo */
    var video = top; private set
    /** o máximo que sai por segundo (bytes), contando o som: um quadro grande sai espalhado, não numa rajada */
    val paceBytes: Int get() {
        val smooth = (video + audio) * SPREAD
        return (minOf(smooth, room * 0.95f).coerceAtLeast((video + audio) * 1.08f) / 8f).toInt()
    }
    /** a fila cresceu na última medida? */
    var crowded = false; private set

    /** o que a internet aguentou na última vez que encheu (bits/s): sobe devagar enquanto está tudo calmo */
    private var room = Float.MAX_VALUE
    private var baseUs = 0f
    private var calmMs = 0L
    private var holdMs = 0L
    private val floor = (top * 0.15f).toInt().coerceAtLeast(FLOOR).coerceAtMost(top)

    /** Uma medida, a cada [dtMs]. [backlogMs] = quanto de live está esperando no celular para sair. */
    fun step(net: LiveNet?, backlogMs: Int, dtMs: Int) {
        var late = 0f; var limit = 0f
        if (net != null && net.rttUs > 0) {
            val rtt = net.rttUs.toFloat()
            val least = if (net.minRttUs > 0) minOf(rtt, net.minRttUs.toFloat()) else rtt
            baseUs = when {
                baseUs <= 0f -> least
                rtt < baseUs -> rtt
                //a rota mudou (ou a espera não é da live): a referência acompanha devagar
                else -> baseUs + (rtt - baseUs) * (dtMs / DRIFT_MS)
            }
            late = rtt - baseUs; limit = maxOf(LATE_US, baseUs * 0.3f)
        }
        holdMs = (holdMs - dtMs).coerceAtLeast(0)
        crowded = limit > 0f && late > limit || backlogMs > BACKLOG_MS
        if (crowded) {
            calmMs = 0
            //espera o último corte fazer efeito antes de cortar de novo
            if (holdMs > 0) return
            val now = (video + audio).toFloat(); val went = (net?.deliveryBytes ?: 0L) * 8f
            room = minOf(room, if (went > 0f) went.coerceIn(now * 0.3f, now * SPREAD) else now * 0.95f)
            val cut = if (late > limit * 3f || backlogMs > BACKLOG_MS * 2) 0.65f else 0.85f
            video = minOf(video * cut, room * 0.82f - audio).toInt().coerceIn(floor, top)
            holdMs = (HOLD_MS + baseUs / 500f).toLong()
            return
        }
        //ainda há fila, mas pouca: fica como está
        if (limit > 0f && late > limit * 0.5f) return
        calmMs += dtMs
        if (room == Float.MAX_VALUE) { video = (video * (1f + 0.04f * dtMs / 1000f)).toInt().coerceIn(floor, top); return }
        //quanto mais tempo calmo, mais rápido procura espaço
        val grow = (0.004f * Math.pow(2.0, calmMs / 12_000.0).toFloat()).coerceAtMost(0.06f) * dtMs / 1000f
        room *= 1f + grow
        if (room * 0.82f - audio > top * 1.25f) room = Float.MAX_VALUE
        else video = minOf(video * (1f + 0.08f * dtMs / 1000f) + 1f, room * 0.82f - audio).toInt().coerceIn(floor, top)
    }

    companion object {
        private const val SPREAD = 1.35f
        private const val FLOOR = 350_000
        private const val LATE_US = 40_000f
        private const val BACKLOG_MS = 1_200
        private const val HOLD_MS = 500f
        private const val DRIFT_MS = 25_000f
    }
}
