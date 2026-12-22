package com.russoviller.cryogenic.ui.screens.content.companion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * "Deixa que eu pego pra você": a cena em que a Hyoka sai andando da tela, volta trazendo um botão, põe ele do lado,
 * vira, inclina o corpo e clica (uma vez pra abrir, outra pra confirmar). O clique tem três jeitos: com a perninha pra trás,
 * na ponta dos pés e mirando com o braço apoiado; enquanto fala ela não congela: fica viva na pose, esperando.
 *
 * E a cena de abrir o jogo: ela abre a palma da mão esquerda, o botão Jogar surge flutuando em cima dela, espera, toca nele
 * com o indicador e se despede com um tchauzinho (ou um beijinho).
 *
 * Só decide onde ela está, pra onde olha, qual animação toca e onde fica o botão. Quem manda avançar é o assistente
 * (no ritmo da voz); quem desenha é o [CompanionRenderer]. Não depende do Android.
 */
internal class CompanionErrand {
    enum class Stage { OFF, SCOLD, EXIT, AWAY, ENTER, PLACE, READY, PRESS, HOVER, CONFIRM, REST, BACK, OFFER, HOLD, TAP, BYE }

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
    /** o botão Jogar surgiu na palma / ela começou a se despedir */
    var onOffer: (() -> Unit)? = null
    var onBye: (() -> Unit)? = null

    private var t = 0f
    private var at = 0f
    private var yawVel = 0f
    private var yawTo = 0f
    private var speed = 0f
    private var withButton = false
    private var tapped = false
    private var out = 1.6f
    private var goHome = false
    /** jeito de clicar desta vez: 0 = perninha pra trás, 1 = na ponta dos pés, 2 = mirando */
    private var style = -1
    private val suffix: String get() = SUFFIX[style.coerceIn(0, 2)]
    /** mirando com um olho fechado */
    val aiming: Boolean get() = (stage == Stage.BYE && kiss && t - at in 0.98f..1.75f) || style == 2 && ((stage == Stage.PRESS && t - at in 0.34f..1.16f) || (stage == Stage.CONFIRM && t - at in 0.02f..0.64f))
    /** carinha feliz (o pulinho de alegria, as mãos na cintura) */
    val glad: Boolean get() = (stage == Stage.BYE && clip == "bye" && t - at > (if (kiss) 2.55f else 0.10f)) || stage == Stage.CONFIRM && ((style == 1 && t - at in 1.30f..2.15f) || (style == 0 && t - at in 1.25f..2.05f))

    /** olhos fechados mandando o beijinho */
    val eyesClosed: Boolean get() = stage == Stage.BYE && kiss && t - at in 0.38f..0.92f
    private var kiss = false
    private var born = false

    /** já clicou: a borda do botão mostra que está trabalhando */
    val installing: Boolean get() = ((stage == Stage.CONFIRM || stage == Stage.TAP) && tapped) || stage == Stage.REST || stage == Stage.BYE

    private fun go(s: Stage) { stage = s; at = t; tapped = false }
    private fun play(name: String, f: Float, l: Boolean) { clip = name; fade = f; loop = l }

    // ---------------- ordens ----------------
    fun start(yawNow: Float) {
        yaw = yawNow; yawVel = 0f; yawTo = 0f; x = 0f; z = 0f; speed = 0f; stepTime = 0f
        withButton = false; goHome = false; button.reset()
        //nunca o mesmo jeito duas vezes seguidas
        style = if (style < 0) (Math.random() * 3).toInt().coerceIn(0, 2) else (style + 1 + (Math.random() * 2).toInt().coerceIn(0, 1)) % 3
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
    fun press() { if (stage == Stage.READY) { go(Stage.PRESS); play("press$suffix", 0.45f, false) } }
    fun confirm() { if (stage == Stage.HOVER || stage == Stage.PRESS) { go(Stage.CONFIRM); play("press2$suffix", 0.30f, false) } }
    /** Abre a palma da mão esquerda; é dela que o botão Jogar surge. */
    fun offer(yawNow: Float) {
        yaw = yawNow; yawVel = 0f; yawTo = OFFER_YAW; x = 0f; z = 0f; speed = 0f; stepTime = 0f
        withButton = true; goHome = false; kiss = false; born = false; button.reset()
        go(Stage.OFFER); play("offer", 0.45f, false)
    }
    /** Toca no botão da palma e já emenda na despedida; [withKiss] = manda um beijinho antes do tchau. */
    fun tapOffer(withKiss: Boolean) {
        if (stage != Stage.HOLD && stage != Stage.OFFER) return
        kiss = withKiss
        go(Stage.TAP); play("offer_tap", 0.40f, false)
    }
    /** Terminou (ou desistiu): volta pro lugar dela. */
    fun finish() {
        if (stage == Stage.OFF || stage == Stage.BACK) return
        button.vanish()
        //já está no lugar dela: é só baixar as mãos
        if (stage in Stage.OFFER..Stage.BYE) { go(Stage.BACK); play("idle", 0.60f, true); return }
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
            Stage.READY -> { yawTo = PLACE_YAW; button.faceYaw = BUTTON_REST }
            Stage.PRESS -> {
                yawTo = PRESS_YAW; button.faceYaw = BUTTON_PRESS
                //o clique vale quando o dedo encosta de verdade; o tempo é só garantia
                if (!tapped && u > TAP1 - 0.25f) { button.armed = true; if (button.touched || u > TAP1 + 0.16f) tap(false) }
                if (u > dur(clip) - 0.30f) { if (!tapped) tap(false); go(Stage.HOVER); tapped = true; play("hover$suffix", 0.45f, true) }
            }
            Stage.HOVER -> { yawTo = PRESS_YAW; button.faceYaw = BUTTON_HOVER }
            Stage.CONFIRM -> {
                yawTo = if (u < 0.82f) PRESS_YAW else 0f; button.faceYaw = if (u < 0.75f) BUTTON_PRESS else BUTTON_REST
                if (!tapped && u > TAP2 - 0.22f) { button.armed = true; if (button.touched || u > TAP2 + 0.16f) tap(true) }
                if (u > dur(clip) - 0.40f) { go(Stage.REST); play("idle", 0.55f, true); onRest?.invoke() }
            }
            Stage.REST -> yawTo = 0f
            Stage.BACK -> {
                val d = -x
                if (d > 0.03f && u < 6f) { yawTo = BACK_YAW; if (yaw > 25f) want = min(SPEED * 0.8f, 0.08f + d * 3f) }
                else { yawTo = 0f; if (clip != "idle") play("idle", 0.5f, true); if (abs(yaw) < 3f && !button.visible) { x = 0f; z = 0f; stage = Stage.OFF; onEnd?.invoke() } }
            }
            Stage.OFFER -> {
                yawTo = OFFER_YAW; button.faceYaw = -OFFER_YAW
                if (!born && u > BORN) { born = true; button.summon(); onOffer?.invoke() }
                if (u > dur("offer") - 0.30f) { go(Stage.HOLD); play("offer_hold", 0.45f, true) }
            }
            Stage.HOLD -> { yawTo = OFFER_YAW; button.faceYaw = -OFFER_YAW }
            Stage.TAP -> {
                //vira de lado pro dedo chegar pela frente do botão e volta pra pessoa logo depois do toque
                val turned = u < TAPJ + 0.30f
                yawTo = if (turned) TAP_YAW else BYE_YAW; button.faceYaw = if (turned) TAP_FACE else -OFFER_YAW
                if (!tapped && u > TAPJ - 0.22f) { button.armed = true; if (button.touched || u > TAPJ + 0.14f) tap(false) }
                if (u > dur("offer_tap") - 0.40f) { if (!tapped) tap(false); go(Stage.BYE); play(if (kiss) "bye_kiss" else "bye", 0.45f, !kiss); onBye?.invoke() }
            }
            Stage.BYE -> {
                yawTo = BYE_YAW; button.faceYaw = -OFFER_YAW
                if (clip == "bye_kiss" && u > dur("bye_kiss") - 0.40f) play("bye", 0.45f, true)
            }
            Stage.OFF -> {}
        }
        // giro com mola, sem passar do ponto
        val w = if (stage == Stage.PRESS || stage == Stage.CONFIRM || stage == Stage.TAP) 8.5f else 6.8f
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

    private fun tap(confirm: Boolean) {
        tapped = true
        if (!button.touched) button.poke(if (stage == Stage.TAP) TOUCH_J else TOUCH_X, 0f)
        button.armed = false; button.touched = false
        onTap?.invoke(confirm)
    }

    // ---------------- o botão ----------------
    val button = Prop()

    /**
     * O botão que ela traz. Nas mãos dela, ele fica exatamente onde a pegada manda (apoiado nas duas palmas); solto, flutua
     * preso por molas. O dedo empurra de verdade: a face nunca passa pela ponta do dedo, afunda junto com ela, balança se o
     * toque for fora do meio e volta quicando. No toque nasce uma onda que troca o texto.
     */
    class Prop {
        var visible = false; private set
        var held = false; private set
        /** para onde a frente dele aponta quando está solto (graus) */
        var faceYaw = BUTTON_REST
        /** o próximo toque conta como clique */
        var armed = false
        var touched = false
        /** o toque: onde foi (metros, a partir do meio) e há quanto tempo (a onda corre a partir daí); -1 = nenhuma onda */
        var touchX = 0f; private set
        var touchY = 0f; private set
        var wave = -1f; private set
        /** clarão do clique (0..1), quanto está afundado (metros) e quanto já sumiu (0..1) */
        var glow = 0f; private set
        val depth: Float get() = -press
        var gone = 0f; private set
        /** há quanto tempo ele surgiu da palma (-1 = não foi assim): um anel de luz abre em volta */
        var born = -1f; private set
        /** tamanho agora (1 = o botão grande que ela traz) */
        private var size = 1f; private var sizeVel = 0f
        private var palm = false

        private val pos = FloatArray(3); private val vel = FloatArray(3); private val last = FloatArray(3)
        private var yaw = 0f; private var yawVel = 0f
        private var pitch = 0f; private var pitchVel = 0f
        private var roll = 0f; private var rollVel = 0f
        private var press = 0f; private var pressVel = 0f
        private var wobY = 0f; private var wobYVel = 0f; private var wobP = 0f; private var wobPVel = 0f
        private var leave = -1f
        private var age = 0f
        private var fresh = true

        fun reset() {
            visible = false; held = false; leave = -1f; press = 0f; pressVel = 0f; glow = 0f; wave = -1f; gone = 0f; armed = false; touched = false
            wobY = 0f; wobYVel = 0f; wobP = 0f; wobPVel = 0f; faceYaw = BUTTON_REST; vel.fill(0f); yawVel = 0f; pitchVel = 0f; rollVel = 0f
            palm = false; size = 1f; sizeVel = 0f; born = -1f; age = 0f
        }
        fun hold() { reset(); visible = true; held = true; fresh = true }
        fun release() { held = false; age = 0f }
        /** Surge da palma da mão esquerda: nasce pequenininho, cresce passando um tiquinho do tamanho e fica flutuando nela. */
        fun summon() { val f = faceYaw; reset(); faceYaw = f; visible = true; palm = true; fresh = true; size = 0.02f; sizeVel = 2.2f; glow = 1f; born = 0f }
        fun vanish() { if (visible && leave < 0f) leave = 0f }

        /** O toque: clarão, onda a partir do ponto e um empurrãozinho. */
        fun poke(x: Float, y: Float) {
            touched = true; touchX = x; touchY = y; glow = 1f; wave = 0f; pressVel -= 0.35f
        }

        /**
         * [left]/[right] = matrizes (mundo, coluna) dos ossos das mãos; [tip] = ponta do indicador direito (null = longe).
         * Escreve em [out] a matriz do botão.
         */
        fun update(dt: Float, left: FloatArray, right: FloatArray, tip: FloatArray?, out: FloatArray): Boolean {
            if (!visible) return false
            age += dt
            if (held) grip(dt, left, right) else if (palm) hover(dt, left) else drift(dt)
            if (born >= 0f) { born += dt; if (born > 0.7f) born = -1f }
            touch(dt, tip)
            glow *= exp(-dt * 3.6f)
            if (wave >= 0f) { wave += dt; if (wave > WAVE_TIME) wave = -1f }
            var s = 1f
            if (leave >= 0f) {
                leave += dt; val k = (leave / 0.45f).coerceIn(0f, 1f); gone = k
                //incha um tiquinho e encolhe até sumir
                s = if (k < 0.28f) 1f + 0.07f * sin(k / 0.28f * PI.toFloat() / 2f) else 1.07f * (1f - ((k - 0.28f) / 0.72f).let { it * it * (3f - 2f * it) })
                if (k >= 1f) { reset(); return false }
            }
            compose(out, s)
            return true
        }

        /** Apoiado nas palmas: a posição e o giro saem das duas mãos (a pegada foi medida na animação). */
        private fun grip(dt: Float, l: FloatArray, r: FloatArray) {
            val a = FloatArray(3); val b = FloatArray(3); val n = FloatArray(3); val m = FloatArray(3)
            place(l, GRIP_L, a, true); place(r, GRIP_R, b, true); place(l, FRONT_L, n, false); place(r, FRONT_R, m, false)
            val u = FloatArray(3) { a[it] - b[it] }; unit(u)
            for (c in 0..2) n[c] += m[c]
            val d = u[0] * n[0] + u[1] * n[1] + u[2] * n[2]; for (c in 0..2) n[c] -= u[c] * d; unit(n)
            for (c in 0..2) {
                val goal = (a[c] + b[c]) * 0.5f
                vel[c] = if (fresh) 0f else vel[c] + (((goal - last[c]) / dt).coerceIn(-1.5f, 1.5f) - vel[c]) * 0.5f
                pos[c] = goal; last[c] = goal
            }
            val y = atan2(n[0], n[2]) * DEG
            yawVel = if (fresh) 0f else (wrap(y - yaw) / dt).coerceIn(-120f, 120f); yaw = y
            pitch = asin((-n[1]).coerceIn(-1f, 1f)) * DEG; roll = asin((u[1] / cos(pitch / DEG).coerceAtLeast(0.2f)).coerceIn(-1f, 1f)) * DEG
            pitchVel = 0f; rollVel = 0f; fresh = false
        }

        /** Em cima da palma: segue a mão com um pouquinho de atraso, como se fosse preso por um ímã. */
        private fun hover(dt: Float, l: FloatArray) {
            val c0 = FloatArray(3); place(l, PALM, c0, true)
            sizeVel += ((PLAY_SIZE - size) * 150f - sizeVel * 15.5f) * dt; size = (size + sizeVel * dt).coerceAtLeast(0.01f)
            val full = (size / PLAY_SIZE).coerceIn(0f, 1f); val a = (if (fresh) faceYaw else yaw) / DEG
            val goal = floatArrayOf(c0[0] + cos(a) * PALM_OUT * full, c0[1] + 0.022f + (PALM_LIFT - 0.022f) * full + 0.005f * sin(age * 2.3f), c0[2] - sin(a) * PALM_OUT * full)
            if (fresh) { fresh = false; for (c in 0..2) { pos[c] = goal[c]; vel[c] = 0f; last[c] = goal[c] }; yaw = faceYaw - 55f }
            for (c in 0..2) {
                val v = ((goal[c] - last[c]) / dt).coerceIn(-1.5f, 1.5f); last[c] = goal[c]
                vel[c] += ((goal[c] - pos[c]) * 210f + (v - vel[c]) * 22f) * dt; pos[c] += vel[c] * dt
            }
            yawVel += (wrap(faceYaw - yaw) * 60f - yawVel * 12.5f) * dt; yaw += yawVel * dt
            pitchVel += ((-3f + 1.4f * sin(age * 1.7f) - pitch) * 40f - pitchVel * 9f) * dt; pitch += pitchVel * dt
            rollVel += ((-vel[0] * 14f + 1.2f * sin(age * 1.3f) - roll) * 60f - rollVel * 9f) * dt; roll += rollVel * dt
        }

        /** Solto: flutua até o lugar dele, balançando de leve. */
        private fun drift(dt: Float) {
            val calm = min(1f, age / 1.2f)
            for (c in 0..2) {
                val goal = REST[c] + if (c == 1) sin(age * 1.7f) * 0.006f * calm else 0f
                vel[c] += ((goal - pos[c]) * 40f - vel[c] * 9.6f) * dt; pos[c] += vel[c] * dt
            }
            yawVel += (wrap(faceYaw - yaw) * 44f - yawVel * 10.5f) * dt; yaw += yawVel * dt
            pitchVel += ((1.2f * sin(age * 1.3f) * calm - pitch) * 40f - pitchVel * 9f) * dt; pitch += pitchVel * dt
            rollVel += ((0.9f * sin(age * 1.1f + 1f) * calm - roll) * 40f - rollVel * 8f) * dt; roll += rollVel * dt
        }

        /** O dedo na frente do botão: encostou, empurra. */
        private fun touch(dt: Float, tip: FloatArray?) {
            var push = 0f; var lx = 0f; var ly = 0f
            if (!held && leave < 0f && tip != null) {
                axes(yaw, pitch, roll)
                val dx = tip[0] - pos[0]; val dy = tip[1] - pos[1]; val dz = tip[2] - pos[2]
                //em medidas do botão grande (o da palma é o mesmo, só que menor)
                lx = (dx * U[0] + dy * U[1] + dz * U[2]) / size; ly = (dx * V[0] + dy * V[1] + dz * V[2]) / size
                val lz = (dx * N[0] + dy * N[1] + dz * N[2]) / size
                val r = H / 2f; val ox = (abs(lx) - (W / 2f - r)).coerceAtLeast(0f)
                if (sqrt(ox * ox + ly * ly) < r - 0.004f && lz > -0.045f) push = (D / 2f + SKIN - lz).coerceIn(0f, 0.045f)
            }
            if (push > 0f) {
                if (armed && !touched) poke(lx, ly)
                if (-press < push) { pressVel = ((-push - press) / dt).coerceIn(-0.6f, 0.6f); press = -push }
            }
            pressVel += (-press * 620f - pressVel * 21f) * dt; press += pressVel * dt
            if (push > 0f && -press < push) press = -push
            press = press.coerceIn(-0.045f, 0.014f)
            //fora do meio, o lado apertado vai mais pra trás
            wobYVel += ((lx * push * 1500f - wobY) * 420f - wobYVel * 15f) * dt; wobY += wobYVel * dt
            wobPVel += ((-ly * push * 1500f - wobP) * 420f - wobPVel * 15f) * dt; wobP += wobPVel * dt
        }

        private val U = FloatArray(3); private val V = FloatArray(3); private val N = FloatArray(3)
        private fun axes(yawD: Float, pitchD: Float, rollD: Float) {
            val a = yawD / DEG; val p = pitchD / DEG; val r = rollD / DEG
            val ca = cos(a); val sa = sin(a); val cp = cos(p); val sp = sin(p); val cr = cos(r); val sr = sin(r)
            //Ry * Rx * Rz
            U[0] = ca * cr + sa * sp * sr; U[1] = cp * sr; U[2] = -sa * cr + ca * sp * sr
            V[0] = -ca * sr + sa * sp * cr; V[1] = cp * cr; V[2] = sa * sr + ca * sp * cr
            N[0] = sa * cp; N[1] = -sp; N[2] = ca * cp
        }

        private fun compose(o: FloatArray, s: Float) {
            axes(yaw + wobY.coerceIn(-9f, 9f), pitch + wobP.coerceIn(-9f, 9f), roll)
            //apertado ele amassa: um pouco mais fino e mais largo
            val q = (-press).coerceIn(-0.014f, 0.045f); val k = s * size; val wide = k * (1f + 0.55f * q); val thin = k * (1f - 2.6f * q)
            for (c in 0..2) {
                o[c] = U[c] * wide; o[4 + c] = V[c] * wide; o[8 + c] = N[c] * thin
                o[12 + c] = pos[c] + N[c] * press * size
            }
            o[3] = 0f; o[7] = 0f; o[11] = 0f; o[15] = 1f
        }

        private fun place(m: FloatArray, p: FloatArray, out: FloatArray, point: Boolean) {
            for (c in 0..2) {
                var x = if (point) m[12 + c] else 0f
                for (k in 0..2) { val l = sqrt(m[k * 4] * m[k * 4] + m[k * 4 + 1] * m[k * 4 + 1] + m[k * 4 + 2] * m[k * 4 + 2]).coerceAtLeast(1e-6f); x += m[k * 4 + c] / l * p[k] }
                out[c] = x
            }
        }
        private fun unit(v: FloatArray) { val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-6f); for (c in 0..2) v[c] /= l }
        private fun wrap(a: Float): Float { var x = a % 360f; if (x > 180f) x -= 360f; if (x < -180f) x += 360f; return x }

        /** Ponta do indicador direito, a partir do último osso dele. */
        fun fingertip(bone: FloatArray, out: FloatArray) = place(bone, TIP, out, true)
    }

    companion object {
        private const val DEG = (180.0 / PI).toFloat()
        /** velocidade do ciclo de andar (metros por segundo), igual à da animação */
        const val SPEED = 0.7609f
        /** ela para um pouco à esquerda do meio, com o botão à direita */
        const val STAND_X = 0.34f
        private const val EXIT_YAW = -100f
        private const val ENTER_YAW = 74f
        private const val PLACE_YAW = 22f
        private const val PRESS_YAW = 70f
        private const val BACK_YAW = 78f
        private const val RELEASE = 0.86f
        private const val TAP1 = 0.98f
        private const val TAP2 = 0.46f
        private val SUFFIX = arrayOf("", "_b", "_c")
        /** cena de abrir o jogo: quando o botão surge, quando o dedo toca, e pra onde ela e o botão viram */
        val PLAY_CLIPS = listOf("offer", "offer_hold", "offer_tap", "bye", "bye_kiss")
        private const val BORN = 0.58f
        private const val TAPJ = 0.95f
        private const val OFFER_YAW = 12f
        private const val TAP_YAW = 40f
        private const val TAP_FACE = -25f
        private const val BYE_YAW = 8f
        private const val PLAY_SIZE = 0.60f
        private const val TOUCH_J = -0.130f
        /** meio da palma no osso da mão esquerda; o botão flutua acima dela, um pouco pra fora */
        private val PALM = floatArrayOf(0.0143f, 0.0679f, 0.0109f)
        private const val PALM_LIFT = 0.108f
        private const val PALM_OUT = 0.036f
        /** as animações de cada jeito de clicar */
        val CLIPS = listOf("walk", "carry", "place") + SUFFIX.flatMap { listOf("press$it", "hover$it", "press2$it") }

        /** medidas do botão (metros); as mesmas da malha e das animações */
        const val W = 0.450f
        const val H = 0.156f
        const val D = 0.044f
        private const val SKIN = 0.0025f
        /** quanto dura a onda do toque */
        const val WAVE_TIME = 0.95f
        /** onde ele flutua, e para onde olha parado, na hora do clique e enquanto ela fala inclinada */
        private val REST = floatArrayOf(0.2542f, 1.1219f, 0.4521f)
        private const val BUTTON_REST = -15f
        private const val BUTTON_PRESS = -38f
        private const val BUTTON_HOVER = -29f
        private const val TOUCH_X = -0.163f
        /** a pegada, no espaço do osso de cada mão: ponto do botão em cima da palma e direção da frente dele */
        private val GRIP_L = floatArrayOf(0.0813f, 0.0657f, 0.0628f)
        private val GRIP_R = floatArrayOf(-0.0779f, 0.0657f, 0.0670f)
        private val FRONT_L = floatArrayOf(-0.0557f, 0.9950f, 0.0825f)
        private val FRONT_R = floatArrayOf(0.0599f, 0.9950f, 0.0794f)
        private val TIP = floatArrayOf(0.0026f, 0.0237f, 0.0012f)

        private fun tan(deg: Float): Float { val a = deg / DEG; return sin(a) / cos(a) }
        private inline fun spring(x: Float, to: Float, w: Float, dt: Float, v: Float, setV: (Float) -> Unit): Float {
            val e = exp(-w * dt); val d = x - to; val q = (v + w * d) * dt
            setV((v - w * q) * e); return to + (d + q) * e
        }
    }
}
