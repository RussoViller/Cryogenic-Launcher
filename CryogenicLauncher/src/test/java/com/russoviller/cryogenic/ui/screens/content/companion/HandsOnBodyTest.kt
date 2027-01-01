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

import com.russoviller.cryogenic.ui.screens.content.companion.SkirtCollisionTest.Model
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.sqrt

/** As mãos dela no corpo de verdade, com as molas e o balanço da tela: encostam na cintura e no peito, e nunca entram neles. E as fitas não tremem. */
class HandsOnBodyTest {
    private val shape = CompanionShape.read(ByteBuffer.wrap(File("src/main/assets/companion/hyoka_body.bin").readBytes()))
    private fun motion() = CompanionMotion(Model.names, Model.parent, Model.rest, Model.base, shape)
    private val dt = 1f / 60f
    private fun CompanionMotion.show(pose: Array<FloatArray>, sc: CompanionMotion.Scene) { for (i in pose.indices) if (!isChain(i)) setLocal(i, pose[i]); update(dt, Model.base, sc) }

    @Test fun theHandRestsOnTheWaistWhileSheBreathes() {
        for ((name, hand, at) in listOf(Triple("vm_look", 1, 0.5f..3.9f), Triple("count", 0, 1.1f..3.9f), Triple("angry", 0, 2.6f..3.4f), Triple("angry", 1, 2.6f..3.4f), Triple("heart", 0, 2.0f..2.8f))) {
            val idle = Model.clip("idle"); val clip = Model.clip(name); val mo = motion(); val sc = CompanionMotion.Scene(); for (f in 0 until 40) mo.show(idle.pose(f * dt), sc)
            mo.transition(0.3f); var most = -9f; var least = 9f
            for (f in 0 until (clip.length / dt).toInt()) { mo.show(clip.pose(f * dt), sc); val d = mo.handGap(hand); if (f * dt in at) { most = maxOf(most, d); least = minOf(least, d) } }
            println("%-8s mão %d: folga de %.1f a %.1f mm".format(name, hand, least * 1000, most * 1000)); assertTrue("$name: a mão ficou no ar ($most)", most < 0.008f); assertTrue("$name: a mão entrou ($least)", least > -0.003f)
        }
    }

    @Test fun noHandEverEntersHerBody() {
        for (name in listOf("idle", "wave", "look_around", "count", "heart", "angry", "point", "talk", "talk_b", "hi_hug", "hi_happy", "hi_sweet", "hi_bro", "hi_shake", "vm_look", "vm_tap", "offer", "press", "head_hide", "hair_soft_l", "secret", "vm_kiss")) {
            val clip = Model.clip(name); val mo = motion(); val sc = CompanionMotion.Scene(); var least = 9f; var when_ = 0f
            for (f in 0 until (clip.length / dt).toInt()) { mo.show(clip.pose(f * dt), sc); for (k in 0..1) { val d = mo.handGap(k); if (f > 12 && d < least) { least = d; when_ = f * dt } } }
            println("%-12s pior %.1f mm em %.1f s".format(name, least * 1000, when_)); assertTrue("$name: entrou ${least * 1000} mm em $when_", least > -0.006f)
        }
    }

    /** sentada, o pano fica apoiado no colo e na poltrona sem tremer, também enquanto ela se levanta */
    @Test fun theRibbonsLieStillOnTheArmchair() {
        val sit = Model.clip("sit_idle"); val up = Model.clip("stand_up"); val mo = motion(); val sc = CompanionMotion.Scene().apply { seated = true; onSofa = true; life = 0.55f }
        val ends = Model.names.indices.filter { Model.names[it].let { n -> n.endsWith("_e") && (n.startsWith("Tail") || n.startsWith("Fin") || n.startsWith("Skirt")) } }
        val was = HashMap<Int, FloatArray>(); val before = HashMap<Int, FloatArray>(); var sum = 0.0; var n = 0; var worst = 0f
        fun look(count: Boolean) {
            val w = Array(Model.names.size) { FloatArray(16) }; val l = FloatArray(16)
            for (i in w.indices) { mo.getLocal(i, l); val b = if (Model.parent[i] < 0) Model.base else w[Model.parent[i]]; for (k in 0 until 16) { var s = 0f; for (q in 0..3) s += b[q * 4 + k % 4] * l[k / 4 * 4 + q]; w[i][k] = s } }
            for (e in ends) {
                val p = floatArrayOf(w[e][12], w[e][13], w[e][14]); val a = was[e]; val b = before[e]
                if (count && a != null && b != null) { var s = 0f; for (c in 0..2) { val d = p[c] - 2 * a[c] + b[c]; s += d * d }; val v = sqrt(s); sum += v; n++; worst = maxOf(worst, v) }
                if (a != null) before[e] = a; was[e] = p
            }
        }
        for (f in 0 until 300) { mo.show(sit.pose(f * dt), sc); look(f > 60) }
        val seated = sum / n * 1000; mo.transition(0.22f); sum = 0.0; n = 0; val worstSeated = worst; worst = 0f
        for (f in 0 until 175) { if (f * dt > 1.95f) { sc.onSofa = false; sc.seated = false; sc.life = 1f }; mo.show(up.pose(f * dt), sc); look(true) }
        println("tremor sentada %.2f mm (pior %.1f), levantando %.2f mm (pior %.1f)".format(seated, worstSeated * 1000, sum / n * 1000, worst * 1000))
        assertTrue("sentada: $seated", seated < 0.5); assertTrue("levantando: ${sum / n * 1000}", sum / n * 1000 < 1.0)
    }
}
