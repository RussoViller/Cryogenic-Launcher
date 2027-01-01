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
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * O último quadro de cada wallpaper em vídeo e o ponto do vídeo em que ele estava.
 *
 * Um player novo (troca de tela, Modo Descanso, volta do jogo) leva uns décimos de segundo para mostrar o primeiro quadro, e até lá o
 * cartão ficava preto. Com isto ele mostra o quadro em que parou e continua o vídeo exatamente dali.
 */
internal object VideoPosters {
    class Poster(val image: ImageBitmap, val position: Long)

    /** o lado maior do quadro guardado: nítido no cartão e leve para copiar da GPU */
    private const val SIDE = 1080
    /** principal, 16:9 e 9:16, com folga para quem acabou de trocar */
    private const val IN_MEMORY = 5
    private const val ON_DISK = 8
    private const val FOLDER = "wallpaper_posters"

    private val memory = mutableStateMapOf<String, Poster>()
    private val order = ArrayDeque<String>()
    private val disk = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** players na tela: o que cada um faz para guardar o quadro de agora; o valor diz se é o fundo do Launcher */
    private val live = LinkedHashMap<() -> Unit, Boolean>()

    /** O mesmo nome de arquivo com outro vídeo dentro é outro wallpaper. */
    fun key(uri: Uri): String {
        val file = uri.path?.let(::File)
        return "$uri:${file?.length() ?: 0L}:${file?.lastModified() ?: 0L}"
    }

    operator fun get(key: String): Poster? = memory[key]

    fun attach(snap: () -> Unit, backdrop: Boolean) { live[snap] = backdrop }
    fun detach(snap: () -> Unit) { live.remove(snap) }

    /** Os cartões vão sair da tela agora: guarda o quadro de cada um. [backdrop] inclui o fundo do Launcher. */
    fun snapAll(backdrop: Boolean = false) = live.entries.filter { backdrop || !it.value }.forEach { it.key() }

    /** Tamanho do quadro guardado de um vídeo de [width] x [height]. */
    fun sizeOf(width: Int, height: Int): IntSize {
        val k = (SIDE.toFloat() / maxOf(width, height, 1)).coerceAtMost(1f)
        return IntSize((width * k).roundToInt().coerceAtLeast(1), (height * k).roundToInt().coerceAtLeast(1))
    }

    /** [bitmap] sem nada desenhado (a tela ainda não tinha quadro) não serve. */
    fun keep(context: Context, key: String, bitmap: Bitmap, position: Long, store: Boolean) {
        if (bitmap.getPixel(bitmap.width / 2, bitmap.height / 2) ushr 24 == 0) return
        remember(key, Poster(bitmap.asImageBitmap(), position))
        if (!store) return
        val folder = folder(context)
        disk.launch { runCatching { write(folder, key, bitmap, position) } }
    }

    /** O quadro guardado, da memória ou do disco (Launcher recém-aberto). */
    suspend fun load(context: Context, key: String): Poster? {
        memory[key]?.let { return it }
        val folder = folder(context)
        if (!folder.isDirectory) return null
        val found = withContext(Dispatchers.IO) { runCatching { read(folder, key) }.getOrNull() } ?: return null
        return memory[key] ?: found.also { remember(key, it) }
    }

    private fun remember(key: String, poster: Poster) {
        memory[key] = poster
        order.remove(key); order.addLast(key)
        while (order.size > IN_MEMORY) memory.remove(order.removeFirst())
    }

    private fun folder(context: Context) = File(context.cacheDir, FOLDER)
    private fun name(key: String) = UUID.nameUUIDFromBytes(key.toByteArray()).toString()

    internal fun write(folder: File, key: String, bitmap: Bitmap, position: Long) {
        folder.mkdirs()
        val name = name(key); val file = File(folder, "$name@$position.webp"); val tmp = File(folder, "$name.tmp")
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        val done = tmp.outputStream().use { bitmap.compress(format, 82, it) }
        if (!done || !tmp.renameTo(file)) { tmp.delete(); return }
        val all = folder.listFiles().orEmpty()
        all.filter { it != file && it.name.startsWith("$name@") }.forEach { it.delete() }
        all.filter { it.exists() && it.extension == "webp" }.sortedByDescending { it.lastModified() }.drop(ON_DISK).forEach { it.delete() }
    }

    internal fun read(folder: File, key: String): Poster? {
        val start = name(key) + "@"
        val file = folder.listFiles { f -> f.name.startsWith(start) && f.extension == "webp" }?.maxByOrNull { it.lastModified() } ?: return null
        val bitmap = BitmapFactory.decodeFile(file.path) ?: return null
        return Poster(bitmap.asImageBitmap(), file.nameWithoutExtension.substringAfter('@').toLong())
    }
}

/** Desenha [image] cobrindo tudo, cortada igual ao vídeo ([whole] = o vídeo inteiro cabe, sem cortar). */
internal fun DrawScope.drawPoster(image: ImageBitmap, alpha: Float, whole: Boolean = false) {
    val w = size.width; val h = size.height
    if (w < 1f || h < 1f) return
    val kx = w / image.width; val ky = h / image.height
    if (whole) {
        val k = minOf(kx, ky); val fit = IntSize((image.width * k).roundToInt(), (image.height * k).roundToInt())
        drawImage(image, dstOffset = IntOffset(((w - fit.width) / 2f).roundToInt(), ((h - fit.height) / 2f).roundToInt()), dstSize = fit, alpha = alpha)
        return
    }
    val k = maxOf(kx, ky)
    val part = IntSize((w / k).roundToInt().coerceIn(1, image.width), (h / k).roundToInt().coerceIn(1, image.height))
    drawImage(
        image,
        srcOffset = IntOffset((image.width - part.width) / 2, (image.height - part.height) / 2), srcSize = part,
        dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha
    )
}
