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

package com.russoviller.cryogenic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * A emenda de um vídeo em loop: o fim se dissolve no começo, em vez de cortar de uma vez.
 *
 * O último quadro é copiado da tela uma vez, quando o vídeo acaba pela primeira vez. Dali em diante, nos últimos instantes o vídeo se
 * funde nele, e quando recomeça esse quadro some aos poucos por cima do começo. Não usa um segundo decodificador.
 */
internal class VideoSeam {
    var image by mutableStateOf<ImageBitmap?>(null); private set
    /** lido só na hora de desenhar */
    val alpha = mutableFloatStateOf(0f)
    /** o vídeo voltou ao começo */
    private val turns = Channel<Unit>(Channel.CONFLATED)
    private var width = 0
    private var height = 0

    fun turned() { turns.trySend(Unit) }

    /**
     * Acompanha o vídeo enquanto ele toca. [left] = quanto falta para acabar, em ms (null = parado, sem imagem ou curto demais); [view] = onde
     * ele aparece; [picture] = o tamanho do vídeo.
     */
    suspend fun follow(left: () -> Long?, view: () -> View?, picture: () -> Pair<Int, Int>) {
        try {
            while (true) {
                val rest = left()
                if (rest == null) { delay(IDLE_MS); continue }
                val screen = view()
                //o cartão mudou de tamanho: o quadro guardado não encaixa mais
                if (screen != null && image != null && (screen.width != width || screen.height != height)) image = null
                val wait = waitFor(rest, image != null)
                if (wait > 0L) { delay(wait); continue }
                turns.tryReceive()
                if (image != null) animate(0f, 1f, animationSpec = tween(rest.coerceIn(1L, MELT_MS).toInt(), easing = LinearEasing)) { v, _ -> alpha.floatValue = v }
                else {
                    val last = screen?.let { copy(it, picture()) }
                    if (last != null) {
                        width = screen.width; height = screen.height; image = last.asImageBitmap()
                        //a cópia demorou e o vídeo já recomeçou: nesta vez fica sem emenda, para o fim não voltar por cima do começo
                        if (turns.tryReceive().isSuccess) continue
                        alpha.floatValue = 1f
                    }
                }
                val began = withTimeoutOrNull(LATE_MS) { turns.receive() } != null
                if (alpha.floatValue > 0f) {
                    //o primeiro quadro do recomeço já está na tela
                    if (began) repeat(2) { withFrameNanos {} }
                    animate(1f, 0f, animationSpec = tween(OPEN_MS)) { v, _ -> alpha.floatValue = v }
                }
            }
        } finally { alpha.floatValue = 0f }
    }

    private suspend fun copy(view: View, picture: Pair<Int, Int>): Bitmap? {
        val (w, h) = sizeFor(view.width, view.height, picture.first, picture.second) ?: return null
        return runCatching {
            when (view) {
                is TextureView -> if (view.isAvailable) view.getBitmap(w, h) else null
                is SurfaceView -> if (!view.holder.surface.isValid) null else suspendCancellableCoroutine { done ->
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(view, bitmap, { done.resume(bitmap.takeIf { _ -> it == PixelCopy.SUCCESS }) }, Handler(Looper.getMainLooper()))
                }
                else -> null
            }
        }.getOrNull()?.takeIf { it.getPixel(w / 2, h / 2) ushr 24 != 0 }?.also { it.prepareToDraw() }
    }

    internal companion object {
        /** quanto dura a fusão no último quadro, e o sumiço dele depois do recomeço */
        const val MELT_MS = 180L
        const val OPEN_MS = 620
        /** na primeira vez, quando o quadro é copiado: o mais perto do fim que dá */
        const val COPY_MS = 70L
        const val IDLE_MS = 300L
        /** vídeo que não avisou que recomeçou */
        const val LATE_MS = 1_500L
        /** mais curto que isto, a emenda ocuparia o vídeo inteiro */
        const val SHORTEST_MS = 2_000L

        /** Quanto esperar até a hora de agir (0 = agora). Espera em pedaços: a pessoa pode pausar ou trocar o vídeo no meio. */
        fun waitFor(left: Long, ready: Boolean): Long {
            val lead = if (ready) MELT_MS else COPY_MS
            return if (left <= lead) 0L else (left - lead).coerceIn(4L, 1_000L)
        }

        /** O tamanho da cópia: o da tela, sem passar do próprio vídeo (mais que isso só gasta memória). */
        fun sizeFor(width: Int, height: Int, videoWidth: Int, videoHeight: Int): Pair<Int, Int>? {
            if (width < 1 || height < 1) return null
            val k = if (videoWidth < 1 || videoHeight < 1) 1f else minOf(1f, maxOf(videoWidth / width.toFloat(), videoHeight / height.toFloat()))
            return (width * k).roundToInt().coerceAtLeast(1) to (height * k).roundToInt().coerceAtLeast(1)
        }

        /**
         * Onde a imagem do vídeo acaba, em ms, quando o arquivo continua depois dela: o som costuma ser um pouco mais longo, e o último
         * quadro ficava parado até ele terminar. null = os dois acabam juntos (ou não deu para saber).
         */
        fun pictureEnd(context: Context, uri: Uri): Long? = runCatching {
            val reader = MediaExtractor()
            try {
                reader.setDataSource(context, uri, null)
                var picture = 0L; var whole = 0L
                for (i in 0 until reader.trackCount) {
                    val format = reader.getTrackFormat(i)
                    val length = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
                    if (picture == 0L && format.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) picture = length
                    whole = maxOf(whole, length)
                }
                trim(picture, whole)
            } finally { reader.release() }
        }.getOrNull()

        /** Só tira sobras pequenas: um arquivo com muito mais som que imagem é assim de propósito. */
        fun trim(pictureUs: Long, wholeUs: Long): Long? = if (pictureUs > 0L && wholeUs - pictureUs in 12_000L..3_000_000L) pictureUs / 1000L else null
    }
}
