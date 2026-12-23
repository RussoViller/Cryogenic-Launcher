package com.russoviller.cryogenic.streamer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.russoviller.cryogenic.live.LiveClient
import com.russoviller.cryogenic.utils.logging.Logger

/**
 * O que aparece só na live: widgets, imagens e textos que quem assiste vê e a pessoa não.
 *
 * A live do Launcher grava a tela, então o que não está na tela tem que ser desenhado por cima do vídeo depois. O serviço da live
 * abre uma folha transparente do tamanho do vídeo ([LiveClient.sheet]); aqui as mesmas telas do modo streamer são montadas numa
 * [HiddenStage], que em vez de desenhar no celular desenha nessa folha, no mesmo lugar em que estariam.
 *
 * Só funciona com a live do Launcher: outro app que grave a tela só enxerga o que está nela.
 */
object StreamLiveOnly {
    /** a folha não funcionou neste aparelho: melhor aparecer nos dois lugares do que quem assiste não ver nada */
    var broken by mutableStateOf(false)
        internal set
    internal val onScreenToo: Boolean get() = broken && LiveClient.active

    /** Tem alguma coisa ligada para mostrar só na live? */
    fun any(): Boolean = StreamOverlayStore.slots.any { it.liveOnly && StreamOverlayStore.shows(it) } ||
        StreamExtrasStore.images.any { it.liveOnly && StreamExtrasStore.shows(it) } || StreamExtrasStore.texts.any { it.liveOnly && StreamExtrasStore.shows(it) }
}

/** Fica junto das outras camadas do modo streamer, por baixo dos controles. */
@Composable
fun StreamLiveOnlyLayer(modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { StreamOverlayStore.ensureLoaded(); StreamExtrasStore.ensureLoaded() }
    val some = StreamLiveOnly.any()
    //ajustando a posição: a pessoa precisa ver onde está pondo
    val editing = StreamOverlayStore.editing || StreamExtrasStore.editing != null
    val wanted = some && LiveClient.active && !StreamLiveOnly.broken
    LaunchedEffect(wanted, LiveClient.active) { LiveClient.askSheet(wanted) }
    DisposableEffect(Unit) { onDispose { LiveClient.askSheet(false) } }
    if (!some || (!wanted && !editing)) return

    val owner = LocalLifecycleOwner.current
    var visible by remember { mutableStateOf(true) }
    DisposableEffect(owner) {
        //fora do jogo o que está na tela some da live; o que é só da live também
        val watch = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) visible = false else if (e == Lifecycle.Event.ON_START) visible = true }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    val sheet = LiveClient.sheet
    AndroidView(
        modifier = modifier,
        factory = { context ->
            HiddenStage(context).apply {
                addView(ComposeView(context).apply {
                    setContent {
                        Box(Modifier.fillMaxSize()) {
                            OverlayItems(Modifier.fillMaxSize()) { it.liveOnly }
                            ExtraItems(Modifier.fillMaxSize()) { it }
                        }
                    }
                }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            }
        },
        update = { it.show(sheet, onScreen = editing, onAir = wanted && !editing && visible) },
        onRelease = { it.show(null, onScreen = false, onAir = false) }
    )
}

/**
 * Um palco que não desenha na tela. O que está dentro dele continua montado, medido e vivo (as páginas rodam, os GIFs andam), mas o
 * desenho vai para a folha da live.
 */
@SuppressLint("ViewConstructor")
internal class HiddenStage(context: Context) : FrameLayout(context), Choreographer.FrameCallback {
    private var sheet: LiveClient.Sheet? = null
    private var onScreen = false
    private var onAir = false
    private var ticking = false
    private var painting = false
    private var dirty = true
    private var painted = false
    private var last = 0L
    private var errors = 0
    private val at = IntArray(2)

    fun show(to: LiveClient.Sheet?, onScreen: Boolean, onAir: Boolean) {
        if (sheet !== to) { sheet = to; painted = false; errors = 0 }
        if (this.onScreen != onScreen) { this.onScreen = onScreen; invalidate() }
        this.onAir = onAir; dirty = true
        tick()
    }

    private fun tick() {
        if (ticking || !isAttachedToWindow || sheet == null) return
        ticking = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick() }
    override fun onDetachedFromWindow() { ticking = false; Choreographer.getInstance().removeFrameCallback(this); wipe(); super.onDetachedFromWindow() }

    //na tela do celular não sai nada (só durante o ajuste de posição)
    override fun dispatchDraw(canvas: Canvas) { if (painting || onScreen) super.dispatchDraw(canvas) }

    override fun onDescendantInvalidated(child: View, target: View) { super.onDescendantInvalidated(child, target); dirty = true }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false

    override fun doFrame(frameTimeNanos: Long) {
        ticking = false
        if (sheet == null) return
        if (!onAir) { wipe(); return }
        val now = SystemClock.uptimeMillis()
        //30 por segundo já é o vídeo; parado, desenha de vez em quando só para não perder nada
        if (now - last >= FRAME_MS && (dirty || now - last >= QUIET_MS)) { last = now; dirty = false; paint(true) }
        tick()
    }

    /** Limpa a folha: nada fica preso na live. */
    private fun wipe() { if (painted) paint(false) }

    private fun paint(content: Boolean) {
        val s = sheet ?: return
        if (width <= 0 || height <= 0) return
        try {
            if (!s.surface.isValid) { sheet = null; return }
            val c = s.surface.lockHardwareCanvas()
            try {
                @Suppress("DEPRECATION") val screen = android.graphics.Point().also { display?.getRealSize(it) }
                getLocationOnScreen(at)
                drawInto(c, content, screen.x, screen.y, at[0], at[1])
            } finally { s.surface.unlockCanvasAndPost(c) }
            painted = content; errors = 0
        } catch (t: Throwable) {
            Logger.warning(TAG, "Could not draw on the live sheet (${++errors})", t)
            //a folha foi trocada ou a live acabou: a próxima chega sozinha. Se insiste em falhar, desiste dela
            if (errors >= 5 && LiveClient.active && LiveClient.sheet === s) { sheet = null; StreamLiveOnly.broken = true }
        }
    }

    /** Desenha o palco em [c], que é do tamanho do vídeo; sem [content] só limpa. */
    internal fun drawInto(c: Canvas, content: Boolean, screenW: Int, screenH: Int, x: Int, y: Int) {
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (!content) return
        val save = c.save()
        place(c, screenW, screenH, x, y)
        painting = true
        try { super.dispatchDraw(c) } finally { painting = false; c.restoreToCount(save) }
    }

    companion object {
        private const val TAG = "StreamLiveOnly"
        private const val FRAME_MS = 30L
        private const val QUIET_MS = 100L

        /**
         * Põe o desenho no mesmo lugar do vídeo em que ele estaria se estivesse na tela. O Android encaixa a tela inteira no meio do
         * vídeo, com faixas pretas quando o formato é outro. [x], [y] = onde o palco começa na tela.
         */
        internal fun place(c: Canvas, screenW: Int, screenH: Int, x: Int, y: Int) {
            if (screenW <= 0 || screenH <= 0) return
            val k = minOf(c.width / screenW.toFloat(), c.height / screenH.toFloat())
            val left = (c.width - screenW * k) / 2f; val top = (c.height - screenH * k) / 2f
            c.clipRect(left, top, left + screenW * k, top + screenH * k)
            c.translate(left, top); c.scale(k, k); c.translate(x.toFloat(), y.toFloat())
        }
    }
}
