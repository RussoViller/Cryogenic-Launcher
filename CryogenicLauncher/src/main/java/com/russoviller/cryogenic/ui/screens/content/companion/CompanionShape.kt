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

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * O corpo dela em volume, medido na malha do hyoka.glb em repouso: para qualquer ponto, a que distância ele está da roupa ou da pele
 * (negativa = dentro) e para que lado fica a saída. Um campo para o tronco (quadril, coluna e ombros) e um para a cabeça.
 * É com ele que as mãos encostam na cintura, no peito e no rosto sem entrar neles ([CompanionMotion]).
 */
class CompanionShape private constructor(private val torso: Field, private val head: Field, private val weights: FloatArray, private val y0: Float, private val dy: Float, val hands: Array<Hand>) {
    /** pontos da palma e dos dedos: o osso (ver [HAND_BONES]) e a posição no espaço dele */
    class Hand(val bone: IntArray, val at: FloatArray) { val count get() = bone.size }

    private class Field(val x: Float, val y: Float, val z: Float, val h: Float, val nx: Int, val ny: Int, val nz: Int, val d: ByteArray, val unit: Float) {
        /** a distância; em [o], a direção para fora */
        fun at(px: Float, py: Float, pz: Float, o: FloatArray): Float {
            val ux = (px - x) / h; val uy = (py - y) / h; val uz = (pz - z) / h
            val cx = ux.coerceIn(0f, nx - 1.001f); val cy = uy.coerceIn(0f, ny - 1.001f); val cz = uz.coerceIn(0f, nz - 1.001f)
            val i = cx.toInt(); val j = cy.toInt(); val k = cz.toInt(); val f = cx - i; val g = cy - j; val e = cz - k
            val n = (i * ny + j) * nz + k; val sx = ny * nz
            val a = d[n].toFloat(); val b = d[n + sx].toFloat(); val c = d[n + nz].toFloat(); val q = d[n + sx + nz].toFloat()
            val a2 = d[n + 1].toFloat(); val b2 = d[n + sx + 1].toFloat(); val c2 = d[n + nz + 1].toFloat(); val q2 = d[n + sx + nz + 1].toFloat()
            val low = (a * (1 - f) + b * f) * (1 - g) + (c * (1 - f) + q * f) * g; val high = (a2 * (1 - f) + b2 * f) * (1 - g) + (c2 * (1 - f) + q2 * f) * g
            o[0] = ((b - a) * (1 - g) + (q - c) * g) * (1 - e) + ((b2 - a2) * (1 - g) + (q2 - c2) * g) * e
            o[1] = ((c - a) * (1 - f) + (q - b) * f) * (1 - e) + ((c2 - a2) * (1 - f) + (q2 - b2) * f) * e
            o[2] = high - low
            val l = sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2]); if (l > 1e-5f) for (m in 0..2) o[m] /= l
            val ox = ux - cx; val oy = uy - cy; val oz = uz - cz
            return (low * (1 - e) + high * e) * unit + sqrt(ox * ox + oy * oy + oz * oz) * h
        }
    }

    fun torso(p: FloatArray, out: FloatArray) = torso.at(p[0], p[1], p[2], out)
    fun head(p: FloatArray, out: FloatArray) = head.at(p[0], p[1], p[2], out)

    /** quanto cada osso de [SPINE] manda na altura [y] do repouso */
    fun spine(y: Float, o: FloatArray) {
        val rows = weights.size / SPINE.size; val u = ((y - y0) / dy).coerceIn(0f, rows - 1.001f); val k = u.toInt(); val f = u - k
        for (i in SPINE.indices) o[i] = weights[k * SPINE.size + i] * (1 - f) + weights[(k + 1) * SPINE.size + i] * f
    }

    companion object {
        val SPINE = arrayOf("Hips", "Spine02", "Spine01", "Spine", "neck")
        val HAND_BONES = arrayOf("Hand", "Index1", "Index2", "Fingers1", "Fingers2", "Ring1", "Ring2", "Pinky1", "Pinky2", "Thumb1", "Thumb2")
        private const val MAGIC = 0x31425948

        fun read(data: ByteBuffer): CompanionShape {
            val b = data.duplicate().order(ByteOrder.LITTLE_ENDIAN); b.rewind(); require(b.int == MAGIC) { "not a body shape" }
            fun field(): Field {
                val x = b.float; val y = b.float; val z = b.float; val h = b.float; val unit = b.float; val nx = b.int; val ny = b.int; val nz = b.int
                return Field(x, y, z, h, nx, ny, nz, ByteArray(nx * ny * nz).also { b.get(it) }, unit)
            }
            val torso = field(); val head = field(); val rows = b.int; val y0 = b.float; val dy = b.float; val w = FloatArray(rows * SPINE.size) { b.float }
            return CompanionShape(torso, head, w, y0, dy, Array(2) { val n = b.int; Hand(IntArray(n) { b.int }, FloatArray(n * 3) { b.float }) })
        }
    }
}
