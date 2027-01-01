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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** O ritmo da live contra uma internet de mentira: uma fila só, que a live divide com o jogo. */
class LivePaceTest {
    private class Line(var bps: Float, val baseMs: Float = 30f, val deep: Float = 400_000f) { var queue = 0f; var backlog = 0f }

    /** [seconds] de live na linha; devolve a espera na fila (ms) no pior momento depois dos primeiros 5 s, e o bitrate no fim. */
    private fun run(top: Int, line: Line, seconds: Int, pace: LivePace = LivePace(top, AUDIO), at: (Int) -> Unit = {}): Pair<Float, Int> {
        var worst = 0f
        for (k in 0 until seconds * 50) {
            at(k / 50)
            val dt = 0.02f
            //um quadro-chave a cada 2 s, sete vezes maior que os outros
            val frames = pace.video / 8f * dt * (if (k % 100 == 0) 7f else 0.94f) + AUDIO / 8f * dt
            line.backlog += frames
            val out = minOf(line.backlog, pace.paceBytes * dt); line.backlog -= out
            line.queue = (line.queue + out - line.bps / 8f * dt).coerceIn(0f, line.deep)
            val wait = line.queue / (line.bps / 8f) * 1000f
            if (k >= 250) worst = maxOf(worst, wait)
            if (k % 10 == 0) pace.step(LiveNet(((line.baseMs + wait) * 1000).toLong(), (line.baseMs * 1000).toLong(), if (wait > 5f) (line.bps / 8).toLong() else 0L), (line.backlog / ((pace.video + AUDIO) / 8f) * 1000).toInt(), 200)
        }
        return worst to pace.video
    }

    @Test fun plentyOfInternetKeepsTheChosenQuality() {
        val (wait, video) = run(5_250_000, Line(20_000_000f), 60)
        assertEquals(5_250_000, video); assertTrue("$wait ms", wait < 20f)
    }

    @Test fun aWeakUploadGivesWayToTheGame() {
        for ((top, bps) in listOf(5_250_000 to 4_000_000f, 2_250_000 to 2_000_000f, 2_250_000 to 1_200_000f)) {
            val (wait, video) = run(top, Line(bps), 90)
            assertTrue("$top em $bps: fila de $wait ms", wait < 150f); assertTrue("$top em $bps: sobrou internet ($video)", video > bps * 0.5f)
        }
    }

    @Test fun theQualityComesBackWithTheInternet() {
        val line = Line(5_000_000f); val pace = LivePace(2_250_000, AUDIO)
        val (_, video) = run(2_250_000, line, 150, pace) { s -> line.bps = if (s in 20..50) 900_000f else 5_000_000f }
        assertEquals(2_250_000, video)
    }

    /** sem conseguir ler a conexão (aparelho antigo), a fila dentro do celular ainda avisa */
    @Test fun theBacklogAloneIsEnough() {
        val pace = LivePace(2_250_000, AUDIO)
        pace.step(null, 0, 200); assertEquals(2_250_000, pace.video)
        pace.step(null, 2_000, 200); assertTrue(pace.video < 2_250_000)
        repeat(100) { pace.step(null, 5_000, 200) }; assertEquals(350_000, pace.video)
    }

    private companion object { const val AUDIO = 128_000 }
}
