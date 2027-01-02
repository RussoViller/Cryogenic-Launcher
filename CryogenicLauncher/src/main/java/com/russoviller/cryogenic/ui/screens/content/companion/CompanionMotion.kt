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

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Movimento da Hyoka por cima das animações do GLB. A cada quadro recebe a pose da animação e devolve a pose final:
 *
 * 1. Troca de animação por inércia: a pose nova começa valendo na hora e a diferença para a pose que estava na
 *    tela (com a velocidade que ela tinha) se dissolve numa curva de quinto grau. Nada para nem "derrete" no meio.
 * 2. Molas nos ossos: cabeça, braços, mãos e dedos seguem a animação com um pouco de atraso, passam do ponto e assentam.
 * 3. Vida: microbalanços que nunca se repetem, para ela nunca ficar congelada.
 * 4. Cadeias (cabelo, franja, abas, saia): vários segmentos com mola, vento, inércia e colisão. As abas do cinto são duas camadas, e cada
 *    uma fica por fora da que está embaixo dela: a comprida por cima da saia, a curta por cima da comprida ([keepOver]). O pano da saia encosta no corpo
 *    de verdade ([CompanionBody]) e desliza por cima dele em vez de entrar, pule ela, ande ou se incline para onde for ([drape]).
 * 5. Mãos: uma nunca entra na outra, nem quando as molas ou a troca de animação levariam para lá ([handsApart]). Onde a animação encosta a
 *    mão no corpo (cintura, peito, rosto), ela fica grudada naquele ponto enquanto o tronco respira e balança ([holdOn]), e nunca entra nele:
 *    a distância até a roupa é medida no volume do corpo ([CompanionShape], [keepOut]).
 * 6. Sentada de pernas cruzadas: a canela de cima é um pêndulo que encosta na perna de baixo em vez de entrar nela, e as mãos
 *    continuam no joelho (uma em cima dele, a outra em cima da primeira) por mais que o corpo se mexa.
 *
 * Não depende de Android nem do Filament (matrizes 4x4 coluna-maior), então dá para testar fora do aparelho.
 */
internal class CompanionMotion(val names: Array<String>, private val parent: IntArray, rest: Array<FloatArray>, baseRest: FloatArray, private val shape: CompanionShape? = null, private val figure: CompanionFigure = CompanionFigure.MAIN) {
    val count = names.size
    private val restT = FloatArray(count * 3)
    private val restQ = FloatArray(count * 4)
    private val restS = FloatArray(count * 3)

    /** pose da animação neste quadro (local) */
    private val inQ = FloatArray(count * 4)
    private val inT = FloatArray(count * 3)
    /** pose mostrada (depois da troca por inércia, antes das molas) */
    private val showQ = FloatArray(count * 4)
    private val showT = FloatArray(count * 3)
    private val prevShowQ = FloatArray(count * 4)
    private val prevShowT = FloatArray(count * 3)
    /** saída: rotação local final */
    private val outQ = FloatArray(count * 4)

    // troca por inércia: x(t) = a t^5 + b t^4 + c t^3 + d t^2 + v t + x0, por componente
    private val offX = FloatArray(count * 6)
    private val offV = FloatArray(count * 6)
    private var offTime = 0f
    private var offDur = 0f
    private var pendingFade = -1f
    private var frames = 0

    // molas dos ossos
    private class Spring(val bone: Int, val w: Float, val z: Float, val follow: Float, val max: Float, val leg: Boolean = false)
    private val springs = ArrayList<Spring>()
    private val sprQ = FloatArray(count * 4)
    private val sprW = FloatArray(count * 3)
    private val lastTarget = FloatArray(count * 4)

    // mundo
    private val wp = FloatArray(count * 3)
    private val wq = FloatArray(count * 4)
    private val wp0 = FloatArray(count * 3)
    private val wq0 = FloatArray(count * 4)
    private var scale = 1f

    /** O que a cena informa a cada quadro. */
    class Scene {
        /** velocidade do giro com o dedo (graus/s): a cabeça e o tronco ficam um pouco para trás */
        var yawVel = 0f
        /** quanto a cintura, o pescoço e a cabeça viram a mais, em graus, para o rosto achar a pessoa */
        var look = 0f
        /** quanto o corpo girou neste quadro (graus) e o eixo do giro */
        var yawStep = 0f
        var yawZ = 0f
        var yawX = 0f
        /** 1 = de pé; menor = mais quietinha (sentada) */
        var life = 1f
        var onSofa = false
        /** sentada de pernas cruzadas, com as mãos no joelho */
        var seated = false
        var wind = 1f
        /** 0..1: quanto o indicador esquerdo está indo no lugar que a tela mandou (ver [pointAt]) */
        var point = 0f
        /** a câmera e a direção (tamanho 1) do lugar da tela em que a ponta do dedo tem que ficar, e a folga até encostar (metros) */
        val eye = FloatArray(3); val ray = floatArrayOf(0f, 0f, -1f); var lift = 0f
    }

    // ---------------- cadeias ----------------
    private class Kind(
        val hz: Float, val hzTip: Float, val damping: Float, val hang: Float, val wind: Float,
        val maxAngle: Float, val head: Boolean = false, val legs: Boolean = false, val sofa: Boolean = false, val carry: Float = 0f,
        /** quanto da virada do corpo (girar com o dedo) a peça acompanha junto: 1 = gira colada, 0 = inércia toda */
        val spin: Float = 0f,
        /** quanto o ar levanta a peça quando ela sobe ou cai (pulos), e quanto disso é para fora */
        val loft: Float = 0f, val flare: Float = 0f,
        /** o mesmo que [carry], para cima e para baixo: a saia abre no pulo sem virar */
        val rise: Float = carry,
        /** no chão a peça acompanha o corpo e balança pouco; é no pulo que ela se solta (ver [fly]) */
        val calm: Boolean = false,
        /** mecha da frente: sobe para o lado, nunca passa por cima do rosto */
        val face: Boolean = false,
        /** aba que fica por cima da saia */
        val over: Boolean = false
    )
    private class Chain(val kind: Kind, val nodes: IntArray, val phase: Float) {
        val n = nodes.size - 1
        val x = FloatArray(n * 3); val v = FloatArray(n * 3)
        /** o que aparece na tela: igual a [x], menos no tecido apoiado (poltrona, colo), que só se ajeita devagar */
        val seen = FloatArray(n * 3)
        val len = FloatArray(n)
        /** direção de repouso de cada segmento no mundo e no espaço do osso pai */
        val dirW = FloatArray(n * 3); val dirP = FloatArray(n * 3)
        /** a mesma direção no espaço do osso em que a peça toda está presa */
        val dirB = FloatArray(n * 3)
        /** mecha da frente: para que lado do rosto ela fica (no espaço da cabeça) e a que distância do meio está cada pedaço */
        val asideB = FloatArray(3); val asideAt = FloatArray(n)
        /** saia: onde a ponta de cada pedaço fica em relação a cada coxa: para que lado dela (no espaço dela), a que distância e em que altura */
        val lapL = FloatArray(n * 5); val lapR = FloatArray(n * 5)
        var side = 0.5f
        var skirt = false
        /** saia: qual gomo ela é, na ordem do ângulo (-1 = não é da saia) */
        var lap = -1
        /** saia: 1 = bem atrás dela, 0 = dos lados e na frente */
        var back = 0f
        /** saia: quanto a peça abre no pulo (a da frente não precisa: as coxas já levantam ela) */
        var opens = 0f
        /** saia: 1 = na frente, em cima do colo quando ela se senta; 0 = atrás e dos lados, onde o pano só pende */
        var front = 0f
        /** abas: encostam na mão desse lado; para que lado do quadril elas ficam (em repouso e agora) e a meia largura */
        var hand = false; var right = false; var half = 0.04f
        val outB = FloatArray(3); val outW = FloatArray(3)
        /** onde o repouso estava no passo anterior (o ar freia a mecha em relação a isso) */
        val goalPrev = FloatArray(n * 3)
        /** quanto a mão está empurrando cada segmento para dentro (suavizado) */
        val press = FloatArray(n)
        /** quanto cada colisor pode empurrar sem deformar o repouso */
        val reach = Array(n) { FloatArray(0) }
        var ringNext: Chain? = null
        val ringLen = FloatArray(n)
        /** aba: a comprida que fica embaixo desta curta, e a aba vizinha do mesmo lado */
        var under: Chain? = null; var beside: Chain? = null
        /** aba comprida com uma curta por cima dela */
        var covered = false
        /** aba por cima da saia: a folga de cada pedaço até o pano, e até a aba de baixo, em repouso (negativa = não fica em cima) */
        val above = FloatArray(n); val onTail = FloatArray(n)
        /** aba: para que lado ela é larga (no espaço do quadril) e a distância de repouso de cada ponto testado até cada perna */
        val wideB = FloatArray(3); val clear = FloatArray(n * LIMBS * LIMB_POINTS)
        val parentPrevP = FloatArray(3); val parentPrevQ = FloatArray(4)
    }
    private val chains = ArrayList<Chain>()
    private var simReady = false

    private class Capsule(val a: Int, val b: Int, val r: Float, val head: Boolean, val legs: Boolean, val up: Float = 0f) {
        val pa = FloatArray(3); val pb = FloatArray(3)
    }
    private val capsules = ArrayList<Capsule>()

    private val iHead = index("Head"); private val iHips = index("Hips")
    private val iLegL = index("LeftUpLeg"); private val iLegR = index("RightUpLeg")
    private val iSpine = intArrayOf(index("Spine02"), index("Spine01"), index("Spine"), index("neck"), index("Head"))
    private val spineShare = floatArrayOf(0.16f, 0.16f, 0.16f, 0.22f, 0.30f)
    private var time = 0f
    private var lag = 0f

    fun index(n: String) = names.indexOf(n)

    private fun buildSprings() {
        fun add(n: String, hz: Float, z: Float, follow: Float, maxDeg: Float, leg: Boolean = false) {
            val i = index(n); if (i >= 0) springs += Spring(i, hz * TAU, z, follow, maxDeg * DEG, leg)
        }
        for (n in listOf("Spine02", "Spine01", "Spine")) add(n, 3.6f, 0.62f, 0.72f, 6f)
        add("neck", 3.0f, 0.52f, 0.70f, 8f); add("Head", 2.6f, 0.48f, 0.68f, 12f)
        for (sd in listOf("Left", "Right")) {
            add(sd + "Shoulder", 3.8f, 0.60f, 0.72f, 6f)
            add(sd + "Arm", 3.9f, 0.62f, 0.78f, 11f)
            add(sd + "ForeArm", 3.4f, 0.54f, 0.76f, 14f)
            add(sd + "Hand", 2.8f, 0.46f, 0.70f, 18f)
            for (f in listOf("Fingers", "Index", "Ring", "Pinky", "Thumb")) { add(sd + f + "1", 3.0f, 0.45f, 0.62f, 20f); add(sd + f + "2", 2.5f, 0.42f, 0.58f, 24f) }
        }
        //só valem sentada de pernas cruzadas: em pé, as pernas são exatamente as da animação (o pé não escorrega)
        add("RightLeg", 2.4f, 0.42f, 0.80f, 7f, leg = true); add("RightFoot", 2.0f, 0.34f, 0.66f, 12f, leg = true)
    }

    private fun kindOf(n: String) = when {
        //cabelo solto: raiz mais firme, ponta mais mole e atrasada
        n.startsWith("Hair") -> Kind(2.2f, 1.75f, 0.40f, 0.42f, 0.085f, 0.50f, head = true, carry = 0.56f, loft = 0.20f, flare = 0.33f, calm = true)
        //as duas mechas da frente do rosto: iguais ao cabelo, só que mais curtas, então respondem um pouco mais rápido
        n.startsWith("Lock") -> Kind(2.5f, 2.0f, 0.36f, 0.30f, 0.090f, 0.50f, head = true, carry = 0.56f, loft = 0.18f, flare = 0.28f, calm = true, face = true)
        n.startsWith("Bang") -> Kind(2.6f, 2.6f, 0.32f, 0.12f, 0.050f, 0.20f, carry = 0.50f, loft = 0.05f, flare = 0.06f)
        n.startsWith("Ahoge") -> Kind(3.1f, 3.1f, 0.17f, 0.0f, 0.075f, 0.50f, carry = 0.40f)
        //as abas azuis do cinto, três de cada lado: as curtas por cima e as compridas por baixo
        n.startsWith("Fin") -> Kind(2.3f, 1.9f, 0.36f, 0.25f, 0.050f, 0.55f, legs = true, sofa = true, carry = 0.45f, spin = 0.84f, loft = 0.20f, flare = 0.10f, over = true)
        n.startsWith("Tail") -> Kind(1.6f, 1.35f, 0.33f, 0.70f, 0.085f, 1.05f, legs = true, sofa = true, carry = 0.35f, spin = 0.72f, loft = 0.30f, flare = 0.12f, over = true)
        n.startsWith("Skirt") -> Kind(2.5f, 2.0f, 0.36f, 0.10f, 0.045f, 0.85f, legs = true, sofa = true, carry = 0.45f, spin = 0.93f, loft = 0.04f, flare = 0.09f, rise = 0.76f)
        else -> null
    }

    private fun buildChains() {
        fun cap(a: String, b: String, r: Float, head: Boolean = false, legs: Boolean = false, up: Float = 0f) {
            val ia = index(a); val ib = index(b); if (ia >= 0 && ib >= 0) capsules += Capsule(ia, ib, r, head, legs, up)
        }
        cap("Head", "Head", 0.088f, head = true, up = 0.075f)
        cap("neck", "Head", 0.050f, head = true)
        cap("LeftShoulder", "LeftArm", 0.045f, head = true); cap("RightShoulder", "RightArm", 0.045f, head = true)
        cap("Spine", "Spine01", 0.085f, head = true)
        //os braços levantados empurram o cabelo para o lado: braço, manga fofa e mão
        for (sd in SIDES) { cap(sd + "Arm", sd + "ForeArm", 0.050f, head = true); cap(sd + "ForeArm", sd + "Hand", 0.058f, head = true); cap(sd + "Hand", sd + "Fingers2", 0.036f, head = true) }
        cap("LeftUpLeg", "LeftLeg", 0.066f, legs = true); cap("RightUpLeg", "RightLeg", 0.066f, legs = true)
        updateCapsules()

        val roots = names.indices.filter { names[it].endsWith("_0") }
        for (r in roots) {
            val base = names[r].dropLast(2)
            val kind = kindOf(base) ?: continue
            val list = ArrayList<Int>(); var k = 0
            while (true) { val i = index("${base}_$k"); if (i < 0) break; list += i; k++ }
            val end = index("${base}_e"); if (end < 0) continue
            list += end
            val ch = Chain(kind, list.toIntArray(), (chains.size * 2.399f) % TAU)
            ch.skirt = base.startsWith("Skirt")
            if (ch.skirt && iHips >= 0) {
                val x = wp[r * 3] - wp[iHips * 3]; val z = wp[r * 3 + 2] - wp[iHips * 3 + 2]
                val rear = -z / sqrt(x * x + z * z).coerceAtLeast(1e-4f)
                val u = (rear / 0.75f).coerceIn(0f, 1f); ch.back = u * u * (3 - 2 * u)
                val o = ((rear + 0.8f) / 1.6f).coerceIn(0f, 1f); ch.opens = o * o * (3 - 2 * o)
                ch.front = ease((0.2f - rear) / 0.8f)
            }
            ch.hand = kind.over; ch.right = base.endsWith("R")
            ch.half = if (base.startsWith("Fin")) FIN_HALF else TAIL_HALF
            for (s in 0 until ch.n) {
                val a = ch.nodes[s]; val b = ch.nodes[s + 1]
                for (c in 0..2) tmpA[c] = wp[b * 3 + c] - wp[a * 3 + c]
                val l = max(1e-5f, len(tmpA)); ch.len[s] = l
                for (c in 0..2) ch.dirW[s * 3 + c] = tmpA[c] / l
                //no espaço do osso pai do segmento (o anterior da cadeia, já girado)
                unrotate(wq, parent[a] * 4, ch.dirW, s * 3, ch.dirP, s * 3); unrotate(wq, parent[r] * 4, ch.dirW, s * 3, ch.dirB, s * 3)
                if (iLegL >= 0 && iLegR >= 0) {
                    fun lap(leg: Int, knee: Int, o: FloatArray) {
                        for (c in 0..2) { tmpB[c] = wp[knee * 3 + c] - wp[leg * 3 + c]; tmpA[c] = wp[b * 3 + c] - wp[leg * 3 + c] }
                        val tl = len(tmpB); val u = (tmpA[0] * tmpB[0] + tmpA[1] * tmpB[1] + tmpA[2] * tmpB[2]) / tl
                        for (c in 0..2) tmpA[c] -= tmpB[c] / tl * u
                        val far = max(1e-5f, len(tmpA)); for (c in 0..2) tmpA[c] /= far
                        unrotate(wq, leg * 4, tmpA, 0, o, s * 5); o[s * 5 + 3] = far; o[s * 5 + 4] = u
                    }
                    lap(iLegL, iKneeL, ch.lapL); lap(iLegR, iCalf, ch.lapR)
                }
                if (kind.face) {
                    val hd = parent[r]; val sd = if (wp[r * 3] < wp[hd * 3]) -1f else 1f
                    tmpA[0] = sd; tmpA[1] = 0f; tmpA[2] = 0f; unrotate(wq, hd * 4, tmpA, 0, ch.asideB, 0); ch.asideAt[s] = (wp[b * 3] - wp[hd * 3]) * sd
                }
                ch.reach[s] = FloatArray(capsules.size) { ci -> min(capsules[ci].r, capDist(capsules[ci], wp, b * 3) * 0.97f) }
            }
            if (iHips >= 0) {
                val u = ((wp[r * 3] - wp[iHips * 3] + 0.07f) / 0.14f).coerceIn(0f, 1f); ch.side = u * u * (3 - 2 * u)
            }
            chains += ch
        }
        //saia: cada gomo conhece o vizinho (o tecido anda junto)
        val sk = chains.filter { names[it.nodes[0]].startsWith("Skirt") }
        if (sk.size > 2) for (i in sk.indices) {
            val nx = sk[(i + 1) % sk.size]; sk[i].ringNext = nx
            for (s in 0 until min(sk[i].n, nx.n)) sk[i].ringLen[s] = dist(wp, sk[i].nodes[s + 1] * 3, wp, nx.nodes[s + 1] * 3)
        }
        if (sk.size > 2 && sk.all { it.n == 2 && parent[it.nodes[0]] == iHips } && iLegL >= 0 && iLegR >= 0) buildDrape(sk)
        //de dentro para fora: a saia, as abas compridas e as curtas
        chains.sortBy { if (!it.kind.over) 0 else if (names[it.nodes[0]].startsWith("Tail")) 1 else 2 }
        flaps = chains.filter { it.kind.over }.toTypedArray()
        for (ch in flaps) {
            val base = names[ch.nodes[0]].dropLast(2); val kind = base.dropLast(2); val slot = base[base.length - 2] - '0'; val side = base.last()
            ch.beside = flaps.find { names[it.nodes[0]] == "$kind${slot + 1}${side}_0" }
            if (kind == "Fin") ch.under = flaps.find { names[it.nodes[0]] == "Tail$slot${side}_0" }?.also { it.covered = true }
            //para que lado do quadril ela fica
            var x = 0f; var z = 0f; for (s in 1..ch.n) { x += wp[ch.nodes[s] * 3] - wp[iHips * 3]; z += wp[ch.nodes[s] * 3 + 2] - wp[iHips * 3 + 2] }
            val far = sqrt(x * x + z * z).coerceAtLeast(1e-4f); ch.outB[0] = x / far; ch.outB[2] = z / far
            for (s in 0 until ch.n) {
                for (c in 0..2) tmpC[c] = wp[ch.nodes[s + 1] * 3 + c] - wp[iHips * 3 + c]
                val r = sqrt(tmpC[0] * tmpC[0] + tmpC[2] * tmpC[2])
                ch.above[s] = ringAt(tmpC)?.let { r - it } ?: -1f
                if (s == 0) { ch.wideB[0] = tmpC[2] / r * FLAP_HALF; ch.wideB[1] = 0f; ch.wideB[2] = -tmpC[0] / r * FLAP_HALF }
                for (c in 0..2) { piv[c] = wp[ch.nodes[s] * 3 + c]; goal[c] = ch.dirW[s * 3 + c]; cur[c] = wp[ch.nodes[s + 1] * 3 + c] }
                for (l in 0 until LIMBS) for (n in 0 until LIMB_POINTS) ch.clear[(s * LIMBS + l) * LIMB_POINTS + n] = limbGap(l, n, cur, 0, ch.wideB) * 0.97f
                ch.onTail[s] = ch.under?.let { u -> tailAt(u, tmpC[1]) { n, o -> for (c in 0..2) o[c] = wp[u.nodes[n] * 3 + c] - wp[iHips * 3 + c] } }?.let { r - it } ?: -1f
            }
        }
        wq.copyInto(wq0); wp.copyInto(wp0)
    }

    // ---------------- entrada e saída ----------------
    /** Pose da animação (matriz local) do osso [i]. */
    fun setLocal(i: Int, m: FloatArray) {
        quatFrom(m, inQ, i * 4); for (c in 0..2) inT[i * 3 + c] = m[12 + c]
    }

    /** true se o osso é de uma cadeia (não vem da animação). */
    fun isChain(i: Int): Boolean = names[i].let { n -> n.length > 2 && n[n.length - 2] == '_' && kindOf(n) != null }

    /** A próxima pose é de outra animação: dissolve a diferença em [dur] segundos. */
    fun transition(dur: Float) { pendingFade = dur }

    fun reset() { frames = 0; simReady = false; pendingFade = -1f; offDur = 0f; lag = 0f; seat = 0f; push.fill(0f); hold = 0f; stuck.fill(0f); for (o in outwards) o.fill(0f) }

    /** Matriz local final do osso [i]. */
    fun getLocal(i: Int, out: FloatArray) {
        val q = i * 4
        val x = outQ[q]; val y = outQ[q + 1]; val z = outQ[q + 2]; val w = outQ[q + 3]
        val sx = restS[i * 3]; val sy = restS[i * 3 + 1]; val sz = restS[i * 3 + 2]
        out[0] = (1 - 2 * (y * y + z * z)) * sx; out[1] = 2 * (x * y + z * w) * sx; out[2] = 2 * (x * z - y * w) * sx; out[3] = 0f
        out[4] = 2 * (x * y - z * w) * sy; out[5] = (1 - 2 * (x * x + z * z)) * sy; out[6] = 2 * (y * z + x * w) * sy; out[7] = 0f
        out[8] = 2 * (x * z + y * w) * sz; out[9] = 2 * (y * z - x * w) * sz; out[10] = (1 - 2 * (x * x + y * y)) * sz; out[11] = 0f
        out[12] = showT[i * 3]; out[13] = showT[i * 3 + 1]; out[14] = showT[i * 3 + 2]; out[15] = 1f
    }

    // ---------------- quadro ----------------
    private val rv = FloatArray(3); private val rq = FloatArray(4); private val rq2 = FloatArray(4)
    private val tmpA = FloatArray(3); private val tmpB = FloatArray(3); private val tmpC = FloatArray(3)

    fun update(dtIn: Float, base: FloatArray, sc: Scene) {
        val dt = dtIn.coerceIn(1f / 500f, 0.05f)
        time += dt
        inertia(dt)
        showQ.copyInto(outQ)
        seat = if (frames == 0) (if (sc.seated) 1f else 0f) else seat + ((if (sc.seated) 1f else 0f) - seat) * (1f - exp(-dt * 13f))
        if (seat < 0.002f) seat = 0f
        alive(sc)
        //giro com o dedo: cintura, pescoço e cabeça chegam um pouco depois do quadril
        lag += ((-sc.yawVel * 0.055f).coerceIn(-24f, 24f) - lag) * (1f - exp(-dt * 9f))
        val turn = lag + sc.look
        if (abs(turn) > 0.01f) for (k in iSpine.indices) worldYaw(iSpine[k], turn * spineShare[k] * DEG, base)
        spring(dt)
        forward(base)
        if (seat > 0f) { crossedLeg(); restHands(base); forward(base) }
        if (shape != null && holdOn(dt, sc, base)) forward(base)
        if (seat < 1f && handsApart(dt)) forward(base)
        if (shape != null && seat < 1f && keepOut(dt, sc)) forward(base)
        armBones[0][0].let { i -> if (i >= 0) for (c in 0..2) shoulderAt[c] = wp[i * 3 + c] }
        if (sc.point > 0f) pointAt(dt, sc, base) else { lean.fill(0f); leanVel.fill(0f); leanTo.fill(0f) }
        airflow(dt, sc.onSofa)
        simulate(dt, sc)
        frames++
    }

    private fun inertia(dt: Float) {
        if (frames == 0) {
            inQ.copyInto(showQ); inT.copyInto(showT); inQ.copyInto(prevShowQ); inT.copyInto(prevShowT)
            pendingFade = -1f; offDur = 0f; return
        }
        if (pendingFade > 0f) {
            //show = pose na tela no quadro passado; prevShow = um quadro antes
            offDur = pendingFade; offTime = 0f; pendingFade = -1f
            for (i in 0 until count) {
                diff(showQ, i * 4, inQ, i * 4, rv)
                diff(prevShowQ, i * 4, inQ, i * 4, tmpB)
                for (c in 0..2) {
                    offX[i * 6 + c] = rv[c]; offV[i * 6 + c] = ((rv[c] - tmpB[c]) / dt).coerceIn(-9f, 9f)
                    val d1 = showT[i * 3 + c] - inT[i * 3 + c]
                    offX[i * 6 + 3 + c] = d1; offV[i * 6 + 3 + c] = (showT[i * 3 + c] - prevShowT[i * 3 + c]) / dt
                }
            }
        }
        showQ.copyInto(prevShowQ); showT.copyInto(prevShowT)
        offTime += dt
        val live = offTime < offDur
        for (i in 0 until count) {
            if (!live) {
                for (c in 0..3) showQ[i * 4 + c] = inQ[i * 4 + c]
                for (c in 0..2) showT[i * 3 + c] = inT[i * 3 + c]
                continue
            }
            for (c in 0..2) rv[c] = decay(offX[i * 6 + c], offV[i * 6 + c])
            fromRotVec(rv, rq); mul(rq, 0, inQ, i * 4, showQ, i * 4)
            for (c in 0..2) showT[i * 3 + c] = inT[i * 3 + c] + decay(offX[i * 6 + 3 + c], offV[i * 6 + 3 + c])
        }
    }

    /** x0 com velocidade v0 até zero em offDur, chegando com velocidade e aceleração zero. */
    private fun decay(x0In: Float, v0In: Float): Float {
        var x0 = x0In; var v0 = v0In
        if (x0 == 0f && v0 == 0f) return 0f
        val s = if (x0 < 0f) -1f else 1f
        x0 *= s; v0 *= s
        var t1 = offDur
        if (v0 < 0f && x0 > 1e-6f) t1 = min(t1, -5f * x0 / v0).coerceAtLeast(offDur * 0.35f)
        val t = offTime; if (t >= t1) return 0f
        val u = t / t1
        //Hermite quíntico: posição, velocidade e aceleração (0) nas duas pontas
        val u3 = u * u * u; val u4 = u3 * u; val u5 = u4 * u
        val h0 = 1 - 10 * u3 + 15 * u4 - 6 * u5
        val h1 = u - 6 * u3 + 8 * u4 - 3 * u5
        return s * (x0 * h0 + v0 * t1 * h1)
    }

    /** microbalanços (somas de senos que não fecham ciclo juntas) */
    private fun alive(sc: Scene) {
        val a = sc.life; if (a <= 0f) return
        val t = time
        fun n(p: Float, f: Float) = 0.6f * sin(t * f + p) + 0.3f * sin(t * f * 1.73f + p * 2.1f) + 0.1f * sin(t * f * 3.31f + p * 3.7f)
        fun add(i: Int, x: Float, y: Float, z: Float) {
            if (i < 0) return
            tmpA[0] = x * a * DEG; tmpA[1] = y * a * DEG; tmpA[2] = z * a * DEG
            fromRotVec(tmpA, rq); mul(outQ, i * 4, rq, 0, rq2, 0); rq2.copyInto(outQ, i * 4)
        }
        add(iSpine[1], 0.5f * n(0.3f, 0.9f), 0.9f * n(1.9f, 0.62f), 0.6f * n(4.1f, 0.71f))
        add(iSpine[3], 0.7f * n(2.2f, 1.02f), 1.0f * n(0.7f, 0.77f), 0.9f * n(5.3f, 0.66f))
        add(iSpine[4], 1.0f * n(3.4f, 1.18f), 1.4f * n(2.7f, 0.83f), 1.5f * n(1.1f, 0.58f))
        for ((k, sd) in SIDES.withIndex()) {
            val p = k * 2.6f
            add(armIdx[k * 5], 0.8f * n(p + .4f, 0.92f), 0f, 0.8f * n(p + 1.6f, 0.74f))
            add(armIdx[k * 5 + 1], 1.1f * n(p + 2.4f, 0.98f), 0.8f * n(p + .9f, 0.8f), 0f)
            add(armIdx[k * 5 + 2], 1.8f * n(p + 3.1f, 1.1f), 0f, 1.8f * n(p + .2f, 0.9f))
            add(armIdx[k * 5 + 3], fingerAxis * 3.0f * n(p + 1.2f, 1.25f), 0f, 0f)
            add(armIdx[k * 5 + 4], fingerAxis * 2.5f * n(p + 2.9f, 1.07f), 0f, 0f)
            add(looseIdx[k * 2], fingerAxis * 3.2f * n(p + .5f, 1.18f), 0f, 0f)
            add(looseIdx[k * 2 + 1], fingerAxis * 3.6f * n(p + 4.4f, 1.12f), 0f, 0f)
        }
    }
    private val armIdx = IntArray(10).also { a ->
        for ((k, sd) in SIDES.withIndex()) for ((j, n) in listOf("Arm", "ForeArm", "Hand", "Fingers1", "Index1").withIndex()) a[k * 5 + j] = index(sd + n)
    }
    private val looseIdx = IntArray(4) { index(SIDES[it / 2] + if (it % 2 == 0) "Ring1" else "Pinky1") }
    private val fingerAxis = 1f

    /** gira o osso em volta do eixo vertical do mundo (antes das molas) */
    private fun worldYaw(i: Int, ang: Float, base: FloatArray) {
        if (i < 0) return
        val p = parent[i]
        //rotação do pai no quadro anterior já basta (o ângulo é pequeno)
        if (p >= 0) { tmpB[0] = 0f; tmpB[1] = 1f; tmpB[2] = 0f; unrotate(wq, p * 4, tmpB, 0, tmpA, 0) } else { tmpA[0] = 0f; tmpA[1] = 1f; tmpA[2] = 0f }
        for (c in 0..2) tmpA[c] *= ang
        fromRotVec(tmpA, rq); mul(rq, 0, outQ, i * 4, rq2, 0); rq2.copyInto(outQ, i * 4)
    }

    private fun spring(dt: Float) {
        for (s in springs) {
            val q = s.bone * 4; val w = s.bone * 3
            if (frames == 0 || s.leg && seat == 0f) {
                for (c in 0..3) { sprQ[q + c] = outQ[q + c]; lastTarget[q + c] = outQ[q + c] }
                for (c in 0..2) sprW[w + c] = 0f
                continue
            }
            diff(outQ, q, lastTarget, q, tmpC)             //quanto o alvo andou
            val n = max(1, ceil(dt * 160f).toInt()); val h = dt / n
            for (k in 1..n) {
                //alvo no meio do quadro
                val f = k.toFloat() / n
                for (c in 0..2) tmpA[c] = tmpC[c] * f
                fromRotVec(tmpA, rq); mul(rq, 0, lastTarget, q, rq2, 0)
                diff(rq2, 0, sprQ, q, rv)
                for (c in 0..2) {
                    sprW[w + c] += (s.w * s.w * rv[c] + 2 * s.z * s.w * (s.follow * tmpC[c] / dt - sprW[w + c])) * h
                    tmpB[c] = sprW[w + c] * h
                }
                fromRotVec(tmpB, rq); mul(rq, 0, sprQ, q, rq2, 0); norm(rq2, 0); rq2.copyInto(sprQ, q)
            }
            for (c in 0..3) lastTarget[q + c] = outQ[q + c]
            //limite: a mola nunca descola demais da animação
            diff(sprQ, q, outQ, q, rv); val a = len(rv)
            if (a > s.max) {
                val k = s.max / a; for (c in 0..2) { rv[c] *= k; sprW[w + c] *= 0.9f }
                fromRotVec(rv, rq); mul(rq, 0, outQ, q, rq2, 0); rq2.copyInto(sprQ, q)
            }
            if (s.leg && seat < 1f) { nlerp(outQ, q, sprQ, q, seat, rq2); rq2.copyInto(outQ, q) } else for (c in 0..3) outQ[q + c] = sprQ[q + c]
        }
    }

    // ---------------- sentada de pernas cruzadas ----------------
    /** 0..1: quanto vale a física das pernas cruzadas e das mãos no joelho */
    private var seat = 0f
    private val iThigh = index("RightUpLeg"); private val iCalf = index("RightLeg"); private val iFoot = index("RightFoot")
    private val iKneeL = index("LeftLeg"); private val iAnkleL = index("LeftFoot")
    private val calfQ = FloatArray(4); private val ankle = FloatArray(3); private val hinge = FloatArray(3); private val hingeP = FloatArray(3)
    private val onA = FloatArray(3); private val onB = FloatArray(3)

    /**
     * A canela de cima balança solta no joelho (nunca duas balançadas iguais) e bate na perna de baixo sem entrar nela: se a mola ou o
     * balanço levariam a canela para dentro, ela gira de volta em volta do joelho até só encostar, e perde a velocidade que ia para lá.
     */
    private fun crossedLeg() {
        if (iThigh < 0 || iCalf < 0 || iFoot < 0 || iLegL < 0 || iKneeL < 0 || iAnkleL < 0) return
        val k = iCalf * 3
        //onde a animação põe o tornozelo: é a folga que a malha tem de verdade
        mul(wq, iThigh * 4, showQ, iCalf * 4, calfQ, 0); ankleOf(calfQ, k)
        val free0 = gap(k, iLegL * 3, iKneeL * 3); val free1 = gap(k, iKneeL * 3, iAnkleL * 3)
        for (c in 0..3) calfQ[c] = wq[iCalf * 4 + c]
        ankleOf(calfQ, k)
        //dobradiça do joelho: positivo fecha (leva o pé para trás)
        for (c in 0..2) { tmpA[c] = wp[k + c] - wp[iThigh * 3 + c]; tmpB[c] = ankle[c] - wp[k + c] }
        cross(tmpA, tmpB, hinge)
        turnCalf(hinge, 1.5f * seat * DEG * (0.6f * sin(time * 0.83f + 1.1f) + 0.4f * sin(time * 1.47f + 4.2f)), k)
        //a mesma dobradiça no espaço da coxa, que é onde a mola da canela guarda a velocidade
        unrotate(wq, iThigh * 4, hinge, 0, hingeP, 0)
        var hit = 0f; var total = 0f
        for (round in 0 until 4) {
            var open = 0f
            for (part in 0..1) {
                val d = if (part == 0) gap(k, iLegL * 3, iKneeL * 3) else gap(k, iKneeL * 3, iAnkleL * 3)
                val need = min(if (part == 0) free0 else free1, if (part == 0) TOUCH_THIGH else TOUCH_CALF) - d
                if (need < 1e-5f || d < 1e-5f) continue
                if (round == 0) hit = max(hit, need)
                //quanto a folga aumenta abrindo o joelho
                for (c in 0..2) { tmpA[c] = onA[c] - wp[k + c]; tmpB[c] = (onA[c] - onB[c]) / d }
                val arm = cross(tmpA, tmpB, tmpC)
                val lever = -arm * (tmpC[0] * hinge[0] + tmpC[1] * hinge[1] + tmpC[2] * hinge[2])
                open = max(open, need / max(lever, 0.05f))
            }
            if (open <= 0f) break
            turnCalf(hinge, -min(open, 6f * DEG), k)
            total += min(open, 6f * DEG)
        }
        if (hit > 0f) {
            //contato macio: encostar de leve quase não empurra; batendo de verdade, segura tudo e sai a velocidade que ia para dentro
            val firm = hit / (hit + SQUEEZE)
            turnCalf(hinge, total * (1f - firm), k)
            val into = sprW[k] * hingeP[0] + sprW[k + 1] * hingeP[1] + sprW[k + 2] * hingeP[2]
            if (into > 0f) for (c in 0..2) sprW[k + c] -= hingeP[c] * into * firm * firm
        }
        conj(wq, iThigh * 4, rq); mul(rq, 0, calfQ, 0, outQ, iCalf * 4); norm(outQ, iCalf * 4)
    }

    private fun ankleOf(q: FloatArray, knee: Int) {
        for (c in 0..2) tmpA[c] = showT[iFoot * 3 + c] * scale
        rotate(q, 0, tmpA, 0, tmpB, 0); for (c in 0..2) ankle[c] = wp[knee + c] + tmpB[c]
    }

    /** gira a canela em volta do joelho */
    private fun turnCalf(axis: FloatArray, angle: Float, knee: Int) {
        for (c in 0..2) tmpA[c] = axis[c] * angle
        fromRotVec(tmpA, rq); mul(rq, 0, calfQ, 0, rq2, 0); norm(rq2, 0); rq2.copyInto(calfQ); ankleOf(calfQ, knee)
    }

    /** distância entre a canela de cima (joelho [k] até o tornozelo) e o osso [a]-[b] da perna de baixo; onA e onB = os pontos mais perto */
    private fun gap(k: Int, a: Int, b: Int): Float {
        var aa = 0f; var ee = 0f; var f = 0f; var cc = 0f; var bb = 0f
        for (c in 0..2) {
            val d1 = ankle[c] - wp[k + c]; val d2 = wp[b + c] - wp[a + c]; val r = wp[k + c] - wp[a + c]
            aa += d1 * d1; ee += d2 * d2; f += d2 * r; cc += d1 * r; bb += d1 * d2
        }
        val den = aa * ee - bb * bb
        var u = if (den > 1e-10f) ((bb * f - cc * ee) / den).coerceIn(0f, 1f) else 0f
        var v = (bb * u + f) / max(ee, 1e-9f)
        if (v < 0f) { v = 0f; u = (-cc / max(aa, 1e-9f)).coerceIn(0f, 1f) } else if (v > 1f) { v = 1f; u = ((bb - cc) / max(aa, 1e-9f)).coerceIn(0f, 1f) }
        for (c in 0..2) { onA[c] = wp[k + c] + (ankle[c] - wp[k + c]) * u; onB[c] = wp[a + c] + (wp[b + c] - wp[a + c]) * v }
        return dist(onA, 0, onB, 0)
    }

    private val armBones = Array(2) { k -> intArrayOf(index(SIDES[k] + "Arm"), index(SIDES[k] + "ForeArm"), index(SIDES[k] + "Hand")) }
    /** caminho do quadril até a mão, para saber onde a animação põe ela */
    private val handPath = Array(2) { k ->
        val l = ArrayList<Int>(); var i = index(SIDES[k] + "Hand"); while (i >= 0) { l.add(0, i); i = parent[i] }; l.toIntArray()
    }
    private val fingers = names.indices.filter { i -> listOf("Fingers", "Index", "Ring", "Pinky", "Thumb").any { f -> names[i] == "Left${f}1" || names[i] == "Left${f}2" || names[i] == "Right${f}1" || names[i] == "Right${f}2" } }.toIntArray()
    private val handP = FloatArray(3); private val handQ = FloatArray(4); private val elbow = FloatArray(3); private val armQ = FloatArray(4); private val foreQ = FloatArray(4)

    /**
     * As molas da coluna e dos braços deixavam as mãos escorregando em cima do joelho. Aqui o braço se dobra (ombro e cotovelo) até a
     * mão ficar onde a animação põe: a direita no joelho e a esquerda em cima dela.
     */
    private fun restHands(base: FloatArray) {
        for (k in 0..1) {
            val (iS, iE, iH) = armBones[k]; if (iS < 0 || iE < 0 || iH < 0) continue
            //a mão na pose da animação, sem as molas
            quatFrom(base, handQ, 0); for (c in 0..2) handP[c] = base[12 + c]
            for (i in handPath[k]) {
                for (c in 0..2) tmpA[c] = showT[i * 3 + c] * scale
                rotate(handQ, 0, tmpA, 0, tmpB, 0); for (c in 0..2) handP[c] += tmpB[c]
                mul(handQ, 0, showQ, i * 4, rq2, 0); rq2.copyInto(handQ)
            }
            for (c in 0..2) handP[c] = wp[iH * 3 + c] + (handP[c] - wp[iH * 3 + c]) * seat
            nlerp(wq, iH * 4, handQ, 0, seat, rq2); rq2.copyInto(handQ)
            reach(k)
        }
        //os dedos também: apoiados, quase não se mexem sozinhos
        for (i in fingers) { nlerp(outQ, i * 4, showQ, i * 4, seat * 0.88f, rq2); rq2.copyInto(outQ, i * 4) }
    }

    /** dobra o ombro e o cotovelo do braço [k] até a mão chegar em handP, na rotação handQ; [aside] = quanto o cotovelo vai para [POLE] em vez de ficar do lado em que a animação põe ele */
    private fun reach(k: Int, aside: Float = 0f) {
        val (iS, iE, iH) = armBones[k]
        //braço de dois ossos: comprimento de cada um, distância até a mão e para que lado o cotovelo já aponta
        val a = dist(wp, iS * 3, wp, iE * 3); val b = dist(wp, iE * 3, wp, iH * 3)
        for (c in 0..2) { tmpA[c] = handP[c] - wp[iS * 3 + c]; tmpB[c] = wp[iE * 3 + c] - wp[iS * 3 + c] }
        val far = len(tmpA).coerceAtLeast(1e-5f); val d = far.coerceIn(abs(a - b) + 0.002f, a + b - 0.0005f)
        for (c in 0..2) tmpA[c] /= far
        for (c in 0..2) tmpC[c] = tmpB[c] * (1f - aside) + POLE[c] * a * aside
        val along = tmpA[0] * tmpC[0] + tmpA[1] * tmpC[1] + tmpA[2] * tmpC[2]
        for (c in 0..2) tmpC[c] -= tmpA[c] * along
        val out = len(tmpC); if (out < 1e-4f) return
        val ca = ((a * a + d * d - b * b) / (2f * a * d)).coerceIn(-1f, 1f); val sa = sqrt(max(0f, 1f - ca * ca))
        for (c in 0..2) { elbow[c] = wp[iS * 3 + c] + tmpA[c] * a * ca + tmpC[c] / out * a * sa; handP[c] = wp[iS * 3 + c] + tmpA[c] * d }
        //braço, antebraço e mão no mundo e de volta para o espaço de cada pai
        for (c in 0..2) { tmpB[c] /= a; tmpC[c] = (elbow[c] - wp[iS * 3 + c]) / a }
        between(tmpB, tmpC, rq); mul(rq, 0, wq, iS * 4, armQ, 0); norm(armQ, 0)
        for (c in 0..2) { tmpB[c] = (wp[iH * 3 + c] - wp[iE * 3 + c]) / b; tmpC[c] = (handP[c] - elbow[c]) / b }
        between(tmpB, tmpC, rq); mul(rq, 0, wq, iE * 4, foreQ, 0); norm(foreQ, 0)
        conj(wq, parent[iS] * 4, rq); mul(rq, 0, armQ, 0, outQ, iS * 4)
        conj(armQ, 0, rq); mul(rq, 0, foreQ, 0, outQ, iE * 4)
        conj(foreQ, 0, rq); mul(rq, 0, handQ, 0, outQ, iH * 4)
    }

    // ---------------- o dedo dela em cima do menu ----------------
    private val iIndex1 = index("LeftIndex1"); private val iIndex2 = index("LeftIndex2"); private val iClavicle = index("LeftShoulder")
    private val trunk = intArrayOf(index("Spine02"), index("Spine01"), index("Spine"))
    private val iNeck = intArrayOf(index("neck"), index("Head"))
    /** os outros dedos fechados, e quanto cada um dobra */
    private val curled = listOf("Fingers" to 1.12f, "Ring" to 1.22f, "Pinky" to 1.28f).flatMap { (f, k) -> listOf(index("Left${f}1") to k, index("Left${f}2") to k * 1.14f) }
    private val iThumb = intArrayOf(index("LeftThumb1"), index("LeftThumb2"))
    /** da mão até a ponta do indicador, com ele quase esticado (no espaço da mão) */
    private val toTip = FloatArray(3).also { o ->
        if (iIndex1 >= 0 && iIndex2 >= 0) {
            val q1 = FloatArray(4); val q2 = FloatArray(4); val q = FloatArray(4); val a = FloatArray(3)
            bendQ(INDEX_1, q1); bendQ(INDEX_2, q2); mul(q1, 0, q2, 0, q, 0)
            for (c in 0..2) o[c] = rest[iIndex1][12 + c] * colLen(baseRest, 0)
            for (c in 0..2) a[c] = rest[iIndex2][12 + c] * colLen(baseRest, 0)
            rotate(q1, 0, a, 0, a, 0); for (c in 0..2) o[c] += a[c]
            rotate(q, 0, TIP_L, 0, a, 0); for (c in 0..2) o[c] += a[c]
        }
    }
    private val spot = FloatArray(3); private val fwd = FloatArray(3); private val palm = FloatArray(3); private val side = FloatArray(3); private val wrist = FloatArray(3)
    /** quanto o tronco se inclina para o braço alcançar: de lado e o ombro para cima (radianos), com mola */
    private val lean = FloatArray(2); private val leanVel = FloatArray(2); private val leanTo = FloatArray(2)
    /** onde a ponta do dedo ficou de verdade, e onde está o ombro antes de o corpo ajudar (mundo) */
    val tipAt = FloatArray(3)
    val shoulderAt = FloatArray(3)

    /**
     * Põe a ponta do indicador esquerdo exatamente em cima de um ponto da tela. A tela só diz para onde olhar; a profundidade é a que deixa
     * o braço mais à vontade. O ombro, o cotovelo e a mão se dobram até lá, os outros dedos se fecham, e longe demais o tronco ajuda.
     */
    private fun pointAt(dt: Float, sc: Scene, base: FloatArray) {
        val (iS, iE, iH) = armBones[0]
        if (iS < 0 || iE < 0 || iH < 0 || iIndex1 < 0 || iIndex2 < 0) return
        val g = sc.point.coerceIn(0f, 1f)
        //o tronco primeiro: o alvo de quem ainda não alcança
        for (n in 0..1) { val h = dt * 7.5f; val e = exp(-h); val d = lean[n] - leanTo[n]; val q = (leanVel[n] + 7.5f * d) * dt; leanVel[n] = (leanVel[n] - 7.5f * q) * e; lean[n] = leanTo[n] + (d + q) * e }
        if (abs(lean[0]) + abs(lean[1]) > 1e-4f) {
            for (i in trunk) worldRoll(i, -lean[0] * g / trunk.size)
            for (i in iNeck) worldRoll(i, lean[0] * g * 0.42f)
            worldRoll(iClavicle, lean[1] * g)
            forward(base)
        }
        //a profundidade: perto, a mão vem para a frente e o cotovelo dobra; quanto mais longe na tela, mais ela fica do lado do ombro
        val iZ = iS * 3 + 2; aim(sc, wp[iZ] + BACK)
        val away = sqrt(sq(spot[0] - shoulderAt[0]) + sq(spot[1] - shoulderAt[1])); aim(sc, wp[iZ] + FRONT + (BACK - FRONT) * ease(away / FAR))
        wristFor(iS, sc.lift)
        //o que falta para o ombro parado alcançar é o quanto o tronco se inclina
        val room = (dist(wp, iS * 3, wp, iE * 3) + dist(wp, iE * 3, wp, iH * 3)) * REACHED
        leanTo[0] = (max(0f, dist(wrist, 0, shoulderAt, 0) - room) * 2.4f).coerceAtMost(0.24f)
        leanTo[1] = (0.9f * (spot[1] - shoulderAt[1]) + 0.05f).coerceIn(-0.12f, 0.32f)
        //a mão no mundo: o dedo na direção de [fwd], a palma para [palm]
        handTurn(handQ)
        //quase esticado o braço cede aos poucos: o cotovelo não estala no fim do alcance
        val arm = room / REACHED; val far = dist(wrist, 0, wp, iS * 3); val soft = arm * SOFT_FROM; val slack = arm - soft
        if (far > soft) { val k = (soft + slack * (1f - exp(-(far - soft) / slack))) / far; for (c in 0..2) wrist[c] = wp[iS * 3 + c] + (wrist[c] - wp[iS * 3 + c]) * k }
        for (c in 0..2) handP[c] = wp[iH * 3 + c] + (wrist[c] - wp[iH * 3 + c]) * g
        nlerp(wq, iH * 4, handQ, 0, g, rq2); rq2.copyInto(handQ)
        reach(0, g)
        bend(iIndex1, INDEX_1, g); bend(iIndex2, INDEX_2, g)
        for ((i, k) in curled) bend(i, k, g)
        for (n in 0..1) if (iThumb[n] >= 0) { for (c in 0..2) tmpA[c] = THUMB[c] * (1f + 0.14f * n); fromRotVec(tmpA, foreQ); nlerp(outQ, iThumb[n] * 4, foreQ, 0, g, rq2); rq2.copyInto(outQ, iThumb[n] * 4) }
        forward(base)
        for (c in 0..2) tmpA[c] = TIP_L[c]
        rotate(wq, iIndex2 * 4, tmpA, 0, tmpB, 0); for (c in 0..2) tipAt[c] = wp[iIndex2 * 3 + c] + tmpB[c]
    }

    /** o ponto do raio na profundidade [z] */
    private fun aim(sc: Scene, z: Float) { val u = (z - sc.eye[2]) / sc.ray[2]; for (c in 0..2) spot[c] = sc.eye[c] + sc.ray[c] * u }

    /** onde o punho fica para a ponta do dedo cair em [spot] (com a folga [lift]), e para onde a mão aponta */
    private fun wristFor(iS: Int, lift: Float) {
        for (c in 0..2) fwd[c] = spot[c] - wp[iS * 3 + c]
        unit(fwd)
        //aponta para o lado e um pouco para dentro do menu, que flutua logo atrás da mão
        fwd[0] = fwd[0] * 0.72f + 0.34f; fwd[1] = fwd[1] * 0.80f; fwd[2] = fwd[2] * 0.30f - 0.42f; unit(fwd)
        //palma para baixo, quase de frente para o menu
        palm[0] = 0.10f; palm[1] = -0.88f; palm[2] = -0.30f
        val d = palm[0] * fwd[0] + palm[1] * fwd[1] + palm[2] * fwd[2]; for (c in 0..2) palm[c] -= fwd[c] * d; unit(palm)
        handTurn(armQ); rotate(armQ, 0, toTip, 0, tmpA, 0)
        for (c in 0..2) wrist[c] = spot[c] - tmpA[c] - fwd[c] * lift
    }
    private fun unit(v: FloatArray) { val l = len(v).coerceAtLeast(1e-6f); for (c in 0..2) v[c] /= l }

    /** a mão com os dedos para [fwd] e a palma para [palm] (a palma dela fica na diagonal do osso) */
    private fun handTurn(o: FloatArray) {
        cross(palm, fwd, side)
        for (c in 0..2) { turnM[c] = palm[c] * CURL_Z - side[c] * CURL_X; turnM[4 + c] = fwd[c]; turnM[8 + c] = palm[c] * CURL_X + side[c] * CURL_Z }
        quatFrom(turnM, o, 0)
    }
    private val turnM = FloatArray(16).also { it[15] = 1f }
    /** dobra um dedo para dentro da palma */
    private fun bend(i: Int, angle: Float, g: Float) { if (i < 0) return; bendQ(angle, foreQ); nlerp(outQ, i * 4, foreQ, 0, g, rq2); rq2.copyInto(outQ, i * 4) }
    /** gira o osso em volta do eixo que sai da tela */
    private fun worldRoll(i: Int, ang: Float) {
        if (i < 0) return
        val p = parent[i]; tmpB[0] = 0f; tmpB[1] = 0f; tmpB[2] = 1f
        if (p >= 0) unrotate(wq, p * 4, tmpB, 0, tmpA, 0) else tmpB.copyInto(tmpA)
        for (c in 0..2) tmpA[c] *= ang
        fromRotVec(tmpA, rq); mul(rq, 0, outQ, i * 4, rq2, 0); rq2.copyInto(outQ, i * 4)
    }

    // ---------------- as mãos encostadas no corpo ----------------
    private val body = IntArray(CompanionShape.SPINE.size) { index(CompanionShape.SPINE[it]) }
    private val handAll = Array(2) { k -> IntArray(CompanionShape.HAND_BONES.size) { index(SIDES[k] + CompanionShape.HAND_BONES[it]) } }
    /** a pose da animação (sem molas nem balanço) no mundo */
    private val drawnP = FloatArray(count * 3); private val drawnQ = FloatArray(count * 4)
    /** quanto cada mão está presa ao lugar do corpo em que a animação encosta ela */
    private val stuck = FloatArray(2)
    private val share = FloatArray(CompanionShape.SPINE.size); private val atRest = FloatArray(3); private val exit = FloatArray(3); private val bendQ0 = FloatArray(4); private val bendQ1 = FloatArray(4)
    private val near = FloatArray(3); private val onTorso = FloatArray(3); private val onTorsoQ = FloatArray(4)
    private val able = shape != null && body.all { it >= 0 } && iHead >= 0 && handAll.all { h -> h.all { it >= 0 } }

    /** pano e cabelo: não vêm da animação */
    private val floating = BooleanArray(count) { isChain(it) || names[it].endsWith("_e") }
    private fun forwardDrawn(base: FloatArray) {
        quatFrom(base, rq2, 0)
        for (i in 0 until count) {
            if (floating[i]) continue
            val p = parent[i]; for (c in 0..2) tmpA[c] = showT[i * 3 + c] * scale
            if (p < 0) { rotate(rq2, 0, tmpA, 0, tmpB, 0); for (c in 0..2) drawnP[i * 3 + c] = base[12 + c] + tmpB[c]; mul(rq2, 0, showQ, i * 4, drawnQ, i * 4) }
            else { rotate(drawnQ, p * 4, tmpA, 0, tmpB, 0); for (c in 0..2) drawnP[i * 3 + c] = drawnP[p * 3 + c] + tmpB[c]; mul(drawnQ, p * 4, showQ, i * 4, drawnQ, i * 4) }
        }
    }

    /** o ponto [p] do mundo, com o corpo na pose ([P], [Q]), no corpo em repouso: a coluna se desdobra pela altura. Os pesos dele ficam em [share] */
    private fun unbend(p: FloatArray, o: Int, P: FloatArray, Q: FloatArray, to: FloatArray) {
        for (round in 0..3) {
            if (round == 0) share.fill(0f).also { share[1] = 1f } else shape!!.spine(to[1], share)
            var x = 0f; var y = 0f; var z = 0f
            for ((n, i) in body.withIndex()) {
                val w = share[n]; if (w <= 0f) continue
                for (c in 0..2) tmpA[c] = p[o + c] - P[i * 3 + c]
                unrotate(Q, i * 4, tmpA, 0, tmpB, 0); rotate(wq0, i * 4, tmpB, 0, tmpA, 0)
                x += w * (tmpA[0] + wp0[i * 3]); y += w * (tmpA[1] + wp0[i * 3 + 1]); z += w * (tmpA[2] + wp0[i * 3 + 2])
            }
            to[0] = x; to[1] = y; to[2] = z
        }
    }
    /** o giro do corpo desde o repouso, na altura de [share] */
    private fun bentBy(Q: FloatArray, to: FloatArray) {
        to.fill(0f); var first = true
        for ((n, i) in body.withIndex()) {
            val w = share[n]; if (w <= 0f) continue
            conj(wq0, i * 4, rq); mul(Q, i * 4, rq, 0, rq2, 0)
            val d = if (first) 1f else to[0] * rq2[0] + to[1] * rq2[1] + to[2] * rq2[2] + to[3] * rq2[3]; first = false
            for (c in 0..3) to[c] += rq2[c] * (if (d < 0f) -w else w)
        }
        norm(to, 0)
    }

    /** a distância do ponto [p] do mundo até o corpo na pose ([P], [Q]); em [exit], a direção para fora; [legs] = conta também as pernas */
    private var onHead = false
    private fun bodyGap(p: FloatArray, o: Int, P: FloatArray, Q: FloatArray, legs: Boolean): Float {
        val s = shape!!
        unbend(p, o, P, Q, atRest); var d = s.torso(atRest, tmpC); onHead = false
        if (d < 0.08f) { bentBy(Q, bendQ0); rotate(bendQ0, 0, tmpC, 0, exit, 0) }
        for (c in 0..2) tmpA[c] = p[o + c] - P[iHead * 3 + c]
        unrotate(Q, iHead * 4, tmpA, 0, tmpB, 0); rotate(wq0, iHead * 4, tmpB, 0, tmpA, 0); for (c in 0..2) tmpA[c] += wp0[iHead * 3 + c]
        val h = s.head(tmpA, tmpC)
        if (h < d) { d = h; onHead = true; unrotate(wq0, iHead * 4, tmpC, 0, tmpB, 0); rotate(Q, iHead * 4, tmpB, 0, exit, 0) }
        if (legs) for ((l, limb) in limbs.withIndex()) {
            val a = limb[0]; val b = limb[1]; if (a < 0 || b < 0) continue
            var dot = 0f; var ll = 0f
            for (c in 0..2) { tmpA[c] = p[o + c] - P[a + c]; val v = P[b + c] - P[a + c]; dot += tmpA[c] * v; ll += v * v }
            val u = (dot / max(1e-8f, ll)).coerceIn(0f, 1f); for (c in 0..2) tmpA[c] -= (P[b + c] - P[a + c]) * u
            val r = if (l < 2) 0.072f + (THIGH_KNEE - 0.072f) * u else CALF_TOP + (CALF_LOW - CALF_TOP) * u
            val n = len(tmpA); if (n - r < d && n > 1e-4f) { d = n - r; onHead = false; for (c in 0..2) exit[c] = tmpA[c] / n }
        }
        return d
    }

    /** o ponto [n] da mão [k], com os ossos na pose ([P], [Q]) */
    private fun handPoint(k: Int, n: Int, P: FloatArray, Q: FloatArray, o: FloatArray) {
        val h = shape!!.hands[k]; val b = handAll[k][h.bone[n]]
        rotate(Q, b * 4, h.at, n * 3, o, 0); for (c in 0..2) o[c] += P[b * 3 + c]
    }

    /**
     * As molas e o balanço mexem o tronco e os braços cada um por si: a mão que a animação encosta na cintura ou no peito ficava boiando ou
     * entrando neles. Aqui ela vai junto com o pedaço do corpo em que está encostada, e o braço se dobra para acompanhar.
     */
    private fun holdOn(dt: Float, sc: Scene, base: FloatArray): Boolean {
        if (!able) return false
        forwardDrawn(base); var moved = false
        for (k in 0..1) {
            val (iS, iE, iH) = armBones[k]; if (iS < 0 || iE < 0 || iH < 0) continue
            var gap = 9f; var face = false
            if (sc.point <= 0f || k == 1) for (n in 0 until shape!!.hands[k].count) { handPoint(k, n, drawnP, drawnQ, near); val d = bodyGap(near, 0, drawnP, drawnQ, false); if (d < gap) { gap = d; face = onHead } }
            val want = ease((HOLD_FAR - gap) / (HOLD_FAR - HOLD_NEAR)) * (1f - seat)
            stuck[k] += (want - stuck[k]) * (1f - exp(-dt * (if (want > stuck[k]) 16f else 11f))); if (frames == 0) stuck[k] = want
            val g = stuck[k]; if (g < 0.004f) continue
            moved = true
            for (c in 0..2) near[c] = drawnP[iH * 3 + c]
            if (face) {
                for (c in 0..2) tmpA[c] = near[c] - drawnP[iHead * 3 + c]
                unrotate(drawnQ, iHead * 4, tmpA, 0, tmpB, 0); rotate(wq, iHead * 4, tmpB, 0, onTorso, 0); for (c in 0..2) onTorso[c] += wp[iHead * 3 + c]
                conj(drawnQ, iHead * 4, rq); mul(wq, iHead * 4, rq, 0, rq2, 0); mul(rq2, 0, drawnQ, iH * 4, onTorsoQ, 0)
            } else {
                unbend(near, 0, drawnP, drawnQ, atRest); bentBy(drawnQ, bendQ0); onTorso.fill(0f)
                for ((n, i) in body.withIndex()) {
                    val w = share[n]; if (w <= 0f) continue
                    for (c in 0..2) tmpA[c] = atRest[c] - wp0[i * 3 + c]
                    unrotate(wq0, i * 4, tmpA, 0, tmpB, 0); rotate(wq, i * 4, tmpB, 0, tmpA, 0); for (c in 0..2) onTorso[c] += w * (tmpA[c] + wp[i * 3 + c])
                }
                bentBy(wq, bendQ1); conj(bendQ0, 0, rq); mul(bendQ1, 0, rq, 0, rq2, 0); mul(rq2, 0, drawnQ, iH * 4, onTorsoQ, 0)
            }
            for (c in 0..2) handP[c] = wp[iH * 3 + c] + (onTorso[c] - wp[iH * 3 + c]) * g
            nlerp(wq, iH * 4, onTorsoQ, 0, g, rq2); rq2.copyInto(handQ)
            reach(k)
            for (i in handAll[k]) if (i != iH) { nlerp(outQ, i * 4, showQ, i * 4, g * 0.94f, rq2); rq2.copyInto(outQ, i * 4) }
        }
        return moved
    }

    /** a menor distância (metros) da mão [k] até o corpo, do jeito que ela está na tela; negativa = dentro dele */
    internal fun handGap(k: Int): Float { var d = 9f; if (able) for (n in 0 until shape!!.hands[k].count) { handPoint(k, n, wp, wq, near); d = min(d, bodyGap(near, 0, wp, wq, seat < 0.5f)) }; return d }

    /** quanto cada mão está sendo afastada do corpo */
    private val outwards = Array(2) { FloatArray(3) }
    private val sum = FloatArray(3); private val shift = FloatArray(3)
    /** A mão que entraria no corpo (o caminho de uma animação para outra, um balanço maior) sai pelo lado mais perto, e o braço acompanha. */
    private fun keepOut(dt: Float, sc: Scene): Boolean {
        if (!able) return false
        var moved = false
        for (k in 0..1) {
            val (iS, iE, iH) = armBones[k]; if (iS < 0 || iE < 0 || iH < 0) continue
            shift.fill(0f)
            if (sc.point <= 0f || k == 1) for (round in 0..3) {
                var worst = 0f; sum.fill(0f)
                for (n in 0 until shape!!.hands[k].count) {
                    handPoint(k, n, wp, wq, near); for (c in 0..2) near[c] += shift[c]
                    val into = HAND_AIR - bodyGap(near, 0, wp, wq, true); if (into <= 0f) continue
                    worst = max(worst, into); for (c in 0..2) sum[c] += exit[c] * into * into
                }
                val l = len(sum); if (worst <= 0f || l < 1e-12f) break
                for (c in 0..2) shift[c] += sum[c] / l * min(worst, 0.06f)
            }
            val o = outwards[k]; val need = len(shift); val was = len(o)
            val a = 1f - exp(-dt * (if (need > was) 150f else 12f)); for (c in 0..2) o[c] += (shift[c] - o[c]) * a
            if (need <= 0f && len(o) < 2e-4f) { o.fill(0f); continue }
            moved = true; for (c in 0..2) handP[c] = wp[iH * 3 + c] + o[c]; for (c in 0..3) handQ[c] = wq[iH * 4 + c]
            reach(k)
        }
        return moved
    }

    // ---------------- uma mão não entra na outra ----------------
    /** quanto as mãos estão sendo afastadas uma da outra (a direita anda metade, a esquerda a outra metade, para o lado contrário) */
    private val push = FloatArray(3)
    /** 1 = as mãos estão encostadas na animação (palmas juntas): na tela elas ficam encostadas do mesmo jeito, sem as molas abrirem uma fresta */
    private var hold = 0f
    private val heldP = Array(2) { FloatArray(3) }; private val heldQ = Array(2) { FloatArray(4) }
    private val besideP = FloatArray(3); private val besideQ = FloatArray(4)
    private val iTip = IntArray(4) { index(SIDES[it / 2] + "Fingers" + (it % 2 + 1)) }
    /** punho, palma e dedos de cada mão: na tela e como a animação desenhou */
    private val shownHand = Array(2) { FloatArray(PADS * 6) }
    private val drawnHand = Array(2) { FloatArray(PADS * 6) }
    private val awayShown = FloatArray(3); private val awayDrawn = FloatArray(3)

    private fun pads(k: Int, hand: FloatArray, q: FloatArray, elbowX: Float, elbowY: Float, elbowZ: Float, o: FloatArray, bend1: FloatArray, bend2: FloatArray) {
        //punho: os últimos 6 cm do antebraço
        val ex = elbowX - hand[0]; val ey = elbowY - hand[1]; val ez = elbowZ - hand[2]; val el = sqrt(ex * ex + ey * ey + ez * ez).coerceAtLeast(1e-5f)
        o[0] = hand[0] + ex / el * 0.06f; o[1] = hand[1] + ey / el * 0.06f; o[2] = hand[2] + ez / el * 0.06f
        for (c in 0..2) { o[3 + c] = hand[c]; o[6 + c] = hand[c] }
        val f1 = iTip[k * 2]; val f2 = iTip[k * 2 + 1]
        for (c in 0..2) tmpA[c] = showT[f1 * 3 + c] * scale
        rotate(q, 0, tmpA, 0, tmpB, 0); for (c in 0..2) { o[9 + c] = hand[c] + tmpB[c]; o[12 + c] = o[9 + c] }
        mul(q, 0, bend1, f1 * 4, rq, 0)
        for (c in 0..2) tmpA[c] = showT[f2 * 3 + c] * scale
        rotate(rq, 0, tmpA, 0, tmpB, 0); mul(rq, 0, bend2, f2 * 4, rq2, 0); rotate(rq2, 0, tmpA, 0, tmpC, 0)
        //o segundo osso tem quase o tamanho do primeiro
        for (c in 0..2) o[15 + c] = o[12 + c] + tmpB[c] + tmpC[c] * 0.8f
    }

    /** a menor folga entre as duas mãos (negativa = uma dentro da outra); [away] = da esquerda para a direita, tamanho 1; devolve também a distância em gapDist */
    private var gapDist = 0f
    private fun clearance(l: FloatArray, r: FloatArray, away: FloatArray): Float {
        var best = 9f
        for (i in 0 until PADS) for (j in 0 until PADS) {
            if (i == 0 && j == 0) continue
            val d = segments(l, i * 6, r, j * 6); val c = d - PAD_R[i] - PAD_R[j]
            if (c < best) { best = c; gapDist = d; for (n in 0..2) away[n] = if (d > 1e-5f) (onB[n] - onA[n]) / d else 0f }
        }
        return best
    }

    /** distância entre o segmento em [i] de a e o em [j] de b; onA e onB = os pontos mais perto */
    private fun segments(a: FloatArray, i: Int, b: FloatArray, j: Int): Float {
        var aa = 0f; var ee = 0f; var f = 0f; var cc = 0f; var bb = 0f
        for (c in 0..2) {
            val d1 = a[i + 3 + c] - a[i + c]; val d2 = b[j + 3 + c] - b[j + c]; val r = a[i + c] - b[j + c]
            aa += d1 * d1; ee += d2 * d2; f += d2 * r; cc += d1 * r; bb += d1 * d2
        }
        val den = aa * ee - bb * bb
        var u = if (den > 1e-12f) ((bb * f - cc * ee) / den).coerceIn(0f, 1f) else 0f
        var v = (bb * u + f) / max(ee, 1e-9f)
        if (v < 0f) { v = 0f; u = (-cc / max(aa, 1e-9f)).coerceIn(0f, 1f) } else if (v > 1f) { v = 1f; u = ((bb - cc) / max(aa, 1e-9f)).coerceIn(0f, 1f) }
        for (c in 0..2) { onA[c] = a[i + c] + (a[i + 3 + c] - a[i + c]) * u; onB[c] = b[j + c] + (b[j + 3 + c] - b[j + c]) * v }
        return dist(onA, 0, onB, 0)
    }

    /**
     * Na animação as mãos no máximo se encostam. O que as molas, o balanço ou a passagem de uma animação para outra puserem a mais
     * é desfeito aqui: as duas se afastam pelo lado em que a animação as desenhou, macio, dobrando os braços.
     */
    private fun handsApart(dt: Float): Boolean {
        val (sL, eL, hL) = armBones[0]; val (sR, eR, hR) = armBones[1]
        if (sL < 0 || sR < 0 || eL < 0 || eR < 0 || hL < 0 || hR < 0 || iTip.any { it < 0 } || handPath[0].isEmpty() || handPath[0][0] != handPath[1][0]) return false
        var want = 0f; var touch = 0f; var loose = false
        if (dist(wp, hL * 3, wp, hR * 3) < 0.34f) {
            for (k in 0..1) {
                val (_, e, h) = armBones[k]
                for (c in 0..2) handP[c] = wp[h * 3 + c]; for (c in 0..3) handQ[c] = wq[h * 4 + c]
                pads(k, handP, handQ, wp[e * 3], wp[e * 3 + 1], wp[e * 3 + 2], shownHand[k], outQ, outQ)
                //as mesmas mãos como a animação deste instante desenhou, no lugar em que o quadril está
                val root = handPath[k][0]
                for (c in 0..3) handQ[c] = wq[root * 4 + c]; for (c in 0..2) handP[c] = wp[root * 3 + c]
                for ((n, i) in handPath[k].withIndex()) {
                    if (n == 0) continue
                    if (i == h) for (c in 0..2) elbow[c] = handP[c]
                    for (c in 0..2) tmpA[c] = inT[i * 3 + c] * scale
                    rotate(handQ, 0, tmpA, 0, tmpB, 0); for (c in 0..2) handP[c] += tmpB[c]
                    mul(handQ, 0, inQ, i * 4, rq2, 0); rq2.copyInto(handQ)
                }
                pads(k, handP, handQ, elbow[0], elbow[1], elbow[2], drawnHand[k], inQ, inQ)
                handP.copyInto(heldP[k]); handQ.copyInto(heldQ[k])
            }
            val drawn = clearance(drawnHand[0], drawnHand[1], awayDrawn); val near = gapDist
            val shown = clearance(shownHand[0], shownHand[1], awayShown); val d = gapDist
            val same = awayShown[0] * awayDrawn[0] + awayShown[1] * awayDrawn[1] + awayShown[2] * awayDrawn[2]
            //já trocaram de lado: o caminho de volta passa pela mão inteira
            val crossed = same < -0.2f && near < 0.12f && drawn < 0.06f
            val need = if (crossed) d + d - shown + min(drawn, 0f) else min(drawn, 0f) - shown
            if (need > 0f) { want = min(need, 0.08f); if (crossed || d < 0.004f) awayDrawn.copyInto(awayShown) }
            //como a direita está em relação à esquerda na animação, e quanto isso está longe do que aparece na tela
            for (c in 0..2) tmpA[c] = heldP[1][c] - heldP[0][c]
            unrotate(heldQ[0], 0, tmpA, 0, tmpC, 0)
            //outra animação (ou as mãos se abrindo depressa): solta como estava, sem puxar para o jeito novo
            loose = hold >= 0.02f && dist(tmpC, 0, besideP, 0) > 0.025f
            if (!loose) { tmpC.copyInto(besideP); conj(heldQ[0], 0, rq); mul(rq, 0, heldQ[1], 0, besideQ, 0) }
            rotate(wq, hL * 4, besideP, 0, tmpB, 0); var off = 0f
            for (c in 0..2) off += sq(wp[hR * 3 + c] - wp[hL * 3 + c] - tmpB[c])
            if (!loose) touch = ease((0.004f - drawn) / 0.012f) * ease((0.16f - sqrt(off)) / 0.09f)
        }
        val was = len(push)
        hold += (touch - hold) * (1f - exp(-dt * (if (touch > hold) 28f else if (loose) 40f else 16f))); if (touch <= 0f && hold < 0.004f) hold = 0f
        if (want <= 0f && was < 2e-4f && hold <= 0f) { push.fill(0f); return false }
        val k = 1f - exp(-dt * (if (want > was) 42f else 14f))
        for (c in 0..2) push[c] += ((if (want > 0f) awayShown[c] * want else 0f) - push[c]) * k
        for (side in 0..1) {
            val h = armBones[side][2]; val sign = if (side == 0) -0.5f else 0.5f
            for (c in 0..2) heldP[side][c] = wp[h * 3 + c] + push[c] * sign; for (c in 0..3) heldQ[side][c] = wq[h * 4 + c]
        }
        if (hold > 0f) {
            //cada mão cede metade: a rotação do meio, e as duas em volta do ponto em que já estão
            conj(besideQ, 0, rq); mul(heldQ[1], 0, rq, 0, rq2, 0); nlerp(heldQ[0], 0, rq2, 0, 0.5f, foreQ)
            rotate(foreQ, 0, besideP, 0, tmpB, 0); mul(foreQ, 0, besideQ, 0, armQ, 0)
            for (c in 0..2) {
                val mid = (heldP[0][c] + heldP[1][c]) / 2f
                heldP[0][c] += (mid - tmpB[c] / 2f - heldP[0][c]) * hold; heldP[1][c] += (mid + tmpB[c] / 2f - heldP[1][c]) * hold
            }
            nlerp(heldQ[0], 0, foreQ, 0, hold, rq); rq.copyInto(heldQ[0]); nlerp(heldQ[1], 0, armQ, 0, hold, rq); rq.copyInto(heldQ[1])
            for (f in iTip) { nlerp(outQ, f * 4, inQ, f * 4, hold, rq); rq.copyInto(outQ, f * 4) }
        }
        for (side in 0..1) { heldP[side].copyInto(handP); heldQ[side].copyInto(handQ); reach(side) }
        return true
    }

    /** posições e rotações no mundo de todos os ossos */
    private fun forward(base: FloatArray) {
        scale = colLen(base, 0)
        quatFrom(base, rq2, 0)
        for (i in 0 until count) {
            val p = parent[i]
            for (c in 0..2) tmpA[c] = showT[i * 3 + c] * scale
            if (p < 0) {
                rotate(rq2, 0, tmpA, 0, tmpB, 0); for (c in 0..2) wp[i * 3 + c] = base[12 + c] + tmpB[c]
                mul(rq2, 0, outQ, i * 4, wq, i * 4)
            } else {
                rotate(wq, p * 4, tmpA, 0, tmpB, 0); for (c in 0..2) wp[i * 3 + c] = wp[p * 3 + c] + tmpB[c]
                mul(wq, p * 4, outQ, i * 4, wq, i * 4)
            }
        }
    }

    // ---------------- simulação das cadeias ----------------
    private fun updateCapsules() {
        for (cp in capsules) for (c in 0..2) { cp.pa[c] = wp[cp.a * 3 + c]; cp.pb[c] = wp[cp.b * 3 + c] }
        for (cp in capsules) if (cp.up != 0f) {
            tmpB[0] = 0f; tmpB[1] = cp.up; tmpB[2] = -0.01f
            //o "pra cima" da cabeça na pose de repouso, girado com ela
            if (simReady) { unrotate(wq0, cp.a * 4, tmpB, 0, tmpC, 0); rotate(wq, cp.a * 4, tmpC, 0, tmpB, 0) }
            for (c in 0..2) { cp.pa[c] += tmpB[c]; cp.pb[c] = cp.pa[c] }
        }
    }

    private fun capDist(cp: Capsule, p: FloatArray, o: Int): Float {
        closest(cp, p, o); return sqrt(sq(p[o] - tmpB[0]) + sq(p[o + 1] - tmpB[1]) + sq(p[o + 2] - tmpB[2]))
    }
    private fun closest(cp: Capsule, p: FloatArray, o: Int) {
        val dx = cp.pb[0] - cp.pa[0]; val dy = cp.pb[1] - cp.pa[1]; val dz = cp.pb[2] - cp.pa[2]
        val l2 = dx * dx + dy * dy + dz * dz
        val u = if (l2 < 1e-8f) 0f else (((p[o] - cp.pa[0]) * dx + (p[o + 1] - cp.pa[1]) * dy + (p[o + 2] - cp.pa[2]) * dz) / l2).coerceIn(0f, 1f)
        tmpB[0] = cp.pa[0] + dx * u; tmpB[1] = cp.pa[1] + dy * u; tmpB[2] = cp.pa[2] + dz * u
    }

    private val pq = FloatArray(4); private val pp = FloatArray(3)
    private val goal = FloatArray(3); private val cdir = FloatArray(3); private val piv = FloatArray(3); private val cur = FloatArray(3)
    private val legA = FloatArray(3); private val legB = FloatArray(3); private val old = FloatArray(3); private val yawQ = FloatArray(4)

    private fun simulate(dt: Float, sc: Scene) {
        if (chains.isEmpty()) return
        val first = !simReady
        if (first) { simReady = true }
        updateCapsules()
        if (!first && sc.yawStep != 0f) for (ch in chains) if (ch.kind.spin > 0f) turn(ch, sc.yawStep * DEG * ch.kind.spin, sc.yawX, sc.yawZ)
        updateHands(); if (cloth.isNotEmpty()) thighs()
        chair = if (sc.onSofa) CHAIR_TIME else max(0f, chair - dt)
        //descruzou as pernas, mas ainda está sentada: o pano continua apoiado até o quadril subir
        val low = if (iHips < 0 || laid == 0f) 0f else ease((wp0[iHips * 3 + 1] - 0.05f - wp[iHips * 3 + 1]) / 0.16f)
        laid = if (sc.onSofa) 1f else if (first) 0f else max(laid * exp(-dt * 7f), low * laid); if (laid < 0.004f) laid = 0f
        if (flaps.isNotEmpty()) hipTurn()
        if (cloth.isNotEmpty()) { skinBody(); if (first) skinB.copyInto(skinA) }
        if (cloth.isNotEmpty()) { satNow(); netOn = if (net == null) 0f else ease((max(raisedL, raisedR) - 0.05f) / 0.40f) }
        if (netOn == 0f) rootUp.fill(0f)
        val steps = if (first) 1 else max(1, ceil(dt * 140f).toInt())
        val h = dt / steps
        for (st in 1..steps) {
            val f = st.toFloat() / steps
            for (ch in chains) if (!ch.kind.over && ch.lap < 0) stepChain(ch, h, f, first, sc, time - dt + h * st)
            //sentada a poltrona segura o pano; assim que o quadril sobe, ele volta a contornar o corpo
            if (cloth.isNotEmpty()) clothStep(h, f, first, sc, dt, time - dt + h * st, if (first || sc.onSofa && low >= 0.5f) 0f else if (sc.onSofa) 1f - 2f * low else 1f)
            else if (!first) for (ch in chains) { val nx = ch.ringNext ?: continue; ring(ch, nx) }
            for (ch in flaps) stepChain(ch, h, f, first, sc, time - dt + h * st)
            if (!first) for (ch in flaps) ch.beside?.let { apart(ch, it) }
        }
        if (cloth.isNotEmpty()) skinB.copyInto(skinA)
        if (cloth.isNotEmpty()) for (side in 0..1) { thighA[side].copyInto(thighWas[side]); wq.copyInto(legWas[side], 0, (if (side == 0) iLegL else iLegR) * 4, (if (side == 0) iLegL else iLegR) * 4 + 4) }
        for (ch in chains) {
            val p = parent[ch.nodes[0]]
            //o que treme menos que o olho acompanha some aqui; solto no ar (e na saia, que no colo já tem lugar certo), aparece o que a física fez
            if (first || laid == 0f || !ch.kind.sofa || ch.lap >= 0) ch.x.copyInto(ch.seen)
            else {
                val a = 1f - exp(-dt * (9f + 70f * (1f - laid) * (1f - laid) + 400f * sq(sq(1f - laid))))
                //em relação ao quadril: quando ela se levanta, o pano sobe junto, em vez de ficar para trás e atravessar ela
                conj(ch.parentPrevQ, 0, rq); mul(wq, p * 4, rq, 0, rq2, 0)
                for (k in 0 until ch.n) {
                    val o = k * 3; for (c in 0..2) tmpA[c] = ch.seen[o + c] - ch.parentPrevP[c]
                    rotate(rq2, 0, tmpA, 0, tmpB, 0)
                    for (c in 0..2) { val was = wp[p * 3 + c] + tmpB[c]; ch.seen[o + c] = was + (ch.x[o + c] - was) * a }
                }
            }
            if (ch.lap < 0) writeChain(ch)
            //guarda o pai deste quadro para interpolar no próximo
            for (c in 0..2) ch.parentPrevP[c] = wp[p * 3 + c]
            for (c in 0..3) ch.parentPrevQ[c] = wq[p * 4 + c]
        }
        if (cloth.isNotEmpty()) writeCloth()
    }

    /** leva a cadeia junto com o giro do corpo (só o que sobra vira inércia) */
    private fun turn(ch: Chain, a: Float, x0: Float, z0: Float) {
        val c = cos(a); val s = sin(a)
        fun pt(p: FloatArray, o: Int) { val x = p[o] - x0; val z = p[o + 2] - z0; p[o] = c * x + s * z + x0; p[o + 2] = -s * x + c * z + z0 }
        fun vec(p: FloatArray, o: Int) { val x = p[o]; val z = p[o + 2]; p[o] = c * x + s * z; p[o + 2] = -s * x + c * z }
        for (k in 0 until ch.n) { pt(ch.x, k * 3); pt(ch.seen, k * 3); pt(ch.goalPrev, k * 3); vec(ch.v, k * 3); if (ch.lap >= 0) pt(netGoal, ch.lap * 6 + k * 3) }
        pt(ch.parentPrevP, 0)
        rq[0] = 0f; rq[1] = sin(a * .5f); rq[2] = 0f; rq[3] = cos(a * .5f)
        mul(rq, 0, ch.parentPrevQ, 0, rq2, 0); rq2.copyInto(ch.parentPrevQ)
    }

    // mãos: pulso, palma, e de cada dedo o nó, o meio e a ponta (as fitas do lado encostam neles em vez de atravessar)
    private val handBones = Array(2) { k -> IntArray(HAND_FINGERS.size * 2 + 1) { n -> index(SIDES[k] + if (n == 0) "Hand" else HAND_FINGERS[(n - 1) / 2] + (2 - n % 2)) } }
    private val hands = Array(2) { FloatArray(HAND_POINTS * 3) }
    private val depth = FloatArray(3)
    private fun updateHands() {
        if (iHips < 0) return
        bodyYaw(iHips, wq, iHips * 4)
        tmpA[0] = 0f; tmpA[1] = 0f; tmpA[2] = 1f; rotate(yawQ, 0, tmpA, 0, depth, 0)
        for (ch in flaps) rotate(yawQ, 0, ch.outB, 0, ch.outW, 0)
        for (k in 0..1) {
            val b = handBones[k]; val h = hands[k]; if (b.any { it < 0 }) continue
            for (c in 0..2) { h[c] = wp[b[0] * 3 + c]; h[3 + c] = h[c] * 0.45f + wp[b[1] * 3 + c] * 0.55f }
            //a ponta segue a última falange
            for (f in HAND_FINGERS.indices) { val a = b[f * 2 + 1] * 3; val m = b[f * 2 + 2] * 3; val o = 6 + f * 9; for (c in 0..2) { h[o + c] = wp[a + c]; h[o + 3 + c] = wp[m + c]; h[o + 6 + c] = wp[m + c] + (wp[m + c] - wp[a + c]) * 1.25f } }
        }
    }
    /** a meia grossura da mão em cada ponto: pulso, palma e os três de cada dedo */
    private fun handThick(j: Int) = when { j == 0 -> 0.029f; j == 1 -> 0.021f; (j - 2) % 3 == 0 -> 0.014f; else -> 0.009f }

    /** quanto a fita, com a ponta do pedaço no ponto [p], passou do lado de dentro da mão (0 = não encosta) */
    private fun handOver(ch: Chain, px: Float, py: Float, pz: Float): Float {
        val k = if (ch.right) 1 else 0; val h = hands[k]
        if (handBones[k][0] < 0) return 0f
        val hx = wp[iHips * 3]; val hz = wp[iHips * 3 + 2]; val ox = ch.outW[0]; val oz = ch.outW[2]
        fun out(x: Float, z: Float) = (x - hx) * ox + (z - hz) * oz
        fun along(x: Float, z: Float) = (x - hx) * oz - (z - hz) * ox
        val span = piv[1] - py; if (span < 0.004f) return 0f
        val lp = out(piv[0], piv[2]); val lx = out(px, pz); val ap = along(piv[0], piv[2]); val ax = along(px, pz)
        val face = if (ch.covered) CLOTH_FACE + FLAP_THIN else CLOTH_FACE
        var need = 0f
        for (j in 0 until HAND_POINTS) {
            val u = (piv[1] - h[j * 3 + 1]) / span
            //perto das bordas a mão entra e sai aos poucos; apoiada na cintura, acima de onde a fita nasce, ela não empurra nada
            val wy = ((u - 0.04f) / 0.25f).coerceIn(0f, 1f) * ((1.5f - u) / 0.3f).coerceIn(0f, 1f); if (wy <= 0f) continue
            val x = h[j * 3]; val z = h[j * 3 + 2]; val lh = out(x, z); if (lh < 0.07f) continue
            val r = handThick(j); val v = u.coerceIn(0f, 1.2f)
            val wz = 1f - ((abs(along(x, z) - ap - (ax - ap) * v) - ch.half - r) / 0.03f).coerceIn(0f, 1f); if (wz <= 0f) continue
            val over = lp + (lx - lp) * v + face - (lh - r)
            //mão bem pra dentro (na cintura, por exemplo): a fita passa por fora dela, não é puxada pro corpo
            val deep = 1f - ((over - 0.075f) / 0.045f).coerceIn(0f, 1f)
            if (over > 0f) need = max(need, over / u.coerceIn(0.45f, 1f) * wy * wz * deep)
        }
        return min(need, 0.12f)
    }

    /** a fita (superfície que se estende para a frente e para trás) fica do lado de dentro da mão: o repouso dela cede macio */
    private fun handPress(ch: Chain, s: Int, L: Float, h: Float) {
        val need = handOver(ch, piv[0] + goal[0] * L, piv[1] + goal[1] * L, piv[2] + goal[2] * L)
        ch.press[s] += (need - ch.press[s]) * (1f - exp(-h * (if (need > ch.press[s]) 26f else 9f)))
        if (ch.press[s] < 1e-4f) return
        val m = ch.press[s] / L
        goal[0] -= ch.outW[0] * m; goal[2] -= ch.outW[2] * m
        val l = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= l
    }

    /** o que sobrar (a fita ainda vindo com embalo) sai pela posição, sem virar impulso */
    private fun handPush(ch: Chain, o: Int, h: Float) {
        val need = handOver(ch, ch.x[o], ch.x[o + 1], ch.x[o + 2]); if (need <= 0f) return
        val ox = ch.outW[0]; val oz = ch.outW[2]; val m = min(need * 0.16f, h * 0.55f)
        ch.x[o] -= ox * m; ch.x[o + 2] -= oz * m
        val out = ch.v[o] * ox + ch.v[o + 2] * oz
        if (out > 0f) { ch.v[o] -= ox * out * 0.3f; ch.v[o + 2] -= oz * out * 0.3f }
    }

    /**
     * direção de repouso do segmento [s] com o pai na rotação pq: presa ao pai, puxada pela gravidade ou levada pelas coxas.
     * Na parte de trás da saia as coxas só empurram para fora: quando elas vão para a frente (pulo), o pano de trás pende do quadril
     * em vez de ser puxado para dentro. [free]: 0 na poltrona, 1 em pé.
     */
    private fun goalDir(ch: Chain, s: Int, free: Float) {
        rotate(pq, 0, ch.dirP, s * 3, cdir, 0)
        val k = ch.kind
        if (ch.skirt && iLegL >= 0) {
            //a saia vai para onde a coxa leva; quanto mais a coxa se levanta, mais o pano se deita em cima dela
            lapGoal(0, ch.lapL, s, ch.len[s], legA); lapGoal(1, ch.lapR, s, ch.len[s], legB)
            val w = ch.side
            for (c in 0..2) legA[c] = legA[c] * w + legB[c] * (1 - w) - piv[c]
            val ll = max(1e-5f, len(legA)); for (c in 0..2) legA[c] /= ll
            val back = ch.back * free
            if (free > 0f) backward(ch)
            if (back > 0f) {
                rotate(yawQ, 0, ch.dirW, s * 3, legB, 0)
                val pull = (legA[0] - legB[0]) * away[0] + (legA[2] - legB[2]) * away[2]
                if (pull < 0f) { legA[0] -= away[0] * pull * back; legA[2] -= away[2] * pull * back; val l = max(1e-5f, len(legA)); for (c in 0..2) legA[c] /= l }
            }
            val up = raisedL * w + raisedR * (1 - w); val stay = 0.22f * (1f - up) + up * (1f - ch.front); for (c in 0..2) goal[c] = cdir[c] * stay + legA[c] * (1f - stay)
        } else {
            //como ficaria com o corpo reto (só girado de lado): é para onde o peso puxa
            rotate(yawQ, 0, ch.dirW, s * 3, legA, 0)
            for (c in 0..2) goal[c] = cdir[c] * (1 - k.hang) + legA[c] * k.hang
        }
        val l = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= l
        if (k.loft > 0f && abs(air) > 0.05f) {
            //o ar passando por ela no pulo: caindo levanta (e abre) o tecido e o cabelo, subindo gruda um pouco
            val axis = (if (k.head) iHead else iHips) * 3
            val ox = piv[0] - wp[axis]; val oz = piv[2] - wp[axis + 2]; val ol = sqrt(ox * ox + oz * oz).coerceAtLeast(1e-4f)
            val much = if (k.calm) 0.30f + 0.70f * fly else 1f
            val up = (if (air < 0f) -air else -0.45f * air) * much; val out = k.flare * abs(air) * much
            goal[0] += ox / ol * out; goal[1] += k.loft * up; goal[2] += oz / ol * out
            val n = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= n
        }
        //no ar os lados e a parte de trás abrem junto com a da frente, até onde a saia ainda cobre ela
        if (free > 0f && ch.opens > 0f) {
            val open = ch.opens * free * aloft * (OPEN_FLOAT * drift + OPEN_FALL * max(0f, -air)); if (open < 0.01f) return
            goal[0] += away[0] * open; goal[2] += away[2] * open
            val n = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= n
            modest(ch, goal, 1f)
        }
    }

    /** a parte de trás da saia nunca passa do ângulo em que ainda cobre ela: [d] volta para baixo na fração [k] do que passou */
    private fun modest(ch: Chain, d: FloatArray, k: Float): Boolean {
        val r = ch.nodes[0] * 3; val h = iHips * 3
        val x = wp[r] - wp[h]; val z = wp[r + 2] - wp[h + 2]; val l = sqrt(x * x + z * z).coerceAtLeast(1e-4f)
        val out = (d[0] * x + d[2] * z) / l; val most = OPEN_MAX + (1f - ch.back) * 0.45f
        val over = atan2(out, -d[1]) - most; if (over <= 0f || out <= 0f) return false
        //gira em volta do eixo que passa de lado pelo gomo
        val a = over * k; val c = cos(a); val s = sin(a); val no = out * c + d[1] * s; val ny = d[1] * c - out * s
        d[0] += (no - out) * x / l; d[2] += (no - out) * z / l; d[1] = ny
        return true
    }

    /** onde o pedaço estaria se a peça fosse dura, e o osso em que ela está presa */
    private val fixed = FloatArray(3)
    private val baseQ = FloatArray(4)
    private val aside = FloatArray(3); private val headP = FloatArray(3)
    /** a direção [d] não passa de [most] radianos de [fixed]: volta na fração [k] do que passou. O fim do caminho freia, não bate */
    private fun within(d: FloatArray, most: Float, k: Float): Boolean {
        val dot = (d[0] * fixed[0] + d[1] * fixed[1] + d[2] * fixed[2]).coerceIn(-1f, 1f); val an = acos(dot); val free = most * 0.55f
        if (an <= free) return false
        val room = most - free; val to = an + (free + room * (1f - exp(-(an - free) / room)) - an) * k
        val sn = sin(an); if (sn < 1e-4f) return false
        val ka = sin(an - to) / sn; val kb = sin(to) / sn
        for (c in 0..2) d[c] = fixed[c] * ka + d[c] * kb
        val l = max(1e-5f, len(d)); for (c in 0..2) d[c] /= l
        return true
    }

    /** para onde a parte de trás da saia abre: para trás dela e um pouco para fora (os gomos vão juntos, sem esticar o pano) */
    private val away = FloatArray(3)
    private fun backward(ch: Chain) {
        val r = ch.nodes[0] * 3; val h = iHips * 3
        var x = wp[r] - wp[h]; var z = wp[r + 2] - wp[h + 2]; var l = sqrt(x * x + z * z).coerceAtLeast(1e-4f); x /= l; z /= l
        val b = 0.65f * ch.back; x = x * (1 - b) - depth[0] * b; z = z * (1 - b) - depth[2] * b; l = sqrt(x * x + z * z).coerceAtLeast(1e-4f); away[0] = x / l; away[2] = z / l
    }

    /** velocidade para cima do quadril (m/s), suavizada */
    private var air = 0f
    /** quanto o pano está sem peso (0 = normal, 1 = flutua), que é o que acontece no alto do pulo */
    private var drift = 0f
    /** 1 = os pés saíram do chão. Agachar ou abaixar rápido não levanta a saia, só o pulo */
    private var aloft = 0f
    /** quanto o cabelo está solto: 1 = no ar, e depois do pouso ele ainda desce sozinho antes de se aquietar */
    private var fly = 0f
    /** quanto a saia já está livre da poltrona */
    private var loose = 0f
    private var hipsY = 0f
    private fun airflow(dt: Float, onSofa: Boolean) {
        val y = if (iHips >= 0) wp[iHips * 3 + 1] else 0f
        val v = if (frames == 0) 0f else ((y - hipsY) / dt).coerceIn(-2.2f, 2.2f)
        hipsY = y; val was = air; air += (v - air) * (1f - exp(-dt * 34f)); if (frames == 0) air = 0f
        val fall = if (frames == 0) 0f else ((was - air) / dt)
        drift += (((fall - 2.5f) / 4f).coerceIn(0f, 1f) - drift) * (1f - exp(-dt * 16f)); if (frames == 0) drift = 0f
        val high = if (iHips >= 0 && !onSofa) ((y - wp0[iHips * 3 + 1] - 0.005f) / 0.03f).coerceIn(0f, 1f) else 0f
        aloft += (high - aloft) * (1f - exp(-dt * (if (high > aloft) 30f else 12f))); if (frames == 0) aloft = 0f
        fly += (aloft - fly) * (1f - exp(-dt * (if (aloft > fly) 40f else 3.4f))); if (frames == 0) fly = 0f
        loose = if (onSofa) 0f else if (frames == 0) 1f else loose + (1f - loose) * (1f - exp(-dt * 6f))
    }

    private fun bodyYaw(node: Int, qa: FloatArray, qo: Int) {
        //giro em volta do Y do mundo desde o repouso
        conj(wq0, node * 4, rq); mul(qa, qo, rq, 0, rq2, 0)
        val n = sqrt(rq2[1] * rq2[1] + rq2[3] * rq2[3])
        if (n < 1e-4f) { yawQ[0] = 0f; yawQ[1] = 0f; yawQ[2] = 0f; yawQ[3] = 1f } else { yawQ[0] = 0f; yawQ[1] = rq2[1] / n; yawQ[2] = 0f; yawQ[3] = rq2[3] / n }
    }

    private fun stepChain(ch: Chain, h: Float, f: Float, first: Boolean, sc: Scene, t: Float) {
        val root = parent[ch.nodes[0]]; val k = ch.kind
        if (first) { for (c in 0..2) pp[c] = wp[root * 3 + c]; for (c in 0..3) pq[c] = wq[root * 4 + c] }
        else {
            for (c in 0..2) pp[c] = ch.parentPrevP[c] + (wp[root * 3 + c] - ch.parentPrevP[c]) * f
            nlerp(ch.parentPrevQ, 0, wq, root * 4, f, pq)
        }
        bodyYaw(root, pq, 0)
        val easy = if (k.calm) 1f - fly else 0f
        if (k.calm) pq.copyInto(baseQ)
        if (k.face) { rotate(baseQ, 0, ch.asideB, 0, aside, 0); pp.copyInto(headP) }
        for (s in 0 until ch.n) {
            val node = ch.nodes[s]; val o = s * 3; val L = ch.len[s]
            for (c in 0..2) tmpA[c] = restT[node * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); for (c in 0..2) piv[c] = pp[c] + tmpB[c]
            goalDir(ch, s, if (sc.onSofa) 0f else loose)
            if (ch.hand && !sc.onSofa) handPress(ch, s, L, h)
            val span = if (k.calm) { rotate(baseQ, 0, ch.dirB, s * 3, fixed, 0); CALM_SPAN[min(s, 2)] + fly * 2.4f } else 0f
            if (k.face && fly > 0.01f) { for (c in 0..2) goal[c] += aside[c] * ASIDE_PULL * fly; val l = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= l }
            if (k.calm) within(goal, span * 0.8f, 1f)
            if (first) { for (c in 0..2) { ch.x[o + c] = piv[c] + goal[c] * L; ch.v[o + c] = 0f; ch.goalPrev[o + c] = ch.x[o + c] } }
            else {
                val u = if (ch.n == 1) 0f else s.toFloat() / (ch.n - 1)
                val w = (k.hz + (k.hzTip - k.hz) * u) * TAU; val d = 2 * (k.damping + easy * CALM_DAMP) * w
                //vento: onda que desce pela mecha, com rajadas lentas
                val ph = ch.phase - s * 0.75f
                val gust = 0.65f + 0.35f * sin(t * 0.37f + 1.3f) + 0.25f * sin(t * 0.83f + ch.phase * 0.3f)
                val amp = k.wind * (1f - 0.45f * easy) * sc.wind * w * w * L * gust * (0.7f + 0.5f * u)
                val wx = amp * (sin(t * 1.55f + ph) + 0.40f * sin(t * 3.1f + ph * 1.7f)); val wz = amp * 0.7f * (sin(t * 1.2f + ph * 1.3f) + 0.35f * sin(t * 2.6f + ph))
                for (c in 0..2) {
                    old[c] = ch.x[o + c]; came[o + c] = ch.x[o + c]
                    val gp = piv[c] + goal[c] * L; val gv = (gp - ch.goalPrev[o + c]) / h; ch.goalPrev[o + c] = gp
                    val a = w * w * (gp - old[c]) - d * (ch.v[o + c] - ((if (c == 1) k.rise else k.carry).let { it + (CALM_CARRY - it) * easy }) * gv) + (if (c == 0) wx else if (c == 2) wz else 0f)
                    ch.v[o + c] += a * h
                    ch.x[o + c] = old[c] + ch.v[o + c] * h
                }
                limitLen(ch.x, o, L)
                //a velocidade sai daqui: as correções abaixo só empurram a posição, não viram impulso
                for (c in 0..2) ch.v[o + c] = ((ch.x[o + c] - old[c]) / h).coerceIn(-2.6f, 2.6f)
                if (k.over) legsOut(ch, s, L) else if (k.head || k.legs) for (ci in capsules.indices) {
                    val cp = capsules[ci]; if (!((cp.head && k.head) || (cp.legs && k.legs))) continue
                    val r = ch.reach[s][ci]; closest(cp, ch.x, o)
                    var dx = ch.x[o] - tmpB[0]; var dy = ch.x[o + 1] - tmpB[1]; var dz = ch.x[o + 2] - tmpB[2]
                    val dd = sqrt(dx * dx + dy * dy + dz * dz)
                    if (dd >= r) continue
                    //sai sempre pelo lado do repouso (se fosse só pela posição, a ponta podia trocar de lado de uma vez)
                    val ex = piv[0] + goal[0] * L - tmpB[0]; val ey = piv[1] + goal[1] * L - tmpB[1]; val ez = piv[2] + goal[2] * L - tmpB[2]
                    val el = sqrt(ex * ex + ey * ey + ez * ez).coerceAtLeast(1e-5f)
                    dx = dx / r + ex / el; dy = dy / r + ey / el; dz = dz / r + ez / el
                    val nl = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f); val push = (r - dd) * SOFT / nl
                    ch.x[o] += dx * push; ch.x[o + 1] += dy * push; ch.x[o + 2] += dz * push
                    dx /= nl; dy /= nl; dz /= nl
                    val into = ch.v[o] * dx + ch.v[o + 1] * dy + ch.v[o + 2] * dz
                    if (into < 0f) { ch.v[o] -= dx * into; ch.v[o + 1] -= dy * into; ch.v[o + 2] -= dz * into }
                }
                if (ch.hand && !sc.onSofa) handPush(ch, o, h)
                if (k.over && !sc.onSofa) keepOver(ch, s)
                if (k.sofa && chair > 0f && (k.over || sc.onSofa) && sofa(ch.x, o)) for (c in 0..2) ch.v[o + c] *= 0.8f
                limitLen(ch.x, o, L)
                //limite do balanço em volta do repouso
                for (c in 0..2) cur[c] = (ch.x[o + c] - piv[c]) / L
                val dot = (cur[0] * goal[0] + cur[1] * goal[1] + cur[2] * goal[2]).coerceIn(-1f, 1f); val an = acos(dot)
                if (an > k.maxAngle && !(k.sofa && sc.onSofa)) {
                    val sn = sin(an).coerceAtLeast(1e-4f); val b = 1f + (k.maxAngle / an - 1f) * SOFT
                    val ka = sin((1 - b) * an) / sn; val kb = sin(b * an) / sn
                    for (c in 0..2) cur[c] = goal[c] * ka + cur[c] * kb
                    val l = max(1e-5f, len(cur)); for (c in 0..2) ch.x[o + c] = piv[c] + cur[c] / l * L
                    for (c in 0..2) ch.v[o + c] *= 0.93f
                }
                if (k.calm) {
                    for (c in 0..2) cur[c] = (ch.x[o + c] - piv[c]) / L
                    if (within(cur, span, 0.4f)) for (c in 0..2) { ch.x[o + c] = piv[c] + cur[c] * L; ch.v[o + c] *= 0.94f }
                }
                if (k.face) {
                    //do lado do rosto dela, e no ar um pouco mais para fora
                    val least = (ch.asideAt[s] - 0.008f) * (1f - fly) + ASIDE_AIR * fly
                    val at = (ch.x[o] - headP[0]) * aside[0] + (ch.x[o + 1] - headP[1]) * aside[1] + (ch.x[o + 2] - headP[2]) * aside[2]
                    if (at < least) {
                        val into = min(0f, ch.v[o] * aside[0] + ch.v[o + 1] * aside[1] + ch.v[o + 2] * aside[2])
                        for (c in 0..2) { ch.x[o + c] += aside[c] * (least - at) * 0.4f; ch.v[o + c] -= aside[c] * into * 0.6f }
                    }
                }
                if (ch.opens > 0f && !sc.onSofa) {
                    for (c in 0..2) cur[c] = (ch.x[o + c] - piv[c]) / L
                    if (modest(ch, cur, SOFT)) for (c in 0..2) { val n = piv[c] + cur[c] * L; ch.v[o + c] += (n - ch.x[o + c]) / h * 0.5f; ch.x[o + c] = n }
                }
            }
            //apoiado no colo e na poltrona, o pano não quica: o que as colisões desfizeram não volta como velocidade
            if (!first && k.sofa && laid > 0f) for (c in 0..2) { val real = (ch.x[o + c] - came[o + c]) / h; ch.v[o + c] += (real * 0.55f - ch.v[o + c]) * laid }
            advance(ch, s)
        }
    }
    private val came = FloatArray(16 * 3)
    /** 1 = o pano está apoiado na poltrona; cai para 0 quando ela se levanta */
    private var laid = 0f

    // ---------------- a saia em cima das coxas ----------------
    private val thighA = Array(2) { FloatArray(3) }; private val thighV = Array(2) { FloatArray(3) }; private val thighL = FloatArray(2)
    /** quanto cada coxa está levantada: 0 = em pé, 1 = sentada */
    private var raisedL = 0f; private var raisedR = 0f

    /** onde as coxas estão neste quadro e quanto cada uma está levantada */
    private fun thighs() {
        for (side in 0..1) {
            val leg = if (side == 0) iLegL else iLegR; val knee = if (side == 0) iKneeL else iCalf
            for (c in 0..2) { thighA[side][c] = wp[leg * 3 + c]; thighV[side][c] = wp[knee * 3 + c] - wp[leg * 3 + c] }
            val l = max(1e-5f, len(thighV[side])); thighL[side] = l; for (c in 0..2) thighV[side][c] /= l
            //para baixo, no espaço do quadril
            unrotate(wq, iHips * 4, thighV[side], 0, tmpA, 0); rotate(wq0, iHips * 4, tmpA, 0, tmpB, 0)
            val up = ease((1f + tmpB[1] - 0.10f) / 0.55f); if (side == 0) raisedL = up else raisedR = up
        }
    }

    /** onde a ponta de um pedaço da saia quer ficar por causa da coxa [side] */
    private fun lapGoal(side: Int, lap: FloatArray, s: Int, length: Float, o: FloatArray) {
        val A = thighA[side]; val V = thighV[side]; val up = if (side == 0) raisedL else raisedR
        rotate(wq, (if (side == 0) iLegL else iLegR) * 4, lap, s * 5, o, 0)
        var from = 0f; for (c in 0..2) from += (piv[c] - A[c]) * V[c]
        val rest = lap[s * 5 + 4]; val u = rest + (max(rest, from + length * 0.97f) - rest) * up
        val far = lap[s * 5 + 3]; val r = far + (min(far, THIGH_TOP + (THIGH_KNEE - THIGH_TOP) * (u / max(1e-3f, thighL[side])).coerceIn(0f, 1f) + 0.008f) - far) * up
        for (c in 0..2) o[c] = A[c] + V[c] * u + o[c] * r
    }

    /** a saia como um pano em cima das pernas (ver [CompanionLap]), e quanto é ela que vale agora (0 = em pé, um tubo de molas em volta do quadril) */
    private var net: CompanionLap? = null
    private var netOn = 0f
    private var netGoal = FloatArray(0); private var netFresh = true
    /** de onde a saia partiu neste passo, e onde o tubo de molas deixou ela (6 posições e 6 velocidades por gomo) */
    private var clothFrom = FloatArray(0); private var clothTube = FloatArray(0)
    /** as coxas no quadro anterior: onde começavam e para onde estavam viradas */
    private val thighWas = Array(2) { FloatArray(3) }; private val legWas = Array(2) { FloatArray(4) }
    private val stepA = Array(2) { FloatArray(3) }; private val stepV = Array(2) { FloatArray(3) }; private val stepQ = Array(2) { FloatArray(4) }; private val netQ = FloatArray(4)

    /** a saia com as duas coxas no alto ([RaisedSkirt]): quanto é ela que vale (0 = de pé, 1 = sentada), e quanto de pernas cruzadas */
    private var satOn = 0f
    private var crossed = 0f
    private val poses = ArrayList<Raised>(2)
    private var ahead = FloatArray(0)
    /** até que ângulo cada coxa está levantada agora (radianos) */
    private val satUp = FloatArray(2)
    /** onde cada ponto fica agora, e quanto a raiz de cada gomo saiu do cinto (na dobra do quadril quem segura o pano é a coxa) */
    private var satAt = FloatArray(0); private var rootUp = FloatArray(0)
    /** a direção, o lado e a frente de cada pedaço da saia em repouso */
    private var gore0 = FloatArray(0); private var goreP = FloatArray(0); private val goreF = FloatArray(9); private val goreM = FloatArray(16)

    /** Uma das poses: cada ponto (raiz, meio, ponta) em pé e nela, no espaço do quadril e no de cada coxa (3 lugares x 2 poses x 3 números). */
    private inner class Raised(private val pose: RaisedSkirt) {
        private val at = FloatArray(cloth.size * 3 * 18)
        /** o ângulo de cada coxa nela */
        val top = FloatArray(2)

        init {
            val hip = iHips * 3; val turn = arrayOf(pose.left, pose.right)
            for (i in cloth.indices) for (s in 0..2) {
                val o = (i * 3 + s) * 18; val n = cloth[i].nodes[s] * 3
                for (c in 0..2) { at[o + c] = wp[n + c] - wp[hip + c]; at[o + 3 + c] = pose.at[(i * 3 + s) * 3 + c] }
                for (side in 0..1) {
                    val leg = (if (side == 0) iLegL else iLegR) * 3; val to = o + 6 + side * 6
                    for (c in 0..2) { tmpA[c] = wp[leg + c] - wp[hip + c]; at[to + c] = at[o + c] - tmpA[c]; tmpB[c] = at[o + 3 + c] - tmpA[c] }
                    unrotate(turn[side], 0, tmpB, 0, tmpC, 0); for (c in 0..2) at[to + 3 + c] = tmpC[c]
                }
            }
            for (side in 0..1) { val leg = (if (side == 0) iLegL else iLegR) * 3; val knee = (if (side == 0) iKneeL else iCalf) * 3; for (c in 0..2) tmpA[c] = wp[knee + c] - wp[leg + c]; rotate(turn[side], 0, tmpA, 0, tmpB, 0); top[side] = raise(tmpB) }
        }

        /** Soma em [o] onde cada ponto fica, valendo [much]: o gomo escorrega pela coxa enquanto ela sobe ou desce. */
        fun add(o: FloatArray, much: Float) {
            val u0 = ease(satUp[0] / top[0]); val u1 = ease(satUp[1] / top[1])
            for (i in cloth.indices) for (s in 0..2) {
                //a raiz fica presa no quadril: é a dobra, e não a coxa, que segura ela
                val l = if (s == 0) 0f else pose.share[i * 2]; val r = if (s == 0) 0f else pose.share[i * 2 + 1]; val n = (i * 3 + s) * 18; val to = (i * 3 + s) * 3; val hips = (u0 + u1) / 2f
                for (c in 0..2) tmpA[c] = at[n + c] + (at[n + 3 + c] - at[n + c]) * hips
                rotate(netQ, 0, tmpA, 0, tmpB, 0); for (c in 0..2) o[to + c] += (pp[c] + tmpB[c]) * (1f - l - r) * much
                for (side in 0..1) {
                    val w = (if (side == 0) l else r) * much; if (w == 0f) continue
                    val k = n + 6 + side * 6; val u = if (side == 0) u0 else u1; for (c in 0..2) tmpA[c] = at[k + c] + (at[k + 3 + c] - at[k + c]) * u
                    rotate(stepQ[side], 0, tmpA, 0, tmpB, 0); for (c in 0..2) o[to + c] += (stepA[side][c] + tmpB[c]) * w
                }
            }
        }
    }

    /** o ângulo de uma coxa a partir de reta para baixo, pela frente */
    private fun raise(v: FloatArray): Float { val a = atan2(v[2], -v[1]); return if (a < -1f) a + TAU else max(a, 0f) }

    /** Quanto ela está sentada: as duas coxas no alto ao mesmo tempo (uma só, sacudindo o pé, fica com a rede). */
    private fun satNow() {
        if (poses.isEmpty()) return
        for (side in 0..1) { unrotate(wq, iHips * 4, thighV[side], 0, tmpA, 0); rotate(wq0, iHips * 4, tmpA, 0, tmpB, 0); satUp[side] = raise(tmpB) }
        //descruzou: a coxa direita sobe, mas já não está por cima da outra (tmpB ainda é a direção dela)
        satOn = ease((min(satUp[0], satUp[1]) - 0.75f) / 0.55f); crossed = ease((satUp[1] - 1.70f) / 0.42f) * ease((tmpB[0] + 0.05f) / 0.30f)
    }

    private fun satGoals() { satAt.fill(0f); if (crossed > 0f) poses[0].add(satAt, crossed); if (crossed < 1f) poses[1].add(satAt, 1f - crossed) }

    /** direção, lado e frente do pedaço [s] do gomo [i], com os vizinhos dizendo para que lado o pano está virado */
    private fun gore(p: FloatArray, i: Int, s: Int, o: FloatArray, at: Int) {
        val k = cloth.size; val a = i * 9 + s * 3; val next = ((i + 1) % k) * 9 + s * 3; val last = ((i + k - 1) % k) * 9 + s * 3
        for (c in 0..2) { tmpA[c] = p[a + 3 + c] - p[a + c]; tmpB[c] = p[next + c] + p[next + 3 + c] - p[last + c] - p[last + 3 + c] }
        val l = max(1e-5f, len(tmpA)); for (c in 0..2) tmpA[c] /= l
        val dot = tmpA[0] * tmpB[0] + tmpA[1] * tmpB[1] + tmpA[2] * tmpB[2]; for (c in 0..2) tmpB[c] -= tmpA[c] * dot
        val w = max(1e-5f, len(tmpB)); for (c in 0..2) { o[at + c] = tmpA[c]; o[at + 3 + c] = tmpB[c] / w }
        o[at + 6] = o[at + 1] * o[at + 5] - o[at + 2] * o[at + 4]; o[at + 7] = o[at + 2] * o[at + 3] - o[at] * o[at + 5]; o[at + 8] = o[at] * o[at + 4] - o[at + 1] * o[at + 3]
    }

    /** Os ossos da saia: cada pedaço aponta para a ponta dele e fica virado como o pano em volta. */
    private fun writeCloth() {
        val k = cloth.size; val hip = iHips * 4
        for ((i, ch) in cloth.withIndex()) {
            for (c in 0..2) tmpA[c] = restT[ch.nodes[0] * 3 + c] * scale
            rotate(wq, hip, tmpA, 0, tmpB, 0); for (c in 0..2) { goreP[i * 9 + c] = wp[iHips * 3 + c] + tmpB[c] + rootUp.getOrElse(i * 3 + c) { 0f }; goreP[i * 9 + 3 + c] = ch.seen[c]; goreP[i * 9 + 6 + c] = ch.seen[3 + c] }
        }
        for (i in 0 until k) for (s in 0..1) {
            gore(goreP, i, s, goreF, 0); val f0 = i * 18 + s * 9
            //o giro do repouso até aqui
            for (row in 0..2) for (col in 0..2) goreM[col * 4 + row] = goreF[row] * gore0[f0 + col] + goreF[3 + row] * gore0[f0 + 3 + col] + goreF[6 + row] * gore0[f0 + 6 + col]
            quatFrom(goreM, rq, 0); val node = cloth[i].nodes[s]; mul(rq, 0, wq0, node * 4, wq, node * 4); norm(wq, node * 4)
            val up = if (s == 0) iHips else cloth[i].nodes[0]
            conj(wq, up * 4, rq2); mul(rq2, 0, wq, node * 4, outQ, node * 4); norm(outQ, node * 4)
            for (c in 0..2) { wp[node * 3 + c] = goreP[i * 9 + s * 3 + c]; tmpA[c] = (wp[node * 3 + c] - wp[up * 3 + c]) / scale }
            unrotate(wq, up * 4, tmpA, 0, tmpB, 0); for (c in 0..2) showT[node * 3 + c] = tmpB[c]
        }
    }

    /** Um passo da saia: o tubo de molas e a rede partem do mesmo lugar, e o resultado passa de um para o outro conforme a coxa sobe. */
    private fun clothStep(h: Float, f: Float, first: Boolean, sc: Scene, dt: Float, at: Float, hug: Float) {
        val w = netOn; val cloak = net; val both = w > 0f && w < 1f
        fun each(o: FloatArray, block: (FloatArray, Int, FloatArray, Int) -> Unit) { for ((i, ch) in cloth.withIndex()) for (n in 0..5) { block(ch.x, n, o, i * 12 + n); block(ch.v, n, o, i * 12 + 6 + n) } }
        if (both) each(clothFrom) { a, i, b, j -> b[j] = a[i] }
        if (w < 1f || cloak == null) {
            for (ch in cloth) stepChain(ch, h, f, first, sc, at)
            if (!first) for (ch in cloth) { val nx = ch.ringNext ?: continue; ring(ch, nx) }
            if (hug > 0f) drape(f, dt, hug)
        }
        if (w <= 0f || cloak == null) { netFresh = true; return }
        if (both) each(clothTube) { a, i, b, j -> b[j] = a[i]; a[i] = clothFrom[j] }
        netStep(cloak, h, f, first, sc.onSofa); netFresh = false
        if (hug > 0f && satOn < 1f) drape(f, dt, hug * (1f - satOn), over = true)
        if (both) each(clothTube) { a, i, b, j -> a[i] = b[j] + (a[i] - b[j]) * w }
    }

    /** Um passo do pano: cada gomo vai para onde o quadril e as coxas levam ele, pesa em cima delas, e a rede acerta o resto. */
    private fun netStep(cloak: CompanionLap, h: Float, f: Float, first: Boolean, onSofa: Boolean) {
        val root = iHips * 4; val g = if (first) 1f else f
        if (first) { for (c in 0..2) pp[c] = wp[iHips * 3 + c]; for (c in 0..3) pq[c] = wq[root + c] }
        else { for (c in 0..2) pp[c] = cloth[0].parentPrevP[c] + (wp[iHips * 3 + c] - cloth[0].parentPrevP[c]) * f; nlerp(cloth[0].parentPrevQ, 0, wq, root, f, pq) }
        conj(wq0, root, rq); mul(pq, 0, rq, 0, netQ, 0)
        for (side in 0..1) {
            val leg = if (side == 0) iLegL else iLegR; val knee = if (side == 0) iKneeL else iCalf
            for (c in 0..2) stepA[side][c] = if (first) thighA[side][c] else thighWas[side][c] + (thighA[side][c] - thighWas[side][c]) * g
            if (first) for (c in 0..3) armQ[c] = wq[leg * 4 + c] else nlerp(legWas[side], 0, wq, leg * 4, g, armQ)
            conj(wq0, leg * 4, rq); mul(armQ, 0, rq, 0, stepQ[side], 0)
            for (c in 0..2) tmpA[c] = (wp0[knee * 3 + c] - wp0[leg * 3 + c]) / thighL[side]; rotate(stepQ[side], 0, tmpA, 0, stepV[side], 0)
        }
        if (satOn > 0f) satGoals()
        cloak.thighs(stepA, stepV, thighL, raisedL, raisedR)
        if (onSofa) { cloak.seat = SEAT; cloak.seatFront = SEAT_FRONT; cloak.seatBack = SEAT_BACK; cloak.seatSide = SEAT_SIDE } else { cloak.seat = -9f; cloak.seatSide = 9f; cloak.seatBack = -9f }
        for ((i, ch) in cloth.withIndex()) {
            for (c in 0..2) tmpA[c] = restT[ch.nodes[0] * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); for (c in 0..2) { cloak.root[i * 3 + c] = pp[c] + tmpB[c]; if (rootUp.isNotEmpty()) rootUp[i * 3 + c] = if (satOn > 0f) (satAt[i * 9 + c] - cloak.root[i * 3 + c]) * satOn else 0f }
            val w = ch.side; val up = raisedL * w + raisedR * (1 - w); val follow = 1f - (0.22f * (1f - up) + up * (1f - ch.front))
            for (s in 0..1) {
                val n = ch.nodes[s + 1] * 3; val o = s * 3; val at = i * 6 + o
                for (c in 0..2) tmpA[c] = wp0[n + c] - wp0[iHips * 3 + c]; rotate(netQ, 0, tmpA, 0, tmpB, 0); for (c in 0..2) goal[c] = (pp[c] + tmpB[c]) * (1f - follow)
                for (side in 0..1) {
                    val m = follow * (if (side == 0) w else 1f - w); val leg = (if (side == 0) iLegL else iLegR) * 3
                    for (c in 0..2) tmpA[c] = wp0[n + c] - wp0[leg + c]; rotate(stepQ[side], 0, tmpA, 0, tmpB, 0); for (c in 0..2) goal[c] += (stepA[side][c] + tmpB[c]) * m
                }
                if (satOn > 0f) for (c in 0..2) goal[c] += (satAt[i * 9 + o + 3 + c] - goal[c]) * satOn
                if (first) { for (c in 0..2) { cloak.x[at + c] = goal[c]; ch.v[o + c] = 0f; netGoal[at + c] = goal[c] }; continue }
                if (netFresh) for (c in 0..2) netGoal[at + c] = goal[c] - ch.v[o + c] * h
                val k = (if (s == 0) ch.kind.hz else ch.kind.hzTip) * TAU; val d = 2f * NET_DAMP * k
                for (c in 0..2) {
                    val gv = (goal[c] - netGoal[at + c]) / h; netGoal[at + c] = goal[c]
                    ch.v[o + c] += (k * k * (goal[c] - ch.x[o + c]) - d * (ch.v[o + c] - gv * NET_CARRY) - (if (c == 1) NET_WEIGHT * up * (1f - satOn) else 0f)) * h
                    cloak.x[at + c] = ch.x[o + c] + ch.v[o + c] * h
                }
            }
        }
        if (satOn > 0f) for (i in 0 until cloak.k * 6) ahead[i] = cloak.x[i]
        if (satOn < 1f) cloak.settle(if (first) 160 else NET_TURNS)
        //sentada, o pano só balança um pouquinho em volta do lugar dele, e nunca para dentro dela
        if (satOn > 0f) for (i in cloth.indices) for (s in 0..1) {
            val at = i * 6 + s * 3; val to = i * 9 + s * 3 + 3; gore(satAt, i, s, goreF, 0)
            for (c in 0..2) tmpA[c] = ahead[at + c] - satAt[to + c]
            val deep = tmpA[0] * goreF[6] + tmpA[1] * goreF[7] + tmpA[2] * goreF[8]; if (deep < -SAT_IN) for (c in 0..2) tmpA[c] -= goreF[6 + c] * (deep + SAT_IN)
            val far = len(tmpA); val most = if (s == 0) SAT_MID else SAT_TIP; if (far > most) for (c in 0..2) tmpA[c] *= most / far
            for (c in 0..2) cloak.x[at + c] += (satAt[to + c] + tmpA[c] - cloak.x[at + c]) * satOn
        }
        for ((i, ch) in cloth.withIndex()) for (n in 0..5) {
            val to = cloak.x[i * 6 + n]; if (!first) ch.v[n] = ((to - ch.x[n]) / h).coerceIn(-2.6f, 2.6f) * 0.96f
            ch.x[n] = to; if (first) ch.v[n] = 0f
        }
    }

    /** a que distância do eixo do quadril o pano da saia está na direção e na altura de [p] (espaço do quadril); null = abaixo da barra */
    private fun ringAt(p: FloatArray): Float? {
        val k = cloth.size; if (k == 0) return null
        val u = angle(p[0], p[2]) / TAU * k; val a = u.toInt() % k; val b = (a + 1) % k; val t = u - u.toInt(); val ia = a * 3; val ib = b * 3
        fun yy(n: Int) = clothY[ia + n] * (1 - t) + clothY[ib + n] * t
        fun rr(n: Int) = clothR[ia + n] * (1 - t) + clothR[ib + n] * t
        if (p[1] < yy(2) - 0.012f) return null
        val s = if (p[1] > yy(1)) 0 else 1; val top = yy(s); val low = yy(s + 1); if (top - low < 0.02f) return null
        val v = ((top - p[1]) / (top - low)).coerceIn(0f, 1f); return rr(s) * (1 - v) + rr(s + 1) * v
    }

    /** as abas do cinto, as compridas antes das curtas */
    private var flaps: Array<Chain> = emptyArray()
    private val tailHi = FloatArray(3); private val tailLo = FloatArray(3)

    /** a que distância do eixo do quadril a aba comprida [u] está na altura [y]; [node] dá cada ponto dela no espaço do quadril. null = ela não chega nessa altura */
    private inline fun tailAt(u: Chain, y: Float, node: (Int, FloatArray) -> Unit): Float? {
        node(0, tailHi)
        for (n in 1..u.n) {
            node(n, tailLo)
            if (y >= tailLo[1] && y <= tailHi[1] && tailHi[1] - tailLo[1] > 1e-3f) {
                val t = (tailHi[1] - y) / (tailHi[1] - tailLo[1]); val x = tailHi[0] + (tailLo[0] - tailHi[0]) * t; val z = tailHi[2] + (tailLo[2] - tailHi[2]) * t
                return sqrt(x * x + z * z)
            }
            tailLo.copyInto(tailHi)
        }
        return null
    }

    /** a aba fica por fora do que está embaixo dela (a saia, e para as curtas também a comprida): onde entraria, sai e perde a velocidade com que entrava */
    private fun keepOver(ch: Chain, s: Int) {
        if (ch.above[s] < 0f && ch.onTail[s] < 0f) return
        val o = s * 3; for (c in 0..2) tmpA[c] = ch.x[o + c] - wp[iHips * 3 + c]
        unrotate(hipQ, 0, tmpA, 0, tmpC, 0)
        val r = sqrt(tmpC[0] * tmpC[0] + tmpC[2] * tmpC[2]); if (r < 1e-3f) return
        var need = 0f
        if (ch.above[s] >= 0f) ringAt(tmpC)?.let { need = it + min(ch.above[s], 0.02f) * 0.85f - r }
        if (ch.onTail[s] >= 0f) ch.under?.let { u ->
            tailAt(u, tmpC[1]) { n, to ->
                if (n > 0) for (c in 0..2) tmpA[c] = u.x[(n - 1) * 3 + c] - wp[iHips * 3 + c]
                else { for (c in 0..2) tmpB[c] = restT[u.nodes[0] * 3 + c] * scale; rotate(wq, iHips * 4, tmpB, 0, tmpA, 0) }
                unrotate(hipQ, 0, tmpA, 0, to, 0)
            }?.let { val keep = ch.onTail[s] * 0.8f; need = max(need, it + keep + (min(keep, FLAP_THIN) - keep) * ease(ch.press[s] / 0.012f) - r) }
        }
        if (need <= 0f) return
        tmpA[0] = tmpC[0] / r; tmpA[1] = 0f; tmpA[2] = tmpC[2] / r; rotate(hipQ, 0, tmpA, 0, tmpB, 0); val m = min(need, 0.04f) * 0.6f
        var into = 0f; for (c in 0..2) { ch.x[o + c] += tmpB[c] * m; into += ch.v[o + c] * tmpB[c] }
        if (into < 0f) for (c in 0..2) ch.v[o + c] -= tmpB[c] * into * 0.6f
    }

    // ---------------- as abas e as pernas ----------------
    private val limbs = arrayOf("LeftUpLeg" to "LeftLeg", "RightUpLeg" to "RightLeg", "LeftLeg" to "LeftFoot", "RightLeg" to "RightFoot").map { (a, b) -> intArrayOf(index(a) * 3, index(b) * 3) }
    /** quanto o quadril girou desde o repouso, e a largura de uma aba com esse giro */
    private val turned = FloatArray(4); private val wide = FloatArray(3); private val limbOut = FloatArray(3)
    private fun hipTurn() { conj(wq0, iHips * 4, rq); mul(wq, iHips * 4, rq, 0, turned, 0) }

    /**
     * Distância do ponto [n] do pedaço (raiz em piv, ponta em [x]) até o eixo da perna [l]; limbOut = do eixo para o ponto.
     * Os pontos: o meio e a ponta do pedaço, cada um no centro e nas duas beiradas da aba. Devolve também em limbR a grossura da perna ali.
     */
    private var limbR = 0f
    private fun limbGap(l: Int, n: Int, x: FloatArray, o: Int, wd: FloatArray): Float {
        val a = limbs[l][0]; val b = limbs[l][1]; if (a < 0 || b < 0) return 9f
        val t = if (n < 3) 0.5f else 1f; val e = (n % 3 - 1).toFloat()
        var dot = 0f; var ll = 0f
        for (c in 0..2) { limbOut[c] = piv[c] + (x[o + c] - piv[c]) * t + wd[c] * e - wp[a + c]; val v = wp[b + c] - wp[a + c]; dot += limbOut[c] * v; ll += v * v }
        val u = (dot / max(1e-8f, ll)).coerceIn(0f, 1f); for (c in 0..2) limbOut[c] -= (wp[b + c] - wp[a + c]) * u
        limbR = if (l < 2) THIGH_TOP + (THIGH_KNEE - THIGH_TOP) * u else CALF_TOP + (CALF_LOW - CALF_TOP) * u
        return len(limbOut)
    }

    private val pushed = FloatArray(3)
    /**
     * A aba inteira (o meio, a ponta e as beiradas de cada pedaço) fica por fora das coxas e das canelas. Os pontos que entraram empurram
     * juntos, uma vez só: um depois do outro eles passavam do lugar, e a fita tremia sem parar em cima do colo dela.
     */
    private fun legsOut(ch: Chain, s: Int, length: Float) {
        val o = s * 3; rotate(turned, 0, ch.wideB, 0, wide, 0); pushed.fill(0f); var deep = 0f
        for (l in 0 until LIMBS) for (n in 0 until LIMB_POINTS) {
            val d = limbGap(l, n, ch.x, o, wide); val r = min(limbR, ch.clear[(s * LIMBS + l) * LIMB_POINTS + n]); if (d >= r) continue
            //sai pelo lado em que ela está no repouso (se fosse só pela posição, podia trocar de lado de uma vez)
            for (c in 0..2) old[c] = limbOut[c] / r
            for (c in 0..2) cur[c] = piv[c] + goal[c] * length
            val g = max(1e-5f, limbGap(l, n, cur, 0, wide)); for (c in 0..2) old[c] += limbOut[c] / g
            val m = max(1e-5f, len(old)); val t = if (n < 3) 0.7f else 1f
            for (c in 0..2) pushed[c] += old[c] / m * (r - d) * t; deep = max(deep, (r - d) * t)
        }
        val m = len(pushed); if (m < 1e-6f) return
        var into = 0f
        for (c in 0..2) { pushed[c] /= m; ch.x[o + c] += pushed[c] * min(deep, 0.03f) * 0.6f; into += ch.v[o + c] * pushed[c] }
        if (into < 0f) for (c in 0..2) ch.v[o + c] -= pushed[c] * into
    }

    /** abas vizinhas do mesmo lado: uma não passa para o lugar da outra */
    private fun apart(a: Chain, b: Chain) {
        for (s in 0 until min(a.n, b.n)) {
            val o = s * 3; val d = dist(a.x, o, b.x, o); val least = dist(wp0, a.nodes[s + 1] * 3, wp0, b.nodes[s + 1] * 3) * 0.8f; if (d >= least || d < 1e-5f) continue
            val g = (least - d) / d * 0.25f
            for (c in 0..2) { val e = (b.x[o + c] - a.x[o + c]) * g; a.x[o + c] -= e; b.x[o + c] += e }
        }
    }

    private fun limitLen(x: FloatArray, o: Int, L: Float) {
        for (c in 0..2) cur[c] = x[o + c] - piv[c]
        val l = max(1e-5f, len(cur)); for (c in 0..2) x[o + c] = piv[c] + cur[c] / l * L
    }

    /** o segmento vira o pai do próximo: posição e rotação dele */
    private fun advance(ch: Chain, s: Int, x: FloatArray = ch.x) {
        val node = ch.nodes[s]
        rotate(pq, 0, ch.dirP, s * 3, cdir, 0)
        for (c in 0..2) cur[c] = x[s * 3 + c] - piv[c]
        val l = max(1e-5f, len(cur)); for (c in 0..2) cur[c] /= l
        between(cdir, cur, rq)
        mul(pq, 0, restQ, node * 4, rq2, 0); mul(rq, 0, rq2, 0, pq, 0); norm(pq, 0)
        for (c in 0..2) pp[c] = piv[c]
    }

    /** gomos vizinhos da saia: nem amassam nem abrem demais */
    private fun ring(a: Chain, b: Chain) {
        for (s in 0 until min(a.n, b.n)) {
            val o = s * 3; val r = a.ringLen[s]; val d = dist(a.x, o, b.x, o); if (d < 1e-5f) continue
            val want = d.coerceIn(r * 0.72f, r * (1.22f + 0.34f * aloft)); if (want == d) continue
            val g = (d - want) / d * 0.35f
            for (c in 0..2) { val e = (b.x[o + c] - a.x[o + c]) * g; a.x[o + c] += e; b.x[o + c] -= e }
        }
    }

    // ---------------- a saia por cima do corpo ----------------
    /** os gomos da saia em volta do quadril, na ordem do ângulo; cada um para fora em (outX, outZ), no espaço do quadril em repouso */
    private var cloth: Array<Chain> = emptyArray()
    private var outX = FloatArray(0); private var outZ = FloatArray(0)
    /** para cada gomo: raiz, meio e barra como (distância do eixo do quadril, altura) */
    private var clothR = FloatArray(0); private var clothY = FloatArray(0)
    /** o corpo por baixo, no espaço do quadril: neste quadro e no anterior */
    private var skinA = FloatArray(0); private var skinB = FloatArray(0)
    /** a que distância da linha das molas o corpo pode chegar em cada ponto */
    private var skinGap = FloatArray(0)
    private val hipQ = FloatArray(4); private var clothWas = FloatArray(0)
    private val moveL = FloatArray(4); private val moveR = FloatArray(4); private val offL = FloatArray(3); private val offR = FloatArray(3)

    private fun buildDrape(sk: List<Chain>) {
        val order = sk.sortedBy { ch -> val a = angle(wp[ch.nodes[0] * 3] - wp[iHips * 3], wp[ch.nodes[0] * 3 + 2] - wp[iHips * 3 + 2]); if (a > TAU - 0.01f) 0f else a }
        val k = order.size; outX = FloatArray(k); outZ = FloatArray(k); clothR = FloatArray(k * 3); clothY = FloatArray(k * 3); clothWas = FloatArray(k * 3)
        for ((i, ch) in order.withIndex()) {
            //os gomos nascem igualmente espaçados
            outX[i] = sin(TAU * i / k); outZ[i] = cos(TAU * i / k)
            val a = angle(wp[ch.nodes[0] * 3] - wp[iHips * 3], wp[ch.nodes[0] * 3 + 2] - wp[iHips * 3 + 2])
            if (abs(sin((a - TAU * i / k) / 2f)) > 0.05f) return
        }
        val b = figure.body; val n = b.size / CompanionBody.STRIDE
        skinA = FloatArray(n * 3); skinB = FloatArray(n * 3)
        skinGap = FloatArray(n) { j -> val o = j * CompanionBody.STRIDE; b[o + 5] + min(b[o + 6] * 0.8f, CLOTH_GAP) }
        cloth = order.toTypedArray()
        for (i in 0 until k) for (s in 0..2) { val n = order[i].nodes[s] * 3; clothR[i * 3 + s] = (wp[n] - wp[iHips * 3]) * outX[i] + (wp[n + 2] - wp[iHips * 3 + 2]) * outZ[i]; clothY[i * 3 + s] = wp[n + 1] - wp[iHips * 3 + 1] }
        for (i in 0 until k) order[i].lap = i
        hipQ[3] = 1f
        goreP = FloatArray(k * 9) { wp[order[it / 9].nodes[it / 3 % 3] * 3 + it % 3] }; gore0 = FloatArray(k * 18); ahead = FloatArray(k * 6)
        netGoal = FloatArray(k * 6); clothFrom = FloatArray(k * 12); clothTube = FloatArray(k * 12)
        for (i in 0 until k) for (s in 0..1) gore(goreP, i, s, gore0, i * 18 + s * 9)
        figure.sitting?.let { (crossed, seated) -> if (crossed.at.size == k * 9) { satAt = FloatArray(k * 9); rootUp = FloatArray(k * 3); poses += Raised(crossed); poses += Raised(seated) } }
        net = CompanionLap(k, FloatArray(k * 3) { wp[order[it / 3].nodes[0] * 3 + it % 3] }, FloatArray(k * 6) { wp[order[it / 6].nodes[it / 3 % 2 + 1] * 3 + it % 3] }, THIGH)
    }
    private fun angle(x: Float, z: Float): Float { val a = atan2(x, z); return if (a < 0f) a + TAU else a }

    /** a pele por baixo da saia, no espaço do quadril (que em repouso está alinhado com o mundo) */
    private fun skinBody() {
        //o quanto cada coxa girou e andou em relação ao quadril desde o repouso
        conj(wq0, iHips * 4, rq); mul(wq, iHips * 4, rq, 0, hipQ, 0)
        for (side in 0..1) {
            val leg = if (side == 0) iLegL else iLegR; val q = if (side == 0) moveL else moveR; val off = if (side == 0) offL else offR
            conj(wq0, leg * 4, rq); mul(wq, leg * 4, rq, 0, rq2, 0); conj(hipQ, 0, rq); mul(rq, 0, rq2, 0, q, 0)
            for (c in 0..2) tmpA[c] = wp[leg * 3 + c] - wp[iHips * 3 + c]
            unrotate(hipQ, 0, tmpA, 0, off, 0)
        }
        pose(figure.body, CompanionBody.STRIDE, skinB)
    }
    private fun pose(b: FloatArray, stride: Int, to: FloatArray) {
        for (j in 0 until to.size / 3) {
            val o = j * stride; val l = b[o + 3]; val r = b[o + 4]; val h = 1f - l - r
            for (c in 0..2) to[j * 3 + c] = (b[o + c] - wp0[iHips * 3 + c]) * h
            for (c in 0..2) tmpA[c] = b[o + c] - wp0[iLegL * 3 + c]
            rotate(moveL, 0, tmpA, 0, tmpB, 0); for (c in 0..2) to[j * 3 + c] += (tmpB[c] + offL[c]) * l
            for (c in 0..2) tmpA[c] = b[o + c] - wp0[iLegR * 3 + c]
            rotate(moveR, 0, tmpA, 0, tmpB, 0); for (c in 0..2) to[j * 3 + c] += (tmpB[c] + offR[c]) * r
        }
    }

    /**
     * O pano é um tubo em volta do quadril: onde a pele passaria por ele, os dois gomos vizinhos cedem para fora, cada um conforme a distância,
     * e perdem a velocidade com que entravam. O que sobra do movimento desliza por cima do corpo.
     */
    private fun drape(f: Float, dt: Float, much: Float = 1f, over: Boolean = false) {
        if (cloth.isEmpty()) return
        val k = cloth.size; val was = cloth[0].parentPrevP
        //o quadril neste passo
        nlerp(cloth[0].parentPrevQ, 0, wq, iHips * 4, f, pq); conj(wq0, iHips * 4, rq); mul(pq, 0, rq, 0, hipQ, 0)
        for (c in 0..2) pp[c] = was[c] + (wp[iHips * 3 + c] - was[c]) * f
        for (i in 0 until k) {
            val ch = cloth[i]
            for (c in 0..2) tmpA[c] = restT[ch.nodes[0] * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); unrotate(hipQ, 0, tmpB, 0, tmpC, 0); clothR[i * 3] = tmpC[0] * outX[i] + tmpC[2] * outZ[i]; clothY[i * 3] = tmpC[1]
            for (s in 0..1) {
                for (c in 0..2) tmpA[c] = ch.x[s * 3 + c] - pp[c]
                unrotate(hipQ, 0, tmpA, 0, tmpC, 0); clothR[i * 3 + s + 1] = tmpC[0] * outX[i] + tmpC[2] * outZ[i]; clothY[i * 3 + s + 1] = tmpC[1]
            }
        }
        clothR.copyInto(clothWas)
        for (j in skinGap.indices) {
            val o = j * 3
            val x = skinA[o] + (skinB[o] - skinA[o]) * f; val y = skinA[o + 1] + (skinB[o + 1] - skinA[o + 1]) * f; val z = skinA[o + 2] + (skinB[o + 2] - skinA[o + 2]) * f
            val u = angle(x, z) / TAU * k; val a = u.toInt() % k; val b = (a + 1) % k; val t = u - u.toInt(); val ia = a * 3; val ib = b * 3
            fun yy(n: Int) = clothY[ia + n] * (1 - t) + clothY[ib + n] * t
            fun rr(n: Int) = clothR[ia + n] * (1 - t) + clothR[ib + n] * t
            val s = if (y > yy(1)) 0 else 1; val top = yy(s); val low = yy(s + 1)
            if (y > top || y < low - 0.004f || top - low < 1e-4f) continue
            val v = ((top - y) / (top - low)).coerceIn(0f, 1f)
            val need = sqrt(x * x + z * z) + skinGap[j] - (rr(s) * (1 - v) + rr(s + 1) * v)
            if (need <= 0f) continue
            //a raiz (no cinto) não se mexe: quem cede é o meio e a barra
            val wu = if (s == 0) 0f else 1 - v; val wd = v
            val sum = (wu * wu + wd * wd) * ((1 - t) * (1 - t) + t * t); val m = min(need, 0.05f) / max(sum, 0.22f)
            if (s == 1) { clothR[ia + 1] += m * wu * (1 - t); clothR[ib + 1] += m * wu * t }
            clothR[ia + s + 1] += m * wd * (1 - t); clothR[ib + s + 1] += m * wd * t
        }
        for (i in 0 until k) {
            val ch = cloth[i]; var moved = false
            //por cima de uma coxa erguida o pano não está mais em volta do quadril: ali quem cuida é a rede ([CompanionLap]); atrás, continua aqui
            val own = if (!over) much else much * (1f - ease((raisedL * ch.side + raisedR * (1f - ch.side)) * 3f) * min(1f, ch.front * 1.6f)); if (own <= 0f) continue
            for (s in 0..1) {
                val push = (clothR[i * 3 + s + 1] - clothWas[i * 3 + s + 1]) * own; if (push <= 1e-6f) continue
                moved = true; tmpA[0] = outX[i]; tmpA[1] = 0f; tmpA[2] = outZ[i]; rotate(hipQ, 0, tmpA, 0, tmpB, 0)
                var into = 0f
                for (c in 0..2) { ch.x[s * 3 + c] += tmpB[c] * push; into += (ch.v[s * 3 + c] - (wp[iHips * 3 + c] - was[c]) / dt) * tmpB[c] }
                if (into < 0f) for (c in 0..2) ch.v[s * 3 + c] -= tmpB[c] * into
            }
            if (!moved) continue
            //o pano não estica: cada pedaço volta ao comprimento dele
            for (c in 0..2) tmpA[c] = restT[ch.nodes[0] * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); for (c in 0..2) piv[c] = pp[c] + tmpB[c]
            limitLen(ch.x, 0, ch.len[0]); for (c in 0..2) piv[c] = ch.x[c]; limitLen(ch.x, 3, ch.len[1])
        }
    }

    /** por quanto tempo (s) a poltrona ainda segura as abas: o tempo todo sentada, e enquanto ela se levanta e sai */
    private var chair = 0f
    /** assento, almofada e braços da poltrona: o tecido deita em cima ou encosta, em vez de atravessar */
    private fun sofa(p: FloatArray, o: Int): Boolean {
        val x = abs(p[o]); if (x > 0.34f || p[o + 2] > SEAT_FRONT || p[o + 2] < -0.30f) return false
        var hit = false
        if (x > SEAT_SIDE && p[o + 1] < 0.55f && p[o + 2] < 0.11f) { val n = SEAT_SIDE - x; p[o] += (if (p[o] < 0f) -n else n) * 0.35f; hit = true }
        if (p[o + 1] < SEAT && p[o + 2] > SEAT_BACK) { p[o + 1] += (SEAT - p[o + 1]) * 0.5f; hit = true }
        if (p[o + 2] < SEAT_BACK && x < 0.17f && p[o + 1] < 0.60f) { p[o + 2] += (SEAT_BACK - p[o + 2]) * 0.35f; hit = true }
        return hit
    }

    private fun writeChain(ch: Chain) {
        val root = parent[ch.nodes[0]]
        for (c in 0..2) pp[c] = wp[root * 3 + c]; for (c in 0..3) pq[c] = wq[root * 4 + c]
        for (s in 0 until ch.n) {
            val node = ch.nodes[s]
            for (c in 0..2) tmpA[c] = restT[node * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); for (c in 0..2) piv[c] = pp[c] + tmpB[c]
            conj(pq, 0, yawQ)
            advance(ch, s, ch.seen)
            mul(yawQ, 0, pq, 0, outQ, node * 4); norm(outQ, node * 4)
            for (c in 0..2) wp[node * 3 + c] = pp[c]; for (c in 0..3) wq[node * 4 + c] = pq[c]
        }
    }

    init {
        for (i in 0 until count) {
            val m = rest[i]
            for (c in 0..2) { restT[i * 3 + c] = m[12 + c]; restS[i * 3 + c] = colLen(m, c) }
            quatFrom(m, restQ, i * 4)
        }
        restQ.copyInto(inQ); restT.copyInto(inT); restQ.copyInto(outQ); restQ.copyInto(showQ); restT.copyInto(showT)
        forward(baseRest)
        buildSprings()
        buildChains()
    }

    companion object {
        private const val TAU = 6.2831855f
        /** colisões e limites empurram aos poucos (sem tranco): fração por passo */
        private const val SOFT = 0.28f
        /** folga entre o centro da mão e a fita (meia mão + meia fita) */
        private val HAND_FINGERS = arrayOf("Fingers", "Index", "Ring", "Pinky", "Thumb")
        private const val HAND_POINTS = 2 + 5 * 3
        /** do meio da fita até a face dela, a folha curta amassada em cima da comprida, e a meia largura de cada uma */
        private const val CLOTH_FACE = 0.007f
        private const val FLAP_THIN = 0.012f
        private const val FIN_HALF = 0.036f
        private const val TAIL_HALF = 0.034f
        /** o cabelo no chão: até onde cada pedaço se afasta da cabeça (radianos, da raiz para a ponta), quanto ele acompanha ela e quanto freia a mais */
        private val CALM_SPAN = floatArrayOf(0.16f, 0.27f, 0.38f)
        private const val CALM_CARRY = 0.88f
        private const val CALM_DAMP = 0.34f
        /** mechas da frente no pulo: quanto elas abrem para o lado e a que distância do meio do rosto (metros) elas ficam */
        private const val ASIDE_PULL = 0.52f
        private const val ASIDE_AIR = 0.085f
        private const val DEG = 0.017453292f
        /** o pano para a esta distância da pele (a grossura dele mais uma folguinha) */
        private const val CLOTH_GAP = 0.010f
        /** grossura das coxas com a folga do pano, no quadril e no joelho; pontos testados em cada pedaço da saia (de lado e para baixo) */
        private const val THIGH_TOP = 0.082f
        private const val THIGH_KNEE = 0.056f
        /** a coxa de verdade, do quadril ao joelho, com a barra da meia e a fivela */
        private val THIGH = floatArrayOf(0.078f, 0.080f, 0.079f, 0.088f, 0.090f, 0.081f, 0.072f, 0.061f, 0.056f, 0.054f, 0.056f)
        /** o pano em cima das pernas: quanto ele freia, quanto acompanha o corpo, o peso dele e quantas vezes a rede é acertada por passo */
        private const val NET_DAMP = 0.62f
        /** ...e sentada: quanto o meio e a ponta de cada gomo podem balançar, e quanto podem entrar (metros) */
        private const val SAT_MID = 0.006f
        private const val SAT_TIP = 0.016f
        private const val SAT_IN = 0.001f
        private const val NET_CARRY = 0.70f
        private const val NET_WEIGHT = 5f
        private const val NET_TURNS = 10
        /** grossura das canelas, no joelho e no tornozelo; a meia largura das abas; quantas pernas e pontos são testados em cada pedaço delas */
        private const val CALF_TOP = 0.058f
        private const val CALF_LOW = 0.048f
        private const val FLAP_HALF = 0.032f
        private const val LIMBS = 4
        private const val LIMB_POINTS = 6
        /** a poltrona, medida no modelo dela: altura do assento com o tecido em cima, a beirada da frente, a almofada das costas e os braços */
        private const val SEAT = 0.447f
        private const val SEAT_FRONT = 0.21f
        private const val SEAT_BACK = -0.085f
        private const val SEAT_SIDE = 0.258f
        private const val CHAIR_TIME = 1.1f
        /** parte de trás da saia no pulo: quanto ela abre solta no ar, quanto o vento da queda abre a mais e até que ângulo (radianos) */
        private const val OPEN_FLOAT = 0.95f
        private const val OPEN_FALL = 0.50f
        private const val OPEN_MAX = 0.92f
        /** distância entre os ossos quando a canela de cima encosta na coxa e na canela de baixo (medida na malha dela) */
        private const val TOUCH_THIGH = 0.1150f
        private const val TOUCH_CALF = 0.1150f
        /** quanto o contato entre as pernas cede antes de ficar firme */
        private const val SQUEEZE = 0.0016f
        private val SIDES = arrayOf("Left", "Right")
        /** a mão a menos de tanto do corpo (metros) está encostada nele; daí até a outra distância ela vai se soltando. E a folga que sempre sobra */
        private const val HOLD_NEAR = 0.008f
        private const val HOLD_FAR = 0.045f
        private const val HAND_AIR = 0.0008f
        /** o dedo no menu: para que lado os dedos dobram, quanto o indicador dobra, o polegar encostado nos outros e a ponta no último osso */
        private const val CURL_X = 0.608f
        private const val CURL_Z = 0.794f
        private const val INDEX_1 = 0.10f
        private const val INDEX_2 = 0.24f
        private val THUMB = floatArrayOf(0.373f, 0.274f, -0.487f)
        private val TIP_L = floatArrayOf(0.0044f, 0.0287f, -0.0016f)
        /** até onde o braço estica (1 = todo), e entre que profundidades a ponta do dedo pode ficar em relação ao ombro */
        private const val REACHED = 0.94f
        private const val SOFT_FROM = 0.86f
        private const val FRONT = 0.165f
        private const val BACK = 0.02f
        private const val FAR = 0.40f
        /** com o dedo no menu, o cotovelo fica para baixo e para trás */
        private val POLE = floatArrayOf(-0.05f, -0.55f, -0.83f)
        private fun bendQ(angle: Float, o: FloatArray) { val a = angle * 0.5f; val s = sin(a); o[0] = CURL_X * s; o[1] = 0f; o[2] = -CURL_Z * s; o[3] = cos(a) }
        /** pedaços de cada mão (punho, palma, dedos) e a meia grossura de cada um */
        private const val PADS = 3
        private val PAD_R = floatArrayOf(0.027f, 0.015f, 0.011f)

        private fun sq(x: Float) = x * x
        private fun len(v: FloatArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        /** direção de a × b em [o] (já com tamanho 1); devolve o tamanho que tinha */
        private fun cross(a: FloatArray, b: FloatArray, o: FloatArray): Float {
            val x = a[1] * b[2] - a[2] * b[1]; val y = a[2] * b[0] - a[0] * b[2]; val z = a[0] * b[1] - a[1] * b[0]
            val l = sqrt(x * x + y * y + z * z); val k = if (l < 1e-9f) 0f else 1f / l
            o[0] = x * k; o[1] = y * k; o[2] = z * k; return l
        }
        private fun dist(a: FloatArray, i: Int, b: FloatArray, j: Int) = sqrt(sq(a[i] - b[j]) + sq(a[i + 1] - b[j + 1]) + sq(a[i + 2] - b[j + 2]))
        private fun colLen(m: FloatArray, c: Int) = sqrt(m[c * 4] * m[c * 4] + m[c * 4 + 1] * m[c * 4 + 1] + m[c * 4 + 2] * m[c * 4 + 2]).coerceAtLeast(1e-9f)

        fun mul(a: FloatArray, i: Int, b: FloatArray, j: Int, o: FloatArray, k: Int) {
            val ax = a[i]; val ay = a[i + 1]; val az = a[i + 2]; val aw = a[i + 3]
            val bx = b[j]; val by = b[j + 1]; val bz = b[j + 2]; val bw = b[j + 3]
            o[k] = aw * bx + ax * bw + ay * bz - az * by
            o[k + 1] = aw * by - ax * bz + ay * bw + az * bx
            o[k + 2] = aw * bz + ax * by - ay * bx + az * bw
            o[k + 3] = aw * bw - ax * bx - ay * by - az * bz
        }
        private fun conj(a: FloatArray, i: Int, o: FloatArray) { o[0] = -a[i]; o[1] = -a[i + 1]; o[2] = -a[i + 2]; o[3] = a[i + 3] }
        private fun norm(q: FloatArray, i: Int) {
            val n = sqrt(q[i] * q[i] + q[i + 1] * q[i + 1] + q[i + 2] * q[i + 2] + q[i + 3] * q[i + 3]).coerceAtLeast(1e-9f)
            for (c in 0..3) q[i + c] /= n
        }
        private fun rotate(q: FloatArray, i: Int, v: FloatArray, j: Int, o: FloatArray, k: Int) = rot(q[i], q[i + 1], q[i + 2], q[i + 3], v, j, o, k)
        private fun unrotate(q: FloatArray, i: Int, v: FloatArray, j: Int, o: FloatArray, k: Int) = rot(-q[i], -q[i + 1], -q[i + 2], q[i + 3], v, j, o, k)
        private fun rot(x: Float, y: Float, z: Float, w: Float, v: FloatArray, j: Int, o: FloatArray, k: Int) {
            val vx = v[j]; val vy = v[j + 1]; val vz = v[j + 2]
            val tx = 2 * (y * vz - z * vy); val ty = 2 * (z * vx - x * vz); val tz = 2 * (x * vy - y * vx)
            o[k] = vx + w * tx + y * tz - z * ty; o[k + 1] = vy + w * ty + z * tx - x * tz; o[k + 2] = vz + w * tz + x * ty - y * tx
        }
        /** vetor de rotação de a·b⁻¹ (o caminho mais curto) */
        private fun diff(a: FloatArray, i: Int, b: FloatArray, j: Int, o: FloatArray) {
            val bx = -b[j]; val by = -b[j + 1]; val bz = -b[j + 2]; val bw = b[j + 3]
            val ax = a[i]; val ay = a[i + 1]; val az = a[i + 2]; val aw = a[i + 3]
            var x = aw * bx + ax * bw + ay * bz - az * by; var y = aw * by - ax * bz + ay * bw + az * bx
            var z = aw * bz + ax * by - ay * bx + az * bw; var w = aw * bw - ax * bx - ay * by - az * bz
            if (w < 0f) { x = -x; y = -y; z = -z; w = -w }
            val s = sqrt(x * x + y * y + z * z)
            val k = if (s < 1e-6f) 2f else 2f * atan2(s, w) / s
            o[0] = x * k; o[1] = y * k; o[2] = z * k
        }
        private fun fromRotVec(v: FloatArray, o: FloatArray) {
            val a = len(v)
            if (a < 1e-7f) { o[0] = v[0] * .5f; o[1] = v[1] * .5f; o[2] = v[2] * .5f; o[3] = 1f; return }
            val s = sin(a * .5f) / a; o[0] = v[0] * s; o[1] = v[1] * s; o[2] = v[2] * s; o[3] = cos(a * .5f)
        }
        private fun nlerp(a: FloatArray, i: Int, b: FloatArray, j: Int, t: Float, o: FloatArray) {
            val d = a[i] * b[j] + a[i + 1] * b[j + 1] + a[i + 2] * b[j + 2] + a[i + 3] * b[j + 3]; val s = if (d < 0f) -1f else 1f
            for (c in 0..3) o[c] = a[i + c] * (1 - t) + b[j + c] * s * t
            norm(o, 0)
        }
        /** 0 a 1, saindo e chegando macio */
        private fun ease(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
        /** menor rotação que leva a direção a até b */
        private fun between(a: FloatArray, b: FloatArray, o: FloatArray) {
            val d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
            if (d < -0.9999f) { o[0] = 1f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return }
            o[0] = a[1] * b[2] - a[2] * b[1]; o[1] = a[2] * b[0] - a[0] * b[2]; o[2] = a[0] * b[1] - a[1] * b[0]; o[3] = 1f + d
            norm(o, 0)
        }
        /** quaternion da rotação de uma matriz coluna-maior (sem a escala) */
        private fun quatFrom(m: FloatArray, o: FloatArray, k: Int) {
            val a = colLen(m, 0); val b = colLen(m, 1); val c = colLen(m, 2)
            val m00 = m[0] / a; val m10 = m[1] / a; val m20 = m[2] / a
            val m01 = m[4] / b; val m11 = m[5] / b; val m21 = m[6] / b
            val m02 = m[8] / c; val m12 = m[9] / c; val m22 = m[10] / c
            val tr = m00 + m11 + m22
            if (tr > 0f) { val r = sqrt(tr + 1f) * 2f; o[k] = (m21 - m12) / r; o[k + 1] = (m02 - m20) / r; o[k + 2] = (m10 - m01) / r; o[k + 3] = .25f * r }
            else if (m00 > m11 && m00 > m22) { val r = sqrt(1f + m00 - m11 - m22) * 2f; o[k] = .25f * r; o[k + 1] = (m01 + m10) / r; o[k + 2] = (m02 + m20) / r; o[k + 3] = (m21 - m12) / r }
            else if (m11 > m22) { val r = sqrt(1f + m11 - m00 - m22) * 2f; o[k] = (m01 + m10) / r; o[k + 1] = .25f * r; o[k + 2] = (m12 + m21) / r; o[k + 3] = (m02 - m20) / r }
            else { val r = sqrt(1f + m22 - m00 - m11) * 2f; o[k] = (m02 + m20) / r; o[k + 1] = (m12 + m21) / r; o[k + 2] = .25f * r; o[k + 3] = (m10 - m01) / r }
            norm(o, k)
        }
    }
}
