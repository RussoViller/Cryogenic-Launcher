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
 * Como anda a voz na nuvem, para todo mundo que usa ela. Um serviço lotado não recusa nada: ele demora (em 31/12/2026 o plano grátis
 * do Fish Audio chegou a levar mais de um minuto para 3 segundos de fala), e cada fala dela esperava de novo até desistir. Agora a
 * primeira que atrasa avisa as outras, e a voz do aparelho assume até o serviço responder rápido de novo.
 */
internal object CloudHealth {
    private const val FIRST_MS = 90_000L
    private const val MOST_MS = 10 * 60_000L
    /** uma frase que leva mais que isto (segundos + segundos por segundo de som) não serve para conversar */
    private const val START = 2.5f
    private const val PER_SEC = 1.1f

    @Volatile private var until = 0L
    private var rest = FIRST_MS

    /** Falhou ou atrasou há pouco: não vale esperar por ela. */
    val down: Boolean get() = System.currentTimeMillis() < until

    /**
     * Atrasou ou caiu; [refused] = a chave ou os créditos foram recusados; [pause] = quanto o serviço pediu para esperar, em ms. Volta
     * true se até agora ela estava bem.
     */
    @Synchronized fun failed(refused: Boolean = false, pause: Long = 0L): Boolean {
        val news = !down
        if (refused) rest = MOST_MS
        until = maxOf(until, System.currentTimeMillis() + maxOf(rest, pause))
        if (news) rest = min(rest * 2, MOST_MS)
        return news
    }

    /** Uma frase de [sound] segundos chegou em [took] segundos. */
    @Synchronized fun worked(sound: Float, took: Float) { if (took <= START + PER_SEC * sound) { until = 0L; rest = FIRST_MS } else failed() }

    /** O que deu errado, do jeito que o serviço respondeu: limite com hora para voltar, recusa ou demora. */
    fun failed(t: Throwable): Boolean = failed(t is CloudTts.Refused, (t as? CloudTts.Busy)?.waitMs ?: 0L)

    /** O limite do plano encheu com as falas adiantadas: quem falar antes de [ms] já sai na voz do aparelho. */
    @Synchronized fun pause(ms: Long) { until = maxOf(until, System.currentTimeMillis() + ms) }

    @Synchronized fun reset() { until = 0L; rest = FIRST_MS }
}
