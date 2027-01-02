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

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A saia com as duas coxas no alto, sentada na poltrona: o cinto some dentro da dobra do quadril, e não existe rede que resolva isso sozinha,
 * então essas poses são desenhadas em cima do corpo dela. [at] = raiz, meio e ponta de cada gomo, em metros, no espaço do quadril; [left] e
 * [right] = o giro de cada coxa nessa pose; [share] = quanto cada coxa (esquerda, direita) leva o gomo junto quando se mexe.
 */
internal class RaisedSkirt(val at: FloatArray, val left: FloatArray, val right: FloatArray, val share: FloatArray) {
    companion object {
        /** a Hyoka principal (v1.7) sentada de pernas cruzadas */
        val CROSSED = RaisedSkirt(
            floatArrayOf(
                0.0000f, 0.0660f, 0.0940f, 0.0075f, 0.1339f, 0.1241f, 0.0060f, 0.1880f, 0.1860f,
                0.0530f, 0.0450f, 0.0930f, 0.0702f, 0.1000f, 0.1406f, 0.0780f, 0.1440f, 0.2060f,
                0.1028f, 0.0246f, 0.0593f, 0.1129f, 0.0453f, 0.1374f, 0.1220f, 0.0640f, 0.2080f,
                0.1248f, 0.0246f, 0.0000f, 0.1487f, 0.0110f, 0.0830f, 0.1680f, 0.0000f, 0.1500f,
                0.1049f, 0.0246f, -0.0606f, 0.1552f, -0.0071f, 0.0035f, 0.2010f, -0.0360f, 0.0620f,
                0.0556f, 0.0246f, -0.0962f, 0.1190f, -0.0117f, -0.0640f, 0.1860f, -0.0500f, -0.0300f,
                0.0000f, 0.0246f, -0.1038f, 0.0000f, -0.0484f, -0.1250f, 0.0000f, -0.1300f, -0.1426f,
                -0.0542f, 0.0246f, -0.0938f, -0.1241f, -0.0055f, -0.0885f, -0.1680f, -0.0520f, -0.0400f,
                -0.1010f, 0.0246f, -0.0583f, -0.1474f, -0.0143f, -0.0050f, -0.1900f, -0.0500f, 0.0440f,
                -0.1189f, 0.0246f, -0.0000f, -0.1375f, -0.0031f, 0.0744f, -0.1530f, -0.0260f, 0.1360f,
                -0.0990f, 0.0400f, 0.0620f, -0.1304f, 0.0640f, 0.1283f, -0.1160f, 0.0560f, 0.1960f,
                -0.0500f, 0.0620f, 0.0900f, -0.0754f, 0.1297f, 0.1139f, -0.0780f, 0.1500f, 0.1900f
            ),
            floatArrayOf(-0.6729f, -0.0418f, -0.0060f, 0.7385f), floatArrayOf(-0.8333f, 0.0796f, 0.2381f, 0.4926f),
            floatArrayOf(0.1000f, 0.9000f, 0.5000f, 0.5000f, 0.9000f, 0.0000f, 0.5000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.4000f, 0.0000f, 0.8000f, 0.0000f, 1.0000f)
        )
        /** ...e com as duas coxas deitadas, lado a lado, antes de se levantar */
        val SEATED = RaisedSkirt(
            floatArrayOf(
                0.0000f, 0.0340f, 0.0970f, 0.0000f, 0.0790f, 0.1565f, 0.0000f, 0.0580f, 0.2360f,
                0.0510f, 0.0340f, 0.0910f, 0.0650f, 0.0786f, 0.1493f, 0.0760f, 0.0620f, 0.2260f,
                0.1028f, 0.0246f, 0.0593f, 0.1318f, 0.0534f, 0.1242f, 0.1360f, 0.0400f, 0.1920f,
                0.1248f, 0.0246f, 0.0000f, 0.1498f, 0.0066f, 0.0763f, 0.1700f, -0.0080f, 0.1380f,
                0.1049f, 0.0246f, -0.0606f, 0.1595f, -0.0049f, -0.0147f, 0.1780f, -0.0500f, 0.0360f,
                0.0556f, 0.0246f, -0.0962f, 0.1262f, -0.0024f, -0.1051f, 0.1500f, -0.0560f, -0.0500f,
                0.0000f, 0.0246f, -0.1038f, 0.0000f, -0.0484f, -0.1250f, 0.0000f, -0.1300f, -0.1426f,
                -0.0542f, 0.0246f, -0.0938f, -0.1250f, -0.0020f, -0.1038f, -0.1500f, -0.0560f, -0.0500f,
                -0.1010f, 0.0246f, -0.0583f, -0.1569f, -0.0044f, -0.0140f, -0.1780f, -0.0500f, 0.0360f,
                -0.1189f, 0.0246f, -0.0000f, -0.1468f, 0.0068f, 0.0755f, -0.1700f, -0.0080f, 0.1380f,
                -0.0981f, 0.0246f, 0.0566f, -0.1272f, 0.0496f, 0.1236f, -0.1360f, 0.0400f, 0.1920f,
                -0.0510f, 0.0340f, 0.0910f, -0.0653f, 0.0799f, 0.1500f, -0.0760f, 0.0620f, 0.2260f
            ),
            floatArrayOf(-0.6668f, -0.0528f, 0.0369f, 0.7424f), floatArrayOf(-0.6816f, 0.0409f, -0.0494f, 0.7289f),
            floatArrayOf(0.5000f, 0.5000f, 1.0000f, 0.0000f, 0.9000f, 0.0000f, 0.5000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.0000f, 0.5000f, 0.0000f, 0.9000f, 0.0000f, 1.0000f)
        )
    }
}

/**
 * A saia quando as coxas se levantam: se levantando da poltrona ou sacudindo o pé. Um tubo de molas em volta do
 * quadril não serve para isso (ele abre como um guarda-chuva e a barra estica), então aqui ela é um pano: uma rede presa no cinto, com o
 * meio e a barra de cada gomo, que não estica, não entra nas coxas nem na poltrona e se dobra onde sobra tecido ([settle]).
 *
 * [k] gomos em volta; cada um tem a raiz (presa), o meio e a ponta. Medidas em metros, no mundo.
 */
internal class CompanionLap(val k: Int, rootRest: FloatArray, xRest: FloatArray, private val thick: FloatArray) {
    /** a raiz de cada gomo neste passo, e o meio e a ponta (x, y, z de cada um) */
    val root = FloatArray(k * 3)
    val x = FloatArray(k * 6)
    private val down = FloatArray(k * 2)
    /** a distância entre gomos vizinhos e as diagonais, em repouso */
    private val side = FloatArray(k * 2); private val cross = FloatArray(k * 2)

    /** as coxas (e o vão entre elas, quando as duas estão levantadas): começo, direção, comprimento e o quanto cada uma vale */
    private val a = FloatArray(LIMBS * 3); private val v = FloatArray(LIMBS * 3); private val l = FloatArray(LIMBS); private val fat = FloatArray(LIMBS); private val crease = FloatArray(LIMBS)
    private var limbs = 2
    /** o quadril, de uma junta à outra */
    private val pelvis = FloatArray(6)
    /** a altura do assento (bem baixa = em pé, sem poltrona) */
    var seat = -9f; var seatFront = 0f; var seatBack = -9f; var seatSide = 9f

    init {
        for (i in 0 until k) {
            val n = (i + 1) % k
            down[i * 2] = gap(rootRest, i * 3, xRest, i * 6); down[i * 2 + 1] = gap(xRest, i * 6, xRest, i * 6 + 3)
            for (s in 0..1) side[i * 2 + s] = gap(xRest, i * 6 + s * 3, xRest, n * 6 + s * 3)
            cross[i * 2] = gap(xRest, i * 6, xRest, n * 6 + 3); cross[i * 2 + 1] = gap(xRest, i * 6 + 3, xRest, n * 6)
        }
    }

    /** As coxas deste passo: [at] e [dir] de cada uma (esquerda, direita), o comprimento e quanto cada uma está levantada (0 a 1). */
    fun thighs(at: Array<FloatArray>, dir: Array<FloatArray>, length: FloatArray, raisedL: Float, raisedR: Float) {
        for (n in 0..1) { for (c in 0..2) { a[n * 3 + c] = at[n][c]; v[n * 3 + c] = dir[n][c]; pelvis[n * 3 + c] = at[n][c] }; l[n] = length[n]; fat[n] = 1f; crease[n] = if (n == 0) raisedL else raisedR }
        //com as duas coxas no alto o pano passa de uma para a outra: o vão entre elas também segura
        val both = min(raisedL, raisedR); limbs = if (both > 0.05f) LIMBS else 2
        for (n in 2 until limbs) {
            val t = (n - 1) / 3f; val o = n * 3
            for (c in 0..2) { a[o + c] = at[0][c] * (1 - t) + at[1][c] * t; v[o + c] = at[0][c] * (1 - t) + at[1][c] * t + (dir[0][c] * length[0] * (1 - t) + dir[1][c] * length[1] * t) - a[o + c] }
            val m = sqrt(v[o] * v[o] + v[o + 1] * v[o + 1] + v[o + 2] * v[o + 2]).coerceAtLeast(1e-5f); l[n] = m; for (c in 0..2) v[o + c] /= m
            fat[n] = 0.90f * both; crease[n] = both
        }
    }

    /** a grossura da coxa com a meia e a fivela na fração [t] do comprimento */
    private fun thickAt(t: Float): Float { val u = (t * (thick.size - 1)).coerceIn(0f, thick.size - 1.001f); val i = u.toInt(); return thick[i] + (thick[i + 1] - thick[i]) * (u - i) }

    /** Acerta a rede: nada estica, nada entra. [times] = quantas voltas de correção. */
    fun settle(times: Int) {
        repeat(times) { n ->
            for (i in 0 until k) { pull(i); }
            for (s in 1 downTo 0) for (i in 0 until k) { val j = (i + 1) % k; tie(i * 6 + s * 3, j * 6 + s * 3, side[i * 2 + s], LOOSE, TIGHT, 0.5f) }
            for (i in 0 until k) { val j = (i + 1) % k; tie(i * 6, j * 6 + 3, cross[i * 2], 0f, SKEW, 0.3f); tie(i * 6 + 3, j * 6, cross[i * 2 + 1], 0f, SKEW, 0.3f) }
            for (i in 0 until k) hit(i)
            if (n == times - 1) for (i in 0 until k) pull(i)
        }
    }

    /** cada gomo mantém o comprimento, do cinto para a barra */
    private fun pull(i: Int) {
        val o = i * 6; var dx = x[o] - root[i * 3]; var dy = x[o + 1] - root[i * 3 + 1]; var dz = x[o + 2] - root[i * 3 + 2]
        var g = down[i * 2] / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f); x[o] = root[i * 3] + dx * g; x[o + 1] = root[i * 3 + 1] + dy * g; x[o + 2] = root[i * 3 + 2] + dz * g
        dx = x[o + 3] - x[o]; dy = x[o + 4] - x[o + 1]; dz = x[o + 5] - x[o + 2]; val m = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        g = (m - down[i * 2 + 1]) / m; x[o] += dx * g * 0.3f; x[o + 1] += dy * g * 0.3f; x[o + 2] += dz * g * 0.3f; x[o + 3] -= dx * g * 0.7f; x[o + 4] -= dy * g * 0.7f; x[o + 5] -= dz * g * 0.7f
    }

    /** dois pontos não passam de [hi] vezes a distância de repouso (e não se amontoam abaixo de [lo] vezes) */
    private fun tie(p: Int, q: Int, rest: Float, lo: Float, hi: Float, much: Float) {
        val dx = x[q] - x[p]; val dy = x[q + 1] - x[p + 1]; val dz = x[q + 2] - x[p + 2]; val d = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        val g = if (d > rest * hi) (d - rest * hi) / d * much else if (d < rest * lo) (d - rest * lo) / d * 0.15f else return
        x[p] += dx * g; x[p + 1] += dy * g; x[p + 2] += dz * g; x[q] -= dx * g; x[q + 1] -= dy * g; x[q + 2] -= dz * g
    }

    private val p = FloatArray(3)
    /** os pontos do gomo e do pano até o vizinho saem das coxas e da poltrona; quem está entre dois pontos da rede empurra os dois */
    private fun hit(i: Int) {
        val o = i * 6; val q = ((i + 1) % k) * 6
        for (n in 0 until SPOTS) {
            //quanto o ponto testado tem do meio e da barra deste gomo e do vizinho; o que falta é a raiz, que não se mexe
            val t = SPOT_T[n]; val u = SPOT_V[n]; val mid = if (u <= 1f) u else 2f - u; val low = if (u <= 1f) 0f else u - 1f; val up = 1f - mid - low
            val m0 = mid * (1 - t); val m1 = mid * t; val w0 = low * (1 - t); val w1 = low * t; val j = ((i + 1) % k) * 3
            for (c in 0..2) p[c] = x[o + c] * m0 + x[q + c] * m1 + x[o + 3 + c] * w0 + x[q + 3 + c] * w1 + root[i * 3 + c] * up * (1 - t) + root[j + c] * up * t
            val px = p[0]; val py = p[1]; val pz = p[2]
            out(u)
            val dx = p[0] - px; val dy = p[1] - py; val dz = p[2] - pz; if (dx == 0f && dy == 0f && dz == 0f) continue
            val g = 1f / max(0.25f, m0 * m0 + m1 * m1 + w0 * w0 + w1 * w1)
            fun add(at: Int, w: Float) { if (w <= 0f) return; x[at] += dx * w * g; x[at + 1] += dy * w * g; x[at + 2] += dz * w * g }
            add(o, m0); add(q, m1); add(o + 3, w0); add(q + 3, w1)
        }
    }

    private fun out(u: Float) {
        //o quadril
        push(pelvis[0], pelvis[1], pelvis[2], pelvis[3] - pelvis[0], pelvis[4] - pelvis[1], pelvis[5] - pelvis[2], 1f, PELVIS)
        for (n in 0 until limbs) {
            val o = n * 3; val w = (p[0] - a[o]) * v[o] + (p[1] - a[o + 1]) * v[o + 1] + (p[2] - a[o + 2]) * v[o + 2]; val t = w / l[n]; if (t < -0.12f || t > 1.1f) continue
            //na dobra do quadril a coxa amassa: perto do cinto o pano pode chegar mais perto do osso
            val soft = 1f - 0.34f * crease[n] * (1f - (t / 0.20f).coerceIn(0f, 1f))
            val r = (thickAt(t.coerceIn(0f, 1f)) * soft + CLEAR) * fat[n] * (if (u < 1f) 0.80f + 0.20f * u else 1f)
            val cx = a[o] + v[o] * w; val cy = a[o + 1] + v[o + 1] * w; val cz = a[o + 2] + v[o + 2] * w; val dx = p[0] - cx; val dy = p[1] - cy; val dz = p[2] - cz; val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d >= r || d < 1e-5f) continue
            val g = (r - d) / d; p[0] += dx * g; p[1] += dy * g; p[2] += dz * g
        }
        if (p[2] < seatFront && p[2] > seatBack - 0.05f && p[1] < seat) p[1] = seat
        if (p[2] < seatBack && p[1] < seat + 0.2f) p[2] = seatBack
        if (p[1] < seat + 0.1f && p[2] < 0.11f) p[0] = p[0].coerceIn(-seatSide, seatSide)
    }

    private fun push(ax: Float, ay: Float, az: Float, vx: Float, vy: Float, vz: Float, m: Float, r: Float) {
        val u = (((p[0] - ax) * vx + (p[1] - ay) * vy + (p[2] - az) * vz) / max(1e-6f, vx * vx + vy * vy + vz * vz)).coerceIn(0f, 1f)
        val dx = p[0] - ax - vx * u; val dy = p[1] - ay - vy * u; val dz = p[2] - az - vz * u; val d = sqrt(dx * dx + dy * dy + dz * dz); if (d >= r || d < 1e-5f) return
        val g = (r - d) / d * m; p[0] += dx * g; p[1] += dy * g; p[2] += dz * g
    }

    /** O quanto o pano está esticado entre os gomos, no pior lugar (1 = como em repouso). */
    fun stretch(): Float { var m = 0f; for (i in 0 until k) for (s in 0..1) m = max(m, gap(x, i * 6 + s * 3, x, ((i + 1) % k) * 6 + s * 3) / side[i * 2 + s]); return m }

    private fun gap(p: FloatArray, i: Int, q: FloatArray, j: Int): Float { val a = p[i] - q[j]; val b = p[i + 1] - q[j + 1]; val c = p[i + 2] - q[j + 2]; return sqrt(a * a + b * b + c * c) }

    private companion object {
        const val LIMBS = 4
        /** a folga entre o pano e a perna, e a grossura do quadril em volta da linha das juntas */
        const val CLEAR = 0.006f
        const val PELVIS = 0.080f
        /** quanto os gomos vizinhos podem se juntar e se afastar, e o quanto a malha pode entortar */
        const val LOOSE = 0.42f
        const val TIGHT = 1.10f
        const val SKEW = 1.16f
        /** os pontos testados: posição entre o gomo e o vizinho (0 a 1) e altura (0 = cinto, 1 = meio, 2 = barra) */
        val SPOT_T = floatArrayOf(0f, 0f, 0f, 0f, 0.5f, 0.5f, 0.5f, 0.5f)
        val SPOT_V = floatArrayOf(0.7f, 1f, 1.5f, 2f, 0.7f, 1f, 1.5f, 2f)
        const val SPOTS = 8
    }
}
