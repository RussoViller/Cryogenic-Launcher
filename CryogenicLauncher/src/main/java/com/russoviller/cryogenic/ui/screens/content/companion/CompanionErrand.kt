package com.russoviller.cryogenic.ui.screens.content.companion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * "Deixa que eu pego pra você": a cena em que a Hyoka sai andando da tela, volta trazendo um botão, põe ele do lado,
 * vira, inclina o corpo e clica (uma vez pra abrir, outra pra confirmar).
 *
 * Só decide onde ela está, pra onde olha, qual animação toca e onde fica o botão. Quem manda avançar é o assistente
 * (no ritmo da voz); quem desenha é o [CompanionRenderer]. Não depende do Android.
 */
internal class CompanionErrand {
    enum class Stage { OFF, SCOLD, EXIT, AWAY, ENTER, PLACE, READY, PRESS, HOVER, CONFIRM, REST, BACK }

    var stage = Stage.OFF; private set
    val active: Boolean get() = stage != Stage.OFF

    /** deslocamento dela no chão (metros) e giro do corpo (graus) */
    var x = 0f; private set
    var z = 0f; private set
    var yaw = 0f; private set
    /** animação de agora: nome, mistura e se repete; andando, o passo segue a distância percorrida (o pé não escorrega) */
    var clip = "idle"; private set
    var fade = 0.45f; private set
    var loop = true; private set
    val walking: Boolean get() = clip == "walk" || clip == "carry"
    var stepTime = 0f; private set

    /** avisos para o assistente (na thread da tela) */
    var onAway: (() -> Unit)? = null
    var onReady: (() -> Unit)? = null
    var onTap: ((confirm: Boolean) -> Unit)? = null
    var onRest: (() -> Unit)? = null
    var onEnd: (() -> Unit)? = null

    private var t = 0f
    private var at = 0f
    private var yawVel = 0f
    private var yawTo = 0f
    private var speed = 0f
    private var withButton = false
    private var tapped = false
    private var out = 1.6f
    private var goHome = false

    private fun go(s: Stage) { stage = s; at = t; tapped = false }
    private fun play(name: String, f: Float, l: Boolean) { clip = name; fade = f; loop = l }

    // ---------------- ordens ----------------
    fun start(yawNow: Float) {
        yaw = yawNow; yawVel = 0f; yawTo = 0f; x = 0f; z = 0f; speed = 0f; stepTime = 0f
        withButton = false; goHome = false; button.reset()
        go(Stage.SCOLD); play("talk_d", 0.45f, false)
    }
    /** Volta pra tela; [button] = trazendo o botão. Só vale depois de sair. */
    fun comeBack(button: Boolean) {
        if (stage != Stage.AWAY) return
        withButton = button
        yaw = ENTER_YAW; yawTo = ENTER_YAW; yawVel = 0f
        x = -out; z = -(out + STAND_X) / tan(ENTER_YAW)
        speed = SPEED; stepTime = 0f
        go(Stage.ENTER); play(if (button) "carry" else "walk", 0f, true)
        if (button) this.button.hold()
    }
    fun press() { if (stage == Stage.READY) { go(Stage.PRESS); play("press", 0.45f, false) } }
    fun confirm() { if (stage == Stage.HOVER || stage == Stage.PRESS) { go(Stage.CONFIRM); play("press2", 0.25f, false) } }
    /** Terminou (ou desistiu): volta pro lugar dela. */
    fun finish() {
        if (stage == Stage.OFF || stage == Stage.BACK) return
        button.vanish()
        //fora da tela: volta de mãos vazias e vai direto pro lugar
        if (stage == Stage.AWAY) { goHome = true; comeBack(false); return }
        go(Stage.BACK); play("walk", 0.4f, true); speed = 0f
    }
    fun cancel() { stage = Stage.OFF; x = 0f; z = 0f; speed = 0f; button.reset() }

    // ---------------- quadro ----------------
    /** [halfWidth] = metade da largura visível da sala (metros) na distância dela. */
    fun step(dt: Float, halfWidth: Float, dur: (String) -> Float) {
        if (stage == Stage.OFF) return
        t += dt
        out = max(1.15f, halfWidth) + 0.55f
        val u = t - at
        var want = 0f                       //velocidade pedida
        when (stage) {
            Stage.SCOLD -> { yawTo = 0f; if (u > 1.75f) { go(Stage.EXIT); play("walk", 0.5f, true) } }
            Stage.EXIT -> {
                yawTo = EXIT_YAW
                if (yaw < -35f) want = SPEED
                if (x < -out) { go(Stage.AWAY); play("idle", 0f, true); onAway?.invoke() }
            }
            Stage.AWAY -> {}
            Stage.ENTER -> {
                val dx = -STAND_X - x; val dz = -z; val d = sqrt(dx * dx + dz * dz)
                if (d > 0.12f) yawTo = atan2(dx, dz) * DEG
                want = min(SPEED, 0.10f + d * 3.4f)
                if (d < 0.035f || dx < 0.01f) {
                    if (withButton) { go(Stage.PLACE); play("place", 0.40f, false) }
                    else { go(Stage.REST); play("idle", 0.5f, true); onRest?.invoke(); if (goHome) finish() }
                }
            }
            Stage.PLACE -> {
                yawTo = PLACE_YAW
                if (u > RELEASE && button.held) button.release()
                if (u > dur("place") - 0.35f) { go(Stage.READY); play("idle", 0.5f, true); onReady?.invoke() }
            }
            Stage.READY -> yawTo = PLACE_YAW
            Stage.PRESS -> {
                yawTo = PRESS_YAW
                if (!tapped && u > TAP1) { tapped = true; button.tap(); onTap?.invoke(false) }
                if (u > dur("press") - 0.05f) { go(Stage.HOVER); tapped = true }
            }
            Stage.HOVER -> yawTo = PRESS_YAW
            Stage.CONFIRM -> {
                yawTo = if (u < 0.78f) PRESS_YAW else 0f
                if (!tapped && u > TAP2) { tapped = true; button.tap(); onTap?.invoke(true) }
                if (u > dur("press2") - 0.40f) { go(Stage.REST); play("idle", 0.55f, true); onRest?.invoke() }
            }
            Stage.REST -> yawTo = 0f
            Stage.BACK -> {
                val d = -x
                if (d > 0.03f && u < 6f) { yawTo = BACK_YAW; if (yaw > 25f) want = min(SPEED * 0.8f, 0.08f + d * 3f) }
                else { yawTo = 0f; if (clip != "idle") play("idle", 0.5f, true); if (abs(yaw) < 3f) { x = 0f; z = 0f; stage = Stage.OFF; onEnd?.invoke() } }
            }
            Stage.OFF -> {}
        }
        // giro com mola, sem passar do ponto
        val w = if (stage == Stage.PRESS || stage == Stage.CONFIRM) 8.5f else 6.8f
        yaw = spring(yaw, yawTo, w, dt, yawVel) { yawVel = it }
        speed += (want - speed) * (1f - exp(-dt * 9f))
        if (stage == Stage.EXIT || stage == Stage.ENTER || (stage == Stage.BACK && clip == "walk")) {
            val a = yaw / DEG; val go = speed * dt
            if (stage == Stage.ENTER || stage == Stage.BACK) {
                //em linha reta até o lugar
                val tx = if (stage == Stage.ENTER) -STAND_X else 0f
                val dx = tx - x; val dz = -z; val d = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f); val m = min(go, d)
                x += dx / d * m; z += dz / d * m
            } else { x += sin(a) * go; z += cos(a) * go }
            stepTime += go / SPEED
        }
    }

    // ---------------- o botão ----------------
    val button = Prop()

    /** Objeto que ela traz: acompanha as mãos, é solto com um empurrãozinho, flutua, afunda quando clicada e some. */
    class Prop {
        var visible = false; private set
        var held = false; private set
        /** troca o que está escrito quando ele está de costas/de lado, no meio da volta */
        var onFlip: (() -> Unit)? = null
        private val pos = FloatArray(3); private val vel = FloatArray(3)
        private var yaw = 0f; private var yawVel = 0f
        private var tilt = 0f; private var tiltVel = 0f
        private var press = 0f; private var pressVel = 0f
        private var spin = -1f; private var flipped = true
        private var leave = -1f
        private var grow = 0f
        private var age = 0f
        /** clarão do clique (0..1) */
        var glow = 0f; private set

        fun reset() { visible = false; held = false; leave = -1f; spin = -1f; press = 0f; pressVel = 0f; glow = 0f; grow = 0f }
        fun hold() { reset(); visible = true; held = true; grow = 1f }
        fun release() { held = false; age = 0f }
        fun tap() { pressVel -= 0.55f; glow = 1f; spin = 0f; flipped = false }
        fun vanish() { if (visible && leave < 0f) leave = 0f }

        /** Atualiza com as mãos dela (mundo) e escreve a matriz 4x4 (coluna) do botão em [out]. */
        fun update(dt: Float, left: FloatArray, right: FloatArray, out: FloatArray): Boolean {
            if (!visible) return false
            age += dt
            if (held) {
                val ux = left[0] - right[0]; val uy = left[1] - right[1]; val uz = left[2] - right[2]
                val h = sqrt(ux * ux + uz * uz).coerceAtLeast(1e-4f)
                val ny = atan2(-uz, ux) * DEG
                for (c in 0..2) {
                    val goal = (left[c] + right[c]) * 0.5f + if (c == 1) 0.045f else 0f
                    vel[c] = if (age > 0.05f) ((goal - pos[c]) / dt).coerceIn(-2f, 2f) else 0f; pos[c] = goal
                }
                //um pouco pra frente das palmas
                val a = ny / DEG; pos[0] += sin(a) * 0.035f; pos[2] += cos(a) * 0.035f
                yawVel = 0f; yaw = ny; tilt = atan2(uy, h) * DEG * 0.7f; tiltVel = 0f
            } else {
                val bob = sin(age * 1.7f) * 0.008f * min(1f, age / 1.2f)
                for (c in 0..2) {
                    val goal = REST[c] + if (c == 1) bob else 0f
                    vel[c] += ((goal - pos[c]) * 46f - vel[c] * 9.2f) * dt; pos[c] += vel[c] * dt
                }
                yawVel += ((REST_YAW - yaw) * 46f - yawVel * 9.0f) * dt; yaw += yawVel * dt
                tiltVel += ((0f - tilt) * 60f - tiltVel * 8f) * dt; tilt += tiltVel * dt
            }
            pressVel += (-press * 900f - pressVel * 34f) * dt; press += pressVel * dt
            glow *= exp(-dt * 4.2f)
            var roll = 0f
            if (spin >= 0f) {
                //depois do clique dá uma volta inteira e mostra o texto novo
                spin += dt
                val k = ((spin - 0.10f) / 0.62f).coerceIn(0f, 1f); val e = k * k * k * (k * (6 * k - 15) + 10)
                roll = e * 360f
                if (!flipped && e >= 0.25f) { flipped = true; onFlip?.invoke() }
                if (k >= 1f) spin = -1f
            }
            var s = grow
            if (leave >= 0f) {
                leave += dt; val k = (leave / 0.42f).coerceIn(0f, 1f)
                s *= (1f - k) * (1f + 1.6f * k); roll += 220f * k * k
                if (k >= 1f) { reset(); return false }
            }
            compose(out, s, roll)
            return true
        }

        private fun compose(o: FloatArray, s: Float, roll: Float) {
            val a = yaw / DEG; val b = tilt / DEG; val r = roll / DEG
            val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b); val cr = cos(r); val sr = sin(r)
            //eixos: u = direita do texto, v = cima, n = frente (gira em volta de u no clique)
            val u = floatArrayOf(ca * cb, sb, -sa * cb)
            val v0 = floatArrayOf(-ca * sb, cb, sa * sb); val n0 = floatArrayOf(sa, 0f, ca)
            for (c in 0..2) {
                val v = v0[c] * cr + n0[c] * sr; val n = n0[c] * cr - v0[c] * sr
                o[c] = u[c] * s; o[4 + c] = v * s; o[8 + c] = n * s
                o[12 + c] = pos[c] + n0[c] * press.coerceIn(-0.035f, 0.02f)
            }
            o[3] = 0f; o[7] = 0f; o[11] = 0f; o[15] = 1f
        }
    }

    companion object {
        private const val DEG = (180.0 / PI).toFloat()
        /** velocidade do ciclo de andar (metros por segundo), igual à da animação */
        const val SPEED = 0.7609f
        /** ela para um pouco à esquerda do meio, com o botão à direita */
        const val STAND_X = 0.34f
        private const val EXIT_YAW = -100f
        private const val ENTER_YAW = 74f
        private const val PLACE_YAW = 26f
        private const val PRESS_YAW = 62f
        private const val BACK_YAW = 78f
        private const val RELEASE = 0.84f
        private const val TAP1 = 0.98f
        private const val TAP2 = 0.42f
        /** onde a ponta do dedo encosta quando ela inclina (medido na animação) */
        private val REST = floatArrayOf(0.243f, 1.150f, 0.506f)
        private const val REST_YAW = -22f

        private fun tan(deg: Float): Float { val a = deg / DEG; return sin(a) / cos(a) }
        private inline fun spring(x: Float, to: Float, w: Float, dt: Float, v: Float, setV: (Float) -> Unit): Float {
            val e = exp(-w * dt); val d = x - to; val q = (v + w * d) * dt
            setV((v - w * q) * e); return to + (d + q) * e
        }
    }
}
