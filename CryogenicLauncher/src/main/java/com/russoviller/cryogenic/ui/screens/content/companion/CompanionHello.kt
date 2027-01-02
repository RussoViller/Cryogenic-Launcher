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

import kotlin.math.max

/**
 * As apresentações com animação própria. Cada gesto cai na palavra dele: o app ouve onde cada trecho da fala começa e estica ou
 * encolhe o tempo da animação para as duas andarem juntas.
 * [marks] = quando cada gesto acontece no clip; [hold] = até quando ela segura a última pose; o resto é o rosto (em tempo do clip).
 */
internal class CompanionHello(private val marks: FloatArray, private val hold: Float, private val joy: List<ClosedFloatingPointRange<Float>>,
                              private val shut: List<ClosedFloatingPointRange<Float>> = emptyList(), private val wink: ClosedFloatingPointRange<Float>? = null) {
    fun happy(t: Float) = joy.any { t in it }
    fun eyesShut(t: Float) = shut.any { t in it }
    fun winking(t: Float) = wink != null && t in wink

    /** Quanto depois do começo da animação a voz entra, para a primeira palavra cair no primeiro gesto. */
    fun voiceAt(beats: FloatArray?): Float = max(0f, marks[0] - (beats?.firstOrNull() ?: 0f) - BeatWarp.SOUND)

    /** [beats] = segundo de cada trecho na voz; [total] = quanto ela dura. null = a animação corre no tempo dela. */
    fun warp(beats: FloatArray?, total: Float): BeatWarp? {
        if (beats == null || beats.size != marks.size) return null
        val n = marks.size; val real = FloatArray(n + 3); val clip = FloatArray(n + 3); val start = voiceAt(beats) + BeatWarp.SOUND
        for (k in 0 until n) {
            clip[k + 1] = marks[k]
            //nunca mais que o dobro da velocidade: se a voz correr demais, o gesto chega um tiquinho depois
            real[k + 1] = if (k == 0) marks[0] else max(start + beats[k], real[k] + (marks[k] - marks[k - 1]) / FASTEST)
        }
        clip[n + 1] = hold; real[n + 1] = max(start + total - 0.15f, real[n] + (hold - marks[n - 1]) / FASTEST)
        clip[n + 2] = hold + 0.5f; real[n + 2] = real[n + 1] + 0.5f
        return BeatWarp(real, clip)
    }

    companion object {
        private const val FASTEST = 1.9f
        /** nome da animação no hyoka.glb (os tempos são os do greet.py) */
        val SCENES = mapOf(
            "hi_curtsy" to CompanionHello(floatArrayOf(0.45f, 1.12f, 2.50f, 3.98f), 4.93f, listOf(1.30f..2.15f), shut = listOf(4.20f..4.95f)),
            "hi_sweet" to CompanionHello(floatArrayOf(0.45f, 1.12f, 2.10f), 3.42f, listOf(0.42f..0.98f)),
            "hi_bro" to CompanionHello(floatArrayOf(0.45f, 1.50f, 3.16f, 3.92f), 5.18f, listOf(3.30f..3.80f), wink = 4.42f..5.10f),
            "hi_shake" to CompanionHello(floatArrayOf(0.45f, 1.35f, 2.45f), 3.74f, listOf(0.42f..1.05f, 2.90f..3.60f), shut = listOf(1.72f..2.08f)),
            "hi_room" to CompanionHello(floatArrayOf(0.40f, 1.00f, 3.20f, 4.25f), 5.45f, listOf(4.45f..5.35f)),
            "hi_happy" to CompanionHello(floatArrayOf(0.50f, 2.00f, 3.05f), 4.62f, listOf(0.55f..1.65f, 3.50f..4.50f)),
            "hi_angel" to CompanionHello(floatArrayOf(0.50f, 2.00f, 3.65f, 4.95f), 5.95f, listOf(0.56f..1.92f, 5.25f..5.90f)),
            "hi_hug" to CompanionHello(floatArrayOf(0.45f, 1.75f, 3.70f, 4.75f), 5.95f, listOf(0.42f..1.40f, 2.58f..3.55f), wink = 5.30f..5.85f),
            //as da Hyoka de Verão: a mão no peito e a praia; a voltinha com a roupa nova; "já que você veio até aqui..."
            "sun_hi_a" to CompanionHello(floatArrayOf(0.45f, 1.50f, 3.25f, 4.55f), 6.00f, listOf(3.20f..4.15f), shut = listOf(0.42f..1.05f), wink = 4.85f..5.90f),
            "sun_hi_b" to CompanionHello(floatArrayOf(0.45f, 1.75f, 3.55f, 5.25f), 6.30f, listOf(0.42f..1.40f, 2.60f..3.30f), shut = listOf(3.70f..4.75f), wink = 5.60f..6.25f),
            "sun_hi_c" to CompanionHello(floatArrayOf(0.55f, 2.15f, 3.75f, 5.50f), 6.15f, listOf(5.45f..6.40f), shut = listOf(0.50f..1.45f))
        )
    }
}

/**
 * O rosto e a voz de cada susto, em segundos desde ele: até quando ela fica espantada, quando fecha os olhos, e as horas das duas falas:
 * a do susto ([huhAt]) e a de quando vê quem é ([seenAt]).
 */
internal class CompanionStartle(
    val wideUntil: Float, private val shut: List<ClosedFloatingPointRange<Float>> = emptyList(), val huhAt: Float = 0.06f, val seenAt: Float = 1.60f,
    private val mad: ClosedFloatingPointRange<Float>? = null, private val sly: ClosedFloatingPointRange<Float>? = null, val mark: ClosedFloatingPointRange<Float>? = null
) {
    constructor(wideUntil: Float, shut: ClosedFloatingPointRange<Float>) : this(wideUntil, listOf(shut))
    fun eyesShut(u: Float) = shut.any { u in it }
    fun mad(u: Float) = mad != null && u in mad
    fun sly(u: Float) = sly != null && u in sly
    companion object {
        val SCENES = mapOf(
            "stand_up" to CompanionStartle(0.95f),
            //mão no coração: solta o ar aliviada, de olhos fechados
            "startle_b" to CompanionStartle(0.78f, 0.86f..1.34f),
            "startle_c" to CompanionStartle(1.10f),
            //escondida atrás das mãos com os olhos apertados, e depois espia
            "startle_d" to CompanionStartle(1.25f, 0.16f..0.80f),
            //a cortina abriu antes da hora: o pulo e o "não, não, não!", e depois os braços cruzados
            "sun_caught_a" to CompanionStartle(1.95f, listOf(2.60f..3.70f), huhAt = 0.30f, seenAt = 1.30f, mad = 2.20f..5.60f, mark = 2.50f..4.40f),
            //esconde o rosto, espia entre os dedos e aponta: "não sabe bater?"
            "sun_caught_b" to CompanionStartle(0.52f, listOf(0.55f..1.80f, 5.05f..5.90f), huhAt = 0.34f, seenAt = 2.50f, mad = 2.40f..6.10f, mark = 2.75f..4.60f),
            //vira de costas, respira, pigarreia e faz de conta que nem se assustou
            "sun_caught_c" to CompanionStartle(2.20f, listOf(3.40f..4.20f, 5.00f..5.75f), huhAt = 0.14f, seenAt = 4.25f, sly = 4.25f..6.60f)
        )
    }
}
