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

package com.russoviller.cryogenic.streamer

import androidx.compose.ui.geometry.Offset
import com.russoviller.cryogenic.R
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Os dois formatos da live e o lugar de cada overlay neles.
 *
 * Deitada (16:9): posições em frações da tela do celular deitado, as mesmas de sempre.
 * Em pé (9:16, o padrão do TikTok): posições em frações do vídeo inteiro, com as faixas de cima e de baixo.
 */

/** Altura do vídeo em pé para cada 1 de largura. */
internal const val TALL_RATIO = 16f / 9f

/** Altura de cada faixa preta da live em pé com o jogo deitado (num celular comum, de 16:9 a 21:9, dá para encher até aqui). */
internal const val TALL_BAND = 0.34f

/** O pedacinho (fração da tela) que sempre fica à vista do que foi puxado para fora, para dar para pegar de volta. */
private const val EDGE_KEEP = 0.05f

/** Onde uma coisa de tamanho [size] pode começar, num eixo: ela sai pelas bordas, mas nunca some de vez. */
internal fun looseEdge(at: Float, size: Float): Float { val keep = minOf(EDGE_KEEP, size / 2f); return at.coerceIn(keep - size, 1f - keep) }

/**
 * Arrastar com ímã nas bordas: perto de encostar numa delas a coisa encosta certinho, e é só continuar puxando para ela sair da tela. O
 * que o ímã segurou fica guardado, para o dedo não se perder dela.
 */
internal class EdgePull {
    private var held = Offset.Zero

    /** [at], [size] e [by] em frações da tela; [center] = o ímã também prende no meio. */
    fun move(at: Offset, size: Offset, by: Offset, center: Boolean = false): Offset {
        val x = along(at.x + held.x + by.x, size.x, center); val y = along(at.y + held.y + by.y, size.y, center)
        held = Offset(x.second, y.second)
        return Offset(x.first, y.first)
    }

    fun stop() { held = Offset.Zero }

    /** O lugar e o que o ímã segurou. */
    private fun along(free: Float, size: Float, center: Boolean): Pair<Float, Float> {
        val to = when {
            abs(free) < PULL -> 0f
            abs(free + size - 1f) < PULL -> 1f - size
            center && abs(free + size / 2f - 0.5f) < PULL -> (1f - size) / 2f
            else -> free
        }
        val end = looseEdge(to, size)
        return end to if (end == to) free - to else 0f
    }
    private companion object { const val PULL = 0.012f }
}

/** Em qual formato da live um overlay aparece. */
@kotlinx.serialization.Serializable
enum class StreamScreens(val label: Int) {
    TALL(R.string.cryo_stream_screen_tall), WIDE(R.string.cryo_stream_screen_wide), BOTH(R.string.cryo_stream_screen_both);

    fun has(tall: Boolean): Boolean = this == BOTH || (this == TALL) == tall

    companion object {
        /** O que é criado num dos editores fica só no formato dele; no menu do jogo, que não é de nenhum, vale para os dois. */
        fun onlyOn(tall: Boolean?): StreamScreens = when (tall) { null -> BOTH; true -> TALL; false -> WIDE }
    }
}

/** O overlay com o lugar dele no formato pedido. */
internal fun StreamOverlay.on(tall: Boolean, index: Int): StreamOverlay = when {
    !tall -> this
    tw >= 0f -> copy(x = tx, y = ty, w = tw)
    else -> {
        //um em cima, um embaixo, e os outros logo depois deles
        val w = 0.56f
        copy(x = (1f - w) / 2f, y = if (index % 2 == 0) 0.05f + index * 0.06f else 0.68f + (index - 1) * 0.06f, w = w)
    }
}

/** Guarda em qual lugar ele ficou no formato pedido. */
internal fun StreamOverlay.put(tall: Boolean, at: StreamOverlay): StreamOverlay = if (tall) copy(tx = at.x, ty = at.y, tw = at.w) else copy(x = at.x, y = at.y, w = at.w)

internal fun StreamImage.on(tall: Boolean, index: Int): StreamImage = when {
    !tall -> this
    tw >= 0f -> copy(x = tx, y = ty, w = tw)
    else -> inBand(top = index % 2 == 0).let { if (index < 2) it else it.copy(y = it.y + 0.02f * (index / 2)) }
}

internal fun StreamImage.put(tall: Boolean, at: StreamImage): StreamImage = if (tall) copy(tx = at.x, ty = at.y, tw = at.w) else copy(x = at.x, y = at.y, w = at.w)

/** Altura (fração do vídeo em pé) da imagem com largura [w]. */
internal fun StreamImage.tallHeight(w: Float): Float = if (cropWidth <= 0f) w / TALL_RATIO else w * cropHeight / cropWidth / TALL_RATIO

/** Inteira no meio da faixa de cima ou de baixo. */
internal fun StreamImage.inBand(top: Boolean): StreamImage {
    val full = tallHeight(1f)
    val w = if (full <= TALL_BAND) 1f else (TALL_BAND / full).coerceAtLeast(StreamExtrasStore.MIN_SIZE)
    val h = tallHeight(w)
    return copy(x = (1f - w) / 2f, y = (if (top) 0f else 1f - TALL_BAND) + (TALL_BAND - h) / 2f, w = w)
}

/** Enche a metade de cima ou de baixo de borda a borda (o que passar do meio fica atrás da tela). */
internal fun StreamImage.fillHalf(top: Boolean): StreamImage {
    val w = maxOf(1f, TALL_BAND / tallHeight(1f)).coerceAtMost(StreamExtrasStore.TALL_MAX); val h = tallHeight(w)
    return copy(x = (1f - w) / 2f, y = if (top) 0f else 1f - h, w = w)
}

/** Enche o vídeo todo. */
internal fun StreamImage.fillAll(): StreamImage {
    val w = maxOf(1f, 1f / tallHeight(1f)).coerceAtMost(StreamExtrasStore.TALL_MAX); val h = tallHeight(w)
    return copy(x = (1f - w) / 2f, y = (1f - h) / 2f, w = w)
}

/** Na live em pé a imagem pode ser maior que o vídeo e sair pelas bordas, mas nunca some: sempre sobra um pedaço para pegar de volta. */
internal fun StreamImage.loose(): StreamImage {
    val w = w.coerceIn(StreamExtrasStore.MIN_SIZE, StreamExtrasStore.TALL_MAX); val h = tallHeight(w)
    return copy(w = w, x = looseEdge(x, w), y = looseEdge(y, h))
}

/** As grandes primeiro: o fundo nunca cobre o resto. */
internal fun List<StreamImage>.backToFront(): List<Int> = indices.sortedByDescending { i -> val o = this[i].on(true, i); o.w * o.tallHeight(o.w) }

internal fun StreamText.on(tall: Boolean, index: Int): StreamText = when {
    !tall -> this
    tsize > 0 -> copy(x = tx, y = ty, size = tsize)
    else -> copy(x = 0.06f, y = if (index % 2 == 0) 0.05f + index * 0.05f else 0.72f + (index - 1) * 0.05f)
}

internal fun StreamText.put(tall: Boolean, at: StreamText): StreamText = if (tall) copy(tx = at.x, ty = at.y, tsize = at.size) else copy(x = at.x, y = at.y, size = at.size)

/**
 * Onde uma coisa posta na tela deitada ([x], [y], [w] em frações de [long] x [short]; [ratio] = largura / altura dela) fica na tela de
 * agora: no mesmo canto e, se couber, do mesmo tamanho. O que foi puxado para fora sai o mesmo tanto. Devolve esquerda, topo, largura e altura em pixels.
 */
internal fun floatingRect(x: Float, y: Float, w: Float, ratio: Float, long: Int, short: Int, screenW: Int, screenH: Int): IntArray {
    val wide = w * long; val high = wide / ratio
    val k = minOf(1f, 0.94f * screenW / wide, 0.94f * screenH / high)
    val pw = wide * k; val ph = high * k
    fun along(at: Float, size: Float, from: Int, now: Float, to: Int): Float {
        val start = at * from; val free = from - size
        return when {
            start < -0.5f -> start / size * now
            start > free + 0.5f -> to - now + (start - free) / size * now
            free <= 1f -> 0.5f * (to - now)
            else -> (start / free).coerceIn(0f, 1f) * (to - now)
        }
    }
    return intArrayOf(along(x, wide, long, pw, screenW).roundToInt(), along(y, high, short, ph, screenH).roundToInt(), pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1))
}
