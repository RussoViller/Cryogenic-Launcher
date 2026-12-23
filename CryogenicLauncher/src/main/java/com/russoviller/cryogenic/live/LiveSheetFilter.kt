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
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A folha transparente por cima do vídeo da live. O jogo (outro processo) desenha nela o que é "só na live" (ver StreamLiveOnly) e
 * aqui ela é somada à imagem da tela antes de ir para o codificador. [onReady] roda na thread principal quando ela pode ser usada.
 */
internal class LiveSheetFilter(private val onReady: (Surface, Int, Int) -> Unit) : BaseFilterRender() {
    private var program = -1
    private var aPosition = -1; private var aCoord = -1
    private var uMatrix = -1; private var uVideo = -1; private var uSheet = -1; private var uOn = -1
    private val texture = intArrayOf(0)
    private var image: SurfaceTexture? = null
    private var surface: Surface? = null
    private val matrix = FloatArray(16)
    private val fresh = AtomicBoolean(false)
    private var used = false
    @Volatile private var over = false

    override fun initGlFilter(context: Context) {
        program = GlUtil.createProgram(VERTEX, FRAGMENT)
        aPosition = GLES20.glGetAttribLocation(program, "aPosition"); aCoord = GLES20.glGetAttribLocation(program, "aCoord")
        uMatrix = GLES20.glGetUniformLocation(program, "uMatrix"); uVideo = GLES20.glGetUniformLocation(program, "uVideo")
        uSheet = GLES20.glGetUniformLocation(program, "uSheet"); uOn = GLES20.glGetUniformLocation(program, "uOn")
        GlUtil.createExternalTextures(1, texture, 0)
        val w = getWidth(); val h = getHeight(); val main = Handler(Looper.getMainLooper())
        val st = SurfaceTexture(texture[0]).apply { setDefaultBufferSize(w, h); setOnFrameAvailableListener({ fresh.set(true) }, main) }
        val s = Surface(st)
        image = st; surface = s; used = false; fresh.set(false)
        android.opengl.Matrix.setIdentityM(matrix, 0)
        main.post { if (!over) onReady(s, w, h) }
    }

    override fun drawFilter() {
        val st = image
        if (st != null && fresh.getAndSet(false)) runCatching { st.updateTexImage(); st.getTransformMatrix(matrix); used = true }
            .onFailure { Logger.warning("LiveSheet", "sheet update failed: ${it.message}") }
        GLES20.glUseProgram(program)
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, POSITION); GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aCoord, 2, GLES20.GL_FLOAT, false, 0, COORD); GLES20.glEnableVertexAttribArray(aCoord)
        GLES20.glUniformMatrix4fv(uMatrix, 1, false, matrix, 0)
        GLES20.glUniform1f(uOn, if (used) 1f else 0f)
        GLES20.glUniform1i(uVideo, 0); GLES20.glUniform1i(uSheet, 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture[0])
    }

    override fun disableResources() {
        GlUtil.disableResources(aPosition, aCoord)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    override fun release() {
        over = true
        GLES20.glDeleteProgram(program)
        runCatching { image?.release() }; runCatching { surface?.release() }
        image = null; surface = null
        GLES20.glDeleteTextures(1, texture, 0)
    }

    private companion object {
        fun floats(vararg v: Float): FloatBuffer = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(v).also { it.position(0) }
        val POSITION = floats(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val COORD = floats(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

        const val VERTEX = """
attribute vec4 aPosition;
attribute vec4 aCoord;
uniform mat4 uMatrix;
varying vec2 vVideo;
varying vec2 vSheet;
void main() {
  gl_Position = vec4(aPosition.xy, 0.0, 1.0);
  vVideo = aCoord.xy;
  vSheet = (uMatrix * vec4(aCoord.xy, 0.0, 1.0)).xy;
}
"""
        /** O Android entrega a folha com a cor já multiplicada pela transparência: é só somar. */
        const val FRAGMENT = """#extension GL_OES_EGL_image_external : require
precision mediump float;
uniform sampler2D uVideo;
uniform samplerExternalOES uSheet;
uniform float uOn;
varying vec2 vVideo;
varying vec2 vSheet;
void main() {
  vec4 video = texture2D(uVideo, vVideo);
  vec4 sheet = texture2D(uSheet, vSheet) * uOn;
  gl_FragColor = vec4(video.rgb * (1.0 - sheet.a) + sheet.rgb, 1.0);
}
"""
    }
}
