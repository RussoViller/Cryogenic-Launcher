package com.russoviller.cryogenic.ui.screens.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.safeRadialGradient
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A turbina de gelo da tela de abertura do jogo: ventoinha com LED em volta (RedMagic), mostrador segmentado e garras que giram em
 * passos de servo (ROG) e, no meio, um cristal 3D sobre um floco de neve.
 *
 * O jogo está carregando ao mesmo tempo, então o que é pesado é desenhado uma vez só (cada peça é uma camada guardada na placa de
 * vídeo) e a cada quadro só o ângulo dela muda.
 */

internal val CryoReady = Color(0xFF7CF5A8)
private const val RAD = PI.toFloat() / 180f

/** 0..1 suave entre [a] e [b] */
internal fun smooth(x: Float, a: Float, b: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
/** passa um pouco do ponto e volta */
internal fun overshoot(x: Float, a: Float, b: Float, k: Float = 1.7f): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f) - 1f; return t * t * ((k + 1f) * t + k) + 1f }

@Stable
internal class TurbineState {
    /** segundos desde que a tela abriu */
    var time by mutableFloatStateOf(0f)
    var fan by mutableFloatStateOf(0f)
    /** 0 = parada, 1 = girando no máximo */
    var rush by mutableFloatStateOf(0f)
    var led by mutableFloatStateOf(0f)
    var claws by mutableFloatStateOf(0f)
    /** quanto do mostrador está aceso */
    var charge by mutableFloatStateOf(0f)
    /** 0..1 depois que o jogo aparece */
    var ready by mutableFloatStateOf(0f)
    /** segundos desde a última onda de energia */
    var wave by mutableFloatStateOf(9f)

    private var speed = 0f; private var clawV = 0f; private var clawTo = 0f; private var nextClaw = 2.4f; private var nextWave = IGNITE; private var turboAt = -1f

    fun step(dt: Float, goal: Float, isReady: Boolean) {
        val t = time + dt; time = t
        if (isReady && turboAt < 0f) { turboAt = t; wave = 0f; nextWave = t + 3.4f }
        val turbo = if (turboAt < 0f) 0f else exp(-(t - turboAt) * 1.1f)
        ready = if (turboAt < 0f) 0f else smooth(t - turboAt, 0f, 0.55f)
        //acelera, dá um estouro na ignição e assenta
        val want = 1500f * smooth(t, 0.20f, IGNITE) * (1f - 0.70f * smooth(t, IGNITE + 0.25f, IGNITE + 1.7f)) + 1100f * turbo
        speed += (want - speed) * (1f - exp(-dt * 5f)); fan = (fan + speed * dt) % 360f
        rush = (speed / 1500f).coerceIn(0f, 1f)
        led = (led + (150f + 330f * rush) * dt) % 360f
        //garras: andam em passos, como um servo
        if (t > nextClaw) { nextClaw = t + 2.3f; clawTo += if (((t / 2.3f).toInt()) % 3 == 0) -30f else 60f }
        val first = -140f * (1f - smooth(t, 0.35f, 1.25f))
        clawV += ((clawTo - claws0) * 95f - clawV * 11.5f) * dt; claws0 += clawV * dt; claws = claws0 + first
        charge += (goal - charge) * (1f - exp(-dt * 1.8f))
        wave += dt
        if (t > nextWave) { nextWave = t + 4.2f; wave = 0f }
    }
    private var claws0 = 0f

    companion object { /** quando o núcleo acende (e as informações saem dele) */ const val IGNITE = 0.95f }
}

@Composable
internal fun rememberTurbine(goal: () -> Float, isReady: Boolean): TurbineState {
    val s = remember { TurbineState() }; val done by rememberUpdatedState(isReady)
    LaunchedEffect(s) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now -> val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now; s.step(dt, goal(), done) }
    }
    return s
}

private fun at(c: Offset, r: Float, deg: Float) = Offset(c.x + cos(deg * RAD) * r, c.y + sin(deg * RAD) * r)

/** uma peça que é desenhada uma vez e depois só gira */
@Composable
private fun BoxScope.Piece(spin: () -> Float, alpha: () -> Float = { 1f }, scale: () -> Float = { 1f }, draw: androidx.compose.ui.draw.CacheDrawScope.() -> androidx.compose.ui.draw.DrawResult) {
    Spacer(Modifier.fillMaxSize().align(Alignment.Center).graphicsLayer {
        rotationZ = spin(); this.alpha = alpha(); val k = scale(); scaleX = k; scaleY = k; compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithCache(draw))
}

@Composable
internal fun CryoTurbine(state: TurbineState, modifier: Modifier = Modifier) {
    val ice0 = CryoGlassColors.Ice; val aurora0 = CryoGlassColors.Aurora; val deep = CryoGlassColors.Deep; val navy = CryoGlassColors.Navy
    Box(
        modifier.graphicsLayer {
            val t = state.time; val open = overshoot(t, 0.05f, 0.95f, 1.2f)
            //entra virada de lado e depois fica balançando de leve, como se flutuasse
            rotationY = -62f * (1f - smooth(t, 0.05f, 0.9f)) + 7f * sin(t * 0.62f); rotationX = 18f * (1f - smooth(t, 0.05f, 0.9f)) + 4.5f * cos(t * 0.47f)
            cameraDistance = 11f; val k = 0.55f + 0.45f * open; scaleX = k; scaleY = k; alpha = smooth(t, 0f, 0.35f); clip = false
        },
        contentAlignment = Alignment.Center
    ) {
        // ---- brilho atrás de tudo ----
        Spacer(Modifier.fillMaxSize().graphicsLayer {
            val b = 0.72f + 0.18f * sin(state.time * 1.9f) + 0.5f * exp(-state.wave * 2.4f) ; alpha = (b * smooth(state.time, 0.3f, TurbineState.IGNITE)).coerceIn(0f, 1f); scaleX = 1.42f; scaleY = 1.42f
        }.drawWithCache {
            val r = size.minDimension / 2f; val g = safeRadialGradient(0f to ice0.copy(alpha = 0.55f), 0.45f to ice0.copy(alpha = 0.26f), 0.72f to aurora0.copy(alpha = 0.13f), 1f to Color.Transparent, center = Offset(size.width / 2f, size.height / 2f), radius = r)
            onDrawBehind { drawCircle(g, r) }
        })
        // ---- base: prato escuro com a borda metálica ----
        Piece({ 0f }) {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f)
            val plate = safeRadialGradient(0f to lerp(navy, ice0, 0.10f), 0.62f to deep, 1f to Color(0xFF020409), center = c, radius = r * 0.83f)
            val rim = Brush.sweepGradient(listOf(Color(0xFF05070D), lerp(deep, Color.White, 0.42f), Color(0xFF05070D), lerp(deep, ice0, 0.38f), Color(0xFF05070D), lerp(deep, Color.White, 0.30f), Color(0xFF05070D)), c)
            onDrawBehind {
                drawCircle(plate, r * 0.83f, c)
                drawCircle(rim, r * 0.805f, c, style = Stroke(r * 0.040f))
                drawCircle(Color.Black.copy(alpha = 0.6f), r * 0.78f, c, style = Stroke(r * 0.012f))
                drawCircle(ice0.copy(alpha = 0.28f), r * 0.826f, c, style = Stroke(r * 0.005f))
                //grelha por trás das pás
                for (k in 1..5) drawCircle(ice0.copy(alpha = 0.055f), r * (0.28f + k * 0.085f), c, style = Stroke(r * 0.004f))
                for (i in 0 until 36) drawLine(ice0.copy(alpha = 0.05f), at(c, r * 0.30f, i * 10f), at(c, r * 0.76f, i * 10f), r * 0.004f)
            }
        }
        // ---- ventoinha: três cópias atrasadas fazem o borrão do giro ----
        for (ghost in 3 downTo 0) Piece(
            spin = { state.fan - ghost * (2.5f + 8.5f * state.rush) },
            alpha = { val on = smooth(state.time, 0.15f, 0.6f); if (ghost == 0) on * (1f - 0.35f * state.rush) else on * (0.12f + 0.24f * state.rush) * (1f - ghost * 0.24f) },
            scale = { 0.75f + 0.25f * smooth(state.time, 0.15f, 0.75f) }
        ) {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f); val blade = blade(c, r); val edge = bladeEdge(c, r)
            val body = safeRadialGradient(0.30f to lerp(deep, Color.Black, 0.35f), 0.60f to lerp(navy, ice0, 0.20f), 0.86f to lerp(navy, lerp(ice0, aurora0, 0.35f), 0.60f), 1f to lerp(lerp(ice0, aurora0, 0.5f), Color.White, 0.40f), center = c, radius = r * 0.765f)
            val lit = safeRadialGradient(0.36f to ice0.copy(alpha = 0.10f), 0.80f to lerp(ice0, Color.White, 0.45f), 1f to Color.White, center = c, radius = r * 0.765f)
            val tail = Path().apply { val d = at(c, r * 0.738f, 53.5f); val e = at(c, r * 0.33f, 23.5f); val d1 = at(c, r * 0.61f, 37.6f); val d2 = at(c, r * 0.45f, 27.2f); moveTo(d.x, d.y); cubicTo(d1.x, d1.y, d2.x, d2.y, e.x, e.y) }
            val tint = safeRadialGradient(0.42f to Color.Transparent, 1f to aurora0.copy(alpha = 0.95f), center = c, radius = r * 0.765f)
            val back = safeRadialGradient(0.4f to Color.Black.copy(alpha = 0.75f), 1f to Color.Black.copy(alpha = 0.10f), center = c, radius = r * 0.765f)
            onDrawBehind {
                for (i in 0 until BLADES) rotate(i * 360f / BLADES, c) {
                    rotate(4.5f, c) { drawPath(blade, back) }
                    drawPath(blade, body)
                    drawPath(edge, aurora0.copy(alpha = 0.20f), style = Stroke(r * 0.030f, cap = StrokeCap.Round))
                    drawPath(edge, lit, style = Stroke(r * 0.0105f, cap = StrokeCap.Round))
                    drawPath(tail, tint, style = Stroke(r * 0.0065f, cap = StrokeCap.Round))
                }
            }
        }
        // ---- luz parada por cima das pás: elas piscam quando passam ----
        Spacer(Modifier.fillMaxSize().graphicsLayer { alpha = 0.55f * smooth(state.time, 0.5f, 1.1f); rotationZ = 6f * sin(state.time * 0.8f) }.drawWithCache {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f); val w = Color.White
            val sheen = Brush.sweepGradient(0f to Color.Transparent, 0.07f to Color.Transparent, 0.13f to aurora0.copy(alpha = 0.34f), 0.19f to Color.Transparent, 0.56f to Color.Transparent, 0.63f to w.copy(alpha = 0.40f), 0.70f to Color.Transparent, 1f to Color.Transparent, center = c)
            val ring = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r * 0.76f)) }
            onDrawBehind { drawPath(ring, sheen, blendMode = BlendMode.Plus) }
        })
        // ---- anel de LED: dois cometas correndo em volta ----
        for (layer in 0..1) Piece(spin = { if (layer == 0) state.led else -state.led * 0.55f }, alpha = { smooth(state.time, 0.35f, 1f) * (if (layer == 0) 1f else 0.75f) }) {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f); val w = Color.White
            val a = if (layer == 0) ice0 else aurora0; val b = if (layer == 0) aurora0 else ice0
            val sweep = if (layer == 0) Brush.sweepGradient(0f to Color.Transparent, 0.22f to a.copy(alpha = 0.55f), 0.40f to b, 0.488f to w, 0.496f to Color.Transparent, 0.5f to Color.Transparent, 0.72f to a.copy(alpha = 0.55f), 0.90f to b, 0.988f to w, 0.996f to Color.Transparent, 1f to Color.Transparent, center = c)
                else Brush.sweepGradient(0f to w, 0.05f to a, 0.22f to Color.Transparent, 0.62f to Color.Transparent, 0.622f to w, 0.68f to b, 0.82f to Color.Transparent, 0.999f to Color.Transparent, 1f to w, center = c)
            val rr = if (layer == 0) r * 0.845f else r * 0.300f; val th = if (layer == 0) r * 0.018f else r * 0.011f
            onDrawBehind {
                drawCircle(sweep, rr, c, 0.10f, Stroke(th * 6.5f)); drawCircle(sweep, rr, c, 0.20f, Stroke(th * 3.4f)); drawCircle(sweep, rr, c, 1f, Stroke(th))
            }
        }
        // ---- o jogo abriu: o LED passa para verde ----
        Piece(spin = { -state.led * 0.8f }, alpha = { state.ready }) {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f)
            val sweep = Brush.sweepGradient(listOf(CryoReady.copy(alpha = 0.55f), CryoReady, Color.White, CryoReady.copy(alpha = 0.55f), CryoReady, Color.White, CryoReady.copy(alpha = 0.55f)), c)
            onDrawBehind { for ((rr, th) in listOf(r * 0.845f to r * 0.018f, r * 0.300f to r * 0.011f)) { drawCircle(sweep, rr, c, 0.12f, Stroke(th * 6.5f)); drawCircle(sweep, rr, c, 0.24f, Stroke(th * 3.4f)); drawCircle(sweep, rr, c, 1f, Stroke(th)) } }
        }
        // ---- anel de líquido gelado: bolhas correndo dentro do tubo da borda ----
        for (layer in 0..1) Piece(spin = { (if (layer == 0) 38f else -24f) * state.time + (if (layer == 0) 0.10f else -0.05f) * state.fan }, alpha = { smooth(state.time, 0.7f, 1.3f) }) {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f); val rr = r * 0.805f; val w = Color.White
            val flow = if (layer == 0) Brush.sweepGradient(listOf(Color.Transparent, ice0.copy(alpha = 0.55f), aurora0.copy(alpha = 0.75f), Color.Transparent, ice0.copy(alpha = 0.35f), Color.Transparent), c) else Brush.sweepGradient(listOf(aurora0.copy(alpha = 0.40f), Color.Transparent, ice0.copy(alpha = 0.50f), Color.Transparent, aurora0.copy(alpha = 0.40f)), c)
            onDrawBehind {
                drawCircle(flow, rr, c, 0.85f, Stroke(r * 0.026f))
                for (i in 0 until 16) { val q = at(c, rr + r * 0.006f * ((i * 7) % 3 - 1), i * 47f + layer * 11f + (i * i % 13)); val br = r * (0.0035f + 0.0022f * (i % 4)); drawCircle(w.copy(alpha = 0.75f), br, q); drawCircle(ice0.copy(alpha = 0.25f), br * 2.2f, q) }
            }
        }
        // ---- garras ----
        Piece(spin = { state.claws }, alpha = { smooth(state.time, 0.4f, 0.9f) }, scale = { 1.25f - 0.25f * overshoot(state.time, 0.4f, 1.15f) }) {
            val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f); val rr = r * 0.900f; val box = Offset(c.x - rr, c.y - rr); val sz = Size(rr * 2f, rr * 2f)
            onDrawBehind {
                for (i in 0 until 3) {
                    val a = i * 120f; val col = if (i == 1) aurora0 else ice0
                    drawArc(col.copy(alpha = 0.20f), a, 52f, false, box, sz, style = Stroke(r * 0.072f, cap = StrokeCap.Round))
                    drawArc(Color(0xFF070B14), a, 52f, false, box, sz, style = Stroke(r * 0.046f, cap = StrokeCap.Round))
                    drawArc(col, a, 52f, false, box, sz, style = Stroke(r * 0.026f, cap = StrokeCap.Round))
                    drawArc(Color.White.copy(alpha = 0.85f), a + 4f, 9f, false, box, sz, style = Stroke(r * 0.010f, cap = StrokeCap.Round))
                    for (k in 0..2) drawCircle(col.copy(alpha = 0.8f - k * 0.2f), r * 0.010f, at(c, rr, a + 62f + k * 6f))
                }
            }
        }
        // ---- mostrador, energia, gelo e ondas: o que muda a cada quadro ----
        Canvas(Modifier.fillMaxSize()) { gauge(state, ice0, aurora0) }
        Hub(state, ice0, aurora0, deep, navy)
        Canvas(Modifier.fillMaxSize()) { frost(state, ice0, aurora0) }
    }
}

private const val BLADES = 11

/** pá curva, larga na ponta (o desenho de uma turbina de cooler) */
private fun blade(c: Offset, r: Float): Path = Path().apply {
    val a = at(c, r * 0.27f, 0f); val b = at(c, r * 0.745f, 34f); val d = at(c, r * 0.745f, 55f); val e = at(c, r * 0.27f, 21f)
    moveTo(a.x, a.y)
    val a1 = at(c, r * 0.42f, 0.5f); val a2 = at(c, r * 0.62f, 13f); cubicTo(a1.x, a1.y, a2.x, a2.y, b.x, b.y)
    val t = at(c, r * 0.772f, 45f); quadraticTo(t.x, t.y, d.x, d.y)
    val d1 = at(c, r * 0.61f, 39f); val d2 = at(c, r * 0.43f, 27f); cubicTo(d1.x, d1.y, d2.x, d2.y, e.x, e.y); close()
}
private fun bladeEdge(c: Offset, r: Float): Path = Path().apply {
    val a = at(c, r * 0.31f, 0.2f); val b = at(c, r * 0.742f, 34f); val a1 = at(c, r * 0.44f, 2f); val a2 = at(c, r * 0.62f, 13.4f)
    moveTo(a.x, a.y); cubicTo(a1.x, a1.y, a2.x, a2.y, b.x, b.y)
}

/** mostrador em volta: abre embaixo (onde fica o tempo) e acende conforme o jogo carrega */
private fun DrawScope.gauge(s: TurbineState, ice0: Color, aurora0: Color) {
    val r = size.minDimension / 2f; val c = center; val n = 54; val t = s.time; if (r < 2f) return
    val ice = lerp(ice0, CryoReady, s.ready); val aurora = lerp(aurora0, Color(0xFFD7FFE6), s.ready)
    val drawn = smooth(t, 0.45f, 1.15f); val lit = s.charge * n; val chase = ((t * 0.42f) % 1f) * (n + 14) - 7
    for (i in 0 until n) {
        val f = i / (n - 1f); if (f > drawn) break
        val deg = 122f + 296f * f; val on = (lit - i).coerceIn(0f, 1f); val near = max(0f, 1f - abs(i - chase) / 6f); val big = i % 9 == 0
        val col = lerp(ice, aurora, f); val r0 = r * (if (big) 0.950f else 0.962f); val r1 = r * (0.997f + 0.014f * near)
        if (on > 0f) drawLine(col.copy(alpha = 0.26f * on), at(c, r0, deg), at(c, r1, deg), r * 0.046f, StrokeCap.Round)
        drawLine(lerp(Color.White.copy(alpha = 0.15f), lerp(col, Color.White, 0.25f + 0.6f * near), on).let { if (on == 0f) it.copy(alpha = 0.15f + 0.35f * near) else it }, at(c, r0, deg), at(c, r1, deg), r * 0.022f, StrokeCap.Round)
    }
}

/** ondas de choque, raios e poeira de gelo soprada pela ventoinha */
private fun DrawScope.frost(s: TurbineState, ice0: Color, aurora0: Color) {
    val r = size.minDimension / 2f; val c = center; val t = s.time; if (r < 2f) return
    val ice = lerp(ice0, CryoReady, s.ready); val on = smooth(t, 0.55f, 1.3f)
    for (i in 0 until 40) {
        val seed = (i * 0.61803f) % 1f; val sp = 0.16f + (i % 5) * 0.045f + 0.25f * s.rush; val u = (t * sp + seed) % 1f
        val deg = i * 137.5f + u * (70f + 40f * (i % 3)) ; val rad = r * (0.30f + 1.02f * u); val a = sin(u * PI.toFloat()).pow(1.3f) * on
        val p = at(c, rad, deg); val col = if (i % 3 == 0) aurora0 else if (i % 3 == 1) ice else Color.White
        if (i % 4 == 0) { val q = at(c, rad - r * (0.05f + 0.12f * s.rush), deg - 5f); drawLine(col.copy(alpha = 0.45f * a), q, p, r * 0.007f, StrokeCap.Round) }
        else { drawCircle(col.copy(alpha = 0.16f * a), r * 0.024f, p); drawCircle(col.copy(alpha = 0.9f * a), r * (0.005f + 0.004f * (i % 3)), p) }
    }
    val w = s.wave; if (w < 1.5f && t >= TurbineState.IGNITE) {
        val first = t < TurbineState.IGNITE + 1.6f || s.ready > 0f && s.ready < 1f; val force = if (first) 1f else 0.5f
        for (k in 0..1) {
            val u = ((w - k * 0.12f) / 1.2f).coerceIn(0f, 1f); if (u <= 0f || u >= 1f) continue
            val e = 1f - (1f - u).pow(3); val col = if (k == 0) lerp(ice, Color.White, 0.4f) else aurora0
            drawCircle(col.copy(alpha = 0.55f * force * (1f - u).pow(1.6f)), r * (0.25f + 1.05f * e), c, style = Stroke(r * 0.05f * (1f - u) + 1f))
        }
        //raios que saem do núcleo quando a onda sai
        if (w < 0.42f) for (b in 0 until 5) {
            val tick = (t * 22f).toInt() + b * 31; val dir = b * 72f + (tick * 47 % 60); val path = Path(); var rad = r * 0.24f
            path.moveTo(at(c, rad, dir).x, at(c, rad, dir).y)
            for (k in 1..6) { rad += r * 0.092f; val z = ((tick * (k * 7 + 3)) % 19 - 9) * (1.3f - k * 0.08f); val p = at(c, rad, dir + z); path.lineTo(p.x, p.y) }
            val a = (1f - w / 0.42f) * force
            drawPath(path, ice.copy(alpha = 0.35f * a), style = Stroke(r * 0.030f, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(path, Color.White.copy(alpha = 0.95f * a), style = Stroke(r * 0.007f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (first && w < 0.35f) drawCircle(safeRadialGradient(0f to Color.White.copy(alpha = 0.85f * (1f - w / 0.35f)), 1f to Color.Transparent, center = c, radius = r * 0.95f), r * 0.95f, c, blendMode = BlendMode.Plus)
    }
}

/** miolo: floco de neve girando devagar para um lado e o cristal para o outro */
@Composable
private fun BoxScope.Hub(state: TurbineState, ice0: Color, aurora0: Color, deep: Color, navy: Color) {
    Piece({ 0f }, alpha = { smooth(state.time, 0.1f, 0.5f) }) {
        val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f)
        val dome = safeRadialGradient(0f to lerp(navy, ice0, 0.55f), 0.55f to lerp(deep, navy, 0.6f), 1f to Color(0xFF03050B), center = c, radius = r * 0.285f)
        onDrawBehind { drawCircle(Color.Black.copy(alpha = 0.45f), r * 0.325f, c); drawCircle(dome, r * 0.285f, c); drawCircle(Color.White.copy(alpha = 0.16f), r * 0.283f, c, style = Stroke(r * 0.005f)) }
    }
    Piece({ state.time * -11f }, alpha = { 0.75f * smooth(state.time, 0.5f, 1.1f) }, scale = { 0.4f + 0.6f * overshoot(state.time, 0.5f, 1.2f) }) {
        val r = size.minDimension / 2f; val c = Offset(size.width / 2f, size.height / 2f)
        onDrawBehind {
            for (i in 0 until 6) {
                val a = i * 60f; val th = r * 0.0085f; val col = lerp(ice0, Color.White, 0.35f)
                for (pass in 0..1) {
                    val cc = if (pass == 0) col.copy(alpha = 0.18f) else col.copy(alpha = 0.85f); val w = if (pass == 0) th * 3.4f else th
                    drawLine(cc, c, at(c, r * 0.262f, a), w, StrokeCap.Round)
                    for ((d, l) in listOf(0.125f to 0.050f, 0.180f to 0.062f, 0.228f to 0.030f)) for (sg in intArrayOf(-1, 1)) { val p = at(c, r * d, a); drawLine(cc, p, at(p, r * l, a + sg * 55f), w, StrokeCap.Round) }
                }
            }
        }
    }
    val gem = remember { Gem() }
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension / 2f; if (r < 2f) return@Canvas
        val t = state.time; val k = overshoot(t, 0.30f, 0.95f, 2.2f) * (1f + 0.10f * exp(-state.wave * 5f)); val ice = lerp(ice0, CryoReady, state.ready * 0.8f)
        val glow = 0.66f + 0.16f * sin(t * 2.3f) + 0.5f * exp(-state.wave * 3f); val gr = r * 0.46f
        drawCircle(safeRadialGradient(0f to Color.White.copy(alpha = (glow * 0.95f).coerceIn(0f, 1f)), 0.30f to ice.copy(alpha = (glow * 0.80f).coerceIn(0f, 1f)), 0.62f to ice.copy(alpha = (glow * 0.22f).coerceIn(0f, 1f)), 1f to Color.Transparent, center = center, radius = gr), gr, center, alpha = smooth(t, 0.2f, 0.7f))
        gem.draw(this, center + Offset(0f, r * 0.010f * sin(t * 1.7f)), r * 0.238f * k, t * 1.15f + 5f * (1f - smooth(t, 0.3f, 1.4f)), 0.20f + 0.07f * sin(t * 0.9f), ice, lerp(aurora0, Color(0xFFD7FFE6), state.ready * 0.8f))
    }
}

/** cristal de gelo em 3D: ponta, corpo de seis lados e ponta, com a luz batendo em cada face */
private class Gem {
    private val p = FloatArray(14 * 3); private val q = FloatArray(14 * 3); private val path = Path()
    private val faces = ArrayList<IntArray>()
    init {
        fun v(i: Int, x: Float, y: Float, z: Float) { p[i * 3] = x; p[i * 3 + 1] = y; p[i * 3 + 2] = z }
        v(0, 0f, -1f, 0f); v(13, 0f, 1f, 0f)
        for (i in 0 until 6) { val a = i * 60f * RAD; v(1 + i, cos(a) * 0.50f, -0.40f, sin(a) * 0.50f); v(7 + i, cos(a) * 0.42f, 0.34f, sin(a) * 0.42f) }
        for (i in 0 until 6) { val j = (i + 1) % 6; faces += intArrayOf(0, 1 + i, 1 + j); faces += intArrayOf(1 + i, 7 + i, 7 + j, 1 + j); faces += intArrayOf(13, 7 + j, 7 + i) }
    }
    fun draw(d: DrawScope, c: Offset, s: Float, yaw: Float, pitch: Float, ice: Color, aurora: Color) = with(d) {
        if (s < 1f) return@with
        val sy = sin(yaw); val cy = cos(yaw); val sp = sin(pitch); val cp = cos(pitch)
        for (i in 0 until 14) {
            val x = p[i * 3]; val y = p[i * 3 + 1]; val z = p[i * 3 + 2]; val x1 = x * cy + z * sy; val z1 = -x * sy + z * cy
            q[i * 3] = x1; q[i * 3 + 1] = y * cp - z1 * sp; q[i * 3 + 2] = y * sp + z1 * cp
        }
        for (pass in 0..1) for (f in faces) {
            val a = f[0] * 3; val b = f[1] * 3; val e = f[2] * 3
            val ux = q[b] - q[a]; val uy = q[b + 1] - q[a + 1]; val uz = q[b + 2] - q[a + 2]; val vx = q[e] - q[a]; val vy = q[e + 1] - q[a + 1]; val vz = q[e + 2] - q[a + 2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx; val l = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz)); nx /= l; ny /= l; nz /= l
            //para fora: longe do centro
            var mx = 0f; var my = 0f; var mz = 0f; for (i in f) { mx += q[i * 3]; my += q[i * 3 + 1]; mz += q[i * 3 + 2] }
            if (nx * mx + ny * my + nz * mz < 0f) { nx = -nx; ny = -ny; nz = -nz }
            if ((nz > 0f) != (pass == 1)) continue
            val light = max(0f, nx * -0.45f + ny * -0.62f + nz * 0.64f); val spark = light.pow(9f); val side = (nx * 0.5f + 0.5f).coerceIn(0f, 1f)
            val base = lerp(ice, aurora, side); val col = lerp(lerp(lerp(Color.Black, base, 0.42f), base, min(1f, light * 1.5f)), Color.White, (0.55f * light * light + 0.8f * spark).coerceIn(0f, 1f))
            path.rewind(); for ((n, i) in f.withIndex()) { val px = c.x + q[i * 3] * s; val py = c.y + q[i * 3 + 1] * s; if (n == 0) path.moveTo(px, py) else path.lineTo(px, py) }; path.close()
            drawPath(path, col.copy(alpha = if (pass == 0) 0.35f else 0.90f))
            drawPath(path, Color.White.copy(alpha = if (pass == 0) 0.22f else 0.30f + 0.55f * spark), style = Stroke(s * (if (pass == 0) 0.010f else 0.016f), join = StrokeJoin.Round))
        }
    }
}
