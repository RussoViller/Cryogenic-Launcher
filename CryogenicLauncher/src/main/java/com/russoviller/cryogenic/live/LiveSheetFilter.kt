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

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.view.Surface
import com.pedro.encoder.input.gl.render.filters.BaseFilterRender
import com.pedro.encoder.utils.gl.GlUtil
import com.russoviller.cryogenic.utils.logging.Logger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Soma os overlays à imagem da tela antes de ela ir para o codificador: uma folha transparente por cima e outra atrás, que aparece só
 * onde a tela do celular não chega (as faixas pretas). Quem desenha nelas é o [LiveOverlays]. [onReady] roda na thread principal
 * quando elas podem ser usadas.
 *
 * É ele também que põe a tela do jogo fora do lugar de sempre (ver [LiveScreen]).
 */
internal class LiveSheetFilter(private val onReady: (front: Surface, back: Surface, width: Int, height: Int) -> Unit) : BaseFilterRender() {
    /** Uma folha que o Android desenha e o GL lê. */
    internal class Sheet(texture: Int) {
        val image = SurfaceTexture(texture)
        val surface = Surface(image)
        val matrix = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }
        private val fresh = AtomicInteger(0)
        var used = false

        fun open(width: Int, height: Int, handler: Handler) {
            image.setDefaultBufferSize(width, height)
            image.setOnFrameAvailableListener({ fresh.incrementAndGet() }, handler)
        }

        fun close() { runCatching { surface.release() }; runCatching { image.release() } }

        /** Pega o desenho mais novo (podem ter chegado dois desde o último quadro do vídeo). */
        fun update() {
            val n = fresh.getAndSet(0)
            if (n > 0) runCatching { repeat(n) { image.updateTexImage() }; image.getTransformMatrix(matrix); used = true }
                .onFailure { Logger.warning("LiveSheet", "sheet update failed: ${it.message}") }
        }
    }

    /** De onde sai a imagem da tela do celular. */
    internal enum class Source {
        /** do vídeo, como o Android a encaixou */
        VIDEO,
        /** da própria tela, mudada de lugar e de tamanho */
        PHONE,
        /** mudada de lugar também, mas tirada do vídeo (o aparelho não aceitou o anterior): menos nítida quando ampliada */
        SOFT
    }

    private class Painter(val source: Source) {
        val program = GlUtil.createProgram(VERTEX, fragment(source))
        private fun u(name: String) = GLES20.glGetUniformLocation(program, name)
        val aPosition = GLES20.glGetAttribLocation(program, "aPosition"); val aCoord = GLES20.glGetAttribLocation(program, "aCoord")
        val uFrontMatrix = u("uFrontMatrix"); val uBackMatrix = u("uBackMatrix"); val uVideo = u("uVideo"); val uFront = u("uFront"); val uBack = u("uBack")
        val uOn = u("uOn"); val uScreen = u("uScreen"); val uFrom = u("uFrom"); val uPhone = u("uPhone"); val uPhoneMatrix = u("uPhoneMatrix")
        val ok get() = program > 0
    }

    private val painters = arrayOfNulls<Painter>(Source.entries.size)
    private fun painter(source: Source): Painter = painters[source.ordinal] ?: Painter(source).also { painters[source.ordinal] = it }
    private var used: Painter? = null
    private var front: Sheet? = null
    private var back: Sheet? = null
    private val textures = IntArray(2)
    @Volatile private var over = false
    /** Onde a tela do celular está no vídeo e, se ela saiu do lugar de sempre, de que parte da imagem recebida ela vem: esquerda, baixo, direita, cima (de 0 a 1) */
    private class Spot(val at: FloatArray, val from: FloatArray?)
    @Volatile private var spot = Spot(floatArrayOf(0f, 0f, 1f, 1f), null)

    /** A imagem da tela do celular, do jeito que ela chega ao GL. */
    @Volatile var phone: SurfaceTexture? = null
    private val phoneMatrix = FloatArray(16)
    private var phoneLost = false

    /** O celular girou, ou a pessoa mudou a tela de lugar. */
    fun setScreen(at: FloatArray, from: FloatArray? = null) { spot = Spot(at, from) }

    override fun initGlFilter(context: Context) {
        painter(Source.VIDEO)
        GlUtil.createExternalTextures(2, textures, 0)
        val w = getWidth(); val h = getHeight(); val main = Handler(Looper.getMainLooper())
        fun sheet(texture: Int) = Sheet(texture).apply { open(w, h, main) }
        val f = sheet(textures[0]); val b = sheet(textures[1])
        front = f; back = b
        main.post { if (!over) onReady(f.surface, b.surface, w, h) }
    }

    override fun drawFilter() {
        val f = front; val b = back; val s = spot; val at = s.at
        f?.update(); b?.update()
        val p = if (s.from == null) painter(Source.VIDEO) else sharp()?.takeIf { bindPhone() } ?: painter(Source.SOFT)
        used = p
        GLES20.glUseProgram(p.program)
        GLES20.glVertexAttribPointer(p.aPosition, 2, GLES20.GL_FLOAT, false, 0, POSITION); GLES20.glEnableVertexAttribArray(p.aPosition)
        GLES20.glVertexAttribPointer(p.aCoord, 2, GLES20.GL_FLOAT, false, 0, COORD); GLES20.glEnableVertexAttribArray(p.aCoord)
        if (f != null) GLES20.glUniformMatrix4fv(p.uFrontMatrix, 1, false, f.matrix, 0)
        if (b != null) GLES20.glUniformMatrix4fv(p.uBackMatrix, 1, false, b.matrix, 0)
        GLES20.glUniform2f(p.uOn, if (f?.used == true) 1f else 0f, if (b?.used == true) 1f else 0f)
        GLES20.glUniform4f(p.uScreen, at[0], at[1], at[2], at[3])
        s.from?.let { GLES20.glUniform4f(p.uFrom, it[0], it[1], it[2], it[3]) }
        if (p.source == Source.PHONE) { GLES20.glUniform1i(p.uPhone, 3); GLES20.glUniformMatrix4fv(p.uPhoneMatrix, 1, false, phoneMatrix, 0) }
        else GLES20.glUniform1i(p.uVideo, 0)
        GLES20.glUniform1i(p.uFront, 1); GLES20.glUniform1i(p.uBack, 2)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textures[0])
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textures[1])
    }

    /** null = o aparelho não aceita ler a tela direto. */
    private fun sharp(): Painter? = if (phoneLost) null else runCatching { painter(Source.PHONE).takeIf { it.ok } }.getOrNull() ?: null.also { phoneLost = true }

    /** Pedir o quadro mais novo já deixa a textura dele ligada, tenha ou não chegado um novo. */
    private fun bindPhone(): Boolean {
        val t = phone ?: return false
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        return runCatching { t.updateTexImage(); t.getTransformMatrix(phoneMatrix) }
            .onFailure { phoneLost = true; Logger.warning("LiveSheet", "Could not read the phone screen: ${it.message}") }.isSuccess
    }

    override fun disableResources() {
        used?.let { GlUtil.disableResources(it.aPosition, it.aCoord) }
        if (used?.source == Source.PHONE) { GLES20.glActiveTexture(GLES20.GL_TEXTURE3); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0) }
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    override fun release() {
        over = true
        for (i in painters.indices) { painters[i]?.let { GLES20.glDeleteProgram(it.program) }; painters[i] = null }
        used = null; phone = null
        for (s in listOf(front, back)) { runCatching { s?.image?.release() }; runCatching { s?.surface?.release() } }
        front = null; back = null
        GLES20.glDeleteTextures(2, textures, 0)
    }

    internal companion object {
        /**
         * Onde a tela do celular fica no vídeo: o Android a encaixa inteira, no meio. Do lado que tem faixa preta, um pixel a menos: a
         * beirada da tela já vem misturada com o preto.
         */
        fun screenIn(videoW: Int, videoH: Int, screenW: Int, screenH: Int): FloatArray {
            if (videoW <= 0 || videoH <= 0 || screenW <= 0 || screenH <= 0) return floatArrayOf(0f, 0f, 1f, 1f)
            val k = minOf(videoW / screenW.toFloat(), videoH / screenH.toFloat())
            fun cut(video: Int, part: Float): Float { val bar = (video - part) / 2f; return if (bar < 1f) 0f else (bar + 1f) / video }
            val x = cut(videoW, screenW * k); val y = cut(videoH, screenH * k)
            return floatArrayOf(x, y, 1f - x, 1f - y)
        }

        private fun floats(vararg v: Float): FloatBuffer = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(v).also { it.position(0) }
        internal val POSITION = floats(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        internal val COORD = floats(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

        const val VERTEX = """
attribute vec4 aPosition;
attribute vec4 aCoord;
uniform mat4 uFrontMatrix;
uniform mat4 uBackMatrix;
varying vec2 vVideo;
varying vec2 vFront;
varying vec2 vBack;
void main() {
  gl_Position = vec4(aPosition.xy, 0.0, 1.0);
  vVideo = aCoord.xy;
  vFront = (uFrontMatrix * vec4(aCoord.xy, 0.0, 1.0)).xy;
  vBack = (uBackMatrix * vec4(aCoord.xy, 0.0, 1.0)).xy;
}
"""
        /** O ponto da imagem recebida que cai neste ponto do vídeo. */
        private const val FROM = "  vec2 at = mix(uFrom.xy, uFrom.zw, clamp((vVideo - uScreen.xy) / (uScreen.zw - uScreen.xy), 0.0, 1.0));"

        /** O Android entrega as folhas com a cor já multiplicada pela transparência: é só somar. */
        fun fragment(source: Source): String = """#extension GL_OES_EGL_image_external : require
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
${if (source == Source.PHONE) "uniform samplerExternalOES uPhone;\nuniform mat4 uPhoneMatrix;" else "uniform sampler2D uVideo;"}
uniform samplerExternalOES uFront;
uniform samplerExternalOES uBack;
uniform vec2 uOn;
uniform vec4 uScreen;
${if (source == Source.VIDEO) "" else "uniform vec4 uFrom;"}
varying vec2 vVideo;
varying vec2 vFront;
varying vec2 vBack;
void main() {
${when (source) {
            Source.VIDEO -> "  vec4 video = texture2D(uVideo, vVideo);"
            Source.PHONE -> "$FROM\n  vec4 video = texture2D(uPhone, (uPhoneMatrix * vec4(at, 0.0, 1.0)).xy);"
            Source.SOFT -> "$FROM\n  vec4 video = texture2D(uVideo, at);"
        }}
  vec4 front = texture2D(uFront, vFront) * uOn.x;
  vec4 back = texture2D(uBack, vBack) * uOn.y;
  vec2 low = step(uScreen.xy, vVideo);
  vec2 high = step(vVideo, uScreen.zw);
  float bars = 1.0 - low.x * low.y * high.x * high.y;
${if (source == Source.VIDEO) "  bars *= uOn.y;" else ""}
  vec3 color = mix(video.rgb, back.rgb, bars);
  gl_FragColor = vec4(color * (1.0 - front.a) + front.rgb, 1.0);
}
"""
    }
}
