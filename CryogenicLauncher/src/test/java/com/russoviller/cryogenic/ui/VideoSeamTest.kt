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

package com.russoviller.cryogenic.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** O vídeo em loop recomeça sem piscar: a hora de agir, o tamanho do quadro copiado e a sobra de som no fim do arquivo. */
class VideoSeamTest {
    @Test fun waitsInPiecesUntilTheEnd() {
        assertEquals(1_000L, VideoSeam.waitFor(30_000L, ready = false))
        assertEquals(330L, VideoSeam.waitFor(400L, ready = false)); assertEquals(0L, VideoSeam.waitFor(VideoSeam.COPY_MS, ready = false)); assertEquals(0L, VideoSeam.waitFor(-5L, ready = false))
        assertEquals(220L, VideoSeam.waitFor(400L, ready = true)); assertEquals(0L, VideoSeam.waitFor(VideoSeam.MELT_MS, ready = true))
        //nunca passa do ponto: cada espera termina antes do fim
        for (ready in listOf(true, false)) { var left = 12_345L; while (true) { val w = VideoSeam.waitFor(left, ready); if (w == 0L) break; left -= w; assertTrue(left > 0L) } }
    }
    @Test fun theCopyIsNeverBiggerThanTheVideo() {
        assertEquals(900 to 506, VideoSeam.sizeFor(900, 506, 1920, 1080)); assertEquals(1280 to 720, VideoSeam.sizeFor(2560, 1440, 1280, 720)); assertEquals(900 to 506, VideoSeam.sizeFor(900, 506, 0, 0)); assertNull(VideoSeam.sizeFor(0, 506, 1920, 1080))
    }
    @Test fun trimsOnlyTheLeftoverSound() {
        assertEquals(10_000L, VideoSeam.trim(10_000_000L, 10_064_000L)); assertNull("acabam juntos", VideoSeam.trim(10_000_000L, 10_005_000L)); assertNull("mais imagem que som", VideoSeam.trim(10_000_000L, 9_000_000L))
        assertNull("música longa com um clipe curto", VideoSeam.trim(10_000_000L, 60_000_000L)); assertNull(VideoSeam.trim(0L, 5_000_000L))
    }
}
