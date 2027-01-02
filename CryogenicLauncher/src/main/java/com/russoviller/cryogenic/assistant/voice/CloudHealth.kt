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

package com.russoviller.cryogenic.assistant.voice

import kotlin.math.min

/**
 * Como anda a voz na nuvem, para todo mundo que usa ela. O plano grátis do Fish Audio não promete rapidez: uma frase atrasada não quer
 * dizer que ele caiu, e trocar de voz por causa dela deixava o inglês e o chinês (em que ainda não há fala guardada) sempre na voz do
 * aparelho. Ela só descansa da nuvem quando o serviço recusa, a internet cai ou várias falas seguidas não chegam a tempo.
 */
internal object CloudHealth {
    private const val FIRST_MS = 45_000L
    private const val MOST_MS = 10 * 60_000L
    /** falas seguidas que alguém esperou e não chegaram a tempo */
    private const val LATES = 3
    /** chegando em até isto (segundos + segundos por segundo de som) o serviço está respondendo */
    private const val START = 6f
    private const val PER_SEC = 1.6f

    @Volatile private var until = 0L
    private var rest = FIRST_MS
    @Volatile private var lates = 0

    /** Não vale a pena esperar por ela agora. */
    val down: Boolean get() = System.currentTimeMillis() < until

    /** Quanto do tempo normal vale esperar por ela: depois de um atraso, um pouco menos. */
    val trust: Float get() = 1f - 0.3f * lates

    /** Uma fala que alguém esperava ouvir não chegou a tempo. Volta true se com esta ela passou a estar fora do ar. */
    @Synchronized fun late(): Boolean = if (down || ++lates < LATES) false else failed()

    /**
     * Caiu; [refused] = a chave ou os créditos foram recusados; [pause] = quanto o serviço pediu para esperar, em ms. Volta true se até
     * agora ela estava bem.
     */
    @Synchronized fun failed(refused: Boolean = false, pause: Long = 0L): Boolean {
        val news = !down; lates = 0
        if (refused) rest = MOST_MS
        until = maxOf(until, System.currentTimeMillis() + maxOf(rest, pause))
        if (news) rest = min(rest * 2, MOST_MS)
        return news
    }

    /** Uma frase de [sound] segundos chegou em [took] segundos. Devagar ou não, ela chegou: só não serve para dizer que a nuvem voltou. */
    @Synchronized fun worked(sound: Float, took: Float) { if (took <= START + PER_SEC * sound) { until = 0L; rest = FIRST_MS; lates = 0 } }

    /** O que deu errado, do jeito que o serviço respondeu: limite com hora para voltar, recusa, queda ou só demora. */
    fun failed(t: Throwable): Boolean = when {
        t is CloudTts.Refused -> failed(refused = true)
        t is CloudTts.Busy && t.waitMs > 0L -> failed(pause = t.waitMs)
        t is CloudTts.Busy || t is CloudTts.Late || t is java.net.SocketTimeoutException -> late()
        else -> failed()
    }

    /** O limite do plano encheu com as falas adiantadas: quem falar antes de [ms] já sai na voz do aparelho. */
    @Synchronized fun pause(ms: Long) { until = maxOf(until, System.currentTimeMillis() + ms) }

    @Synchronized fun reset() { until = 0L; rest = FIRST_MS; lates = 0 }
}
